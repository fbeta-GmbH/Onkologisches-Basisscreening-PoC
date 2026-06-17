package de.fbeta.oncology.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.fbeta.oncology.config.AppProperties;
import de.fbeta.oncology.dto.EpaDocumentRequest;
import de.fbeta.oncology.dto.EpaWriteResponse;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.model.ScreeningSessionStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class EpaWriteService {
  private static final Logger log = LoggerFactory.getLogger(EpaWriteService.class);
  private static final String PDF_MEDIA_TYPE = "application/pdf";
  private final PdfReportService pdfReportService;
  private final AppProperties properties;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public EpaWriteService(
      PdfReportService pdfReportService,
      AppProperties properties,
      ObjectMapper objectMapper
  ) {
    this.pdfReportService = pdfReportService;
    this.properties = properties;
    this.objectMapper = objectMapper;
    this.clock = Clock.systemUTC();
  }

  public EpaWriteResponse writeScreeningPdf(ScreeningSession session) {
    log.info("Writing screening PDF to ePA sessionId={} questionnaireResponse={}", session.getId(), session.getQuestionnaireResponseFhirId());
    AppProperties.Epa epa = properties.getEpa();

    if (!isConfigured(epa)) {
      log.info("ePA write skipped because configuration is incomplete or disabled");
      throw ApiException.validation(
          "ePA-Senden nicht möglich: Der ePA-Client ist nicht konfiguriert. "
              + "Setze EPA_ENABLED=true, EPA_SERVICE_BASE_URL und EPA_INSURANT_ID."
      );
    }

    if (session.getStatus() != ScreeningSessionStatus.COMPLETED
        || session.getQuestionnaireResponseFhirId() == null) {
      throw ApiException.validation(
          "Only completed ScreeningSessions with a QuestionnaireResponse can be written to ePA as PDF"
      );
    }

    byte[] pdf = pdfReportService.completedQuestionnairePdf(session);
    log.debug("Prepared ePA PDF sessionId={} bytes={}", session.getId(), pdf.length);
    String documentEntryUuid = "urn:uuid:" + UUID.randomUUID();
    String fileName = "questionnaire-response-" + session.getId() + ".pdf";
    String title = epa.getDocumentTitlePrefix() + " " + session.getId();
    String comments = "PDF report from Oncology Screening Demo App based on FHIR ID "
        + session.getQuestionnaireResponseFhirId();

    Map<String, Object> metadata = new LinkedHashMap<>();
    metadata.put("insurantId", epa.getInsurantId().trim());

    Map<String, Object> submissionSet = new LinkedHashMap<>();
    submissionSet.put("title", title);
    submissionSet.put("comments", comments);
    metadata.put("submissionSet", submissionSet);

    Map<String, Object> documentEntry = new LinkedHashMap<>();
    documentEntry.put(
        "creationTime",
        DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .withZone(ZoneOffset.UTC)
            .format(clock.instant())
    );
    documentEntry.put("title", title);
    documentEntry.put("comments", comments);
    documentEntry.put("mimeType", PDF_MEDIA_TYPE);
    documentEntry.put("languageCode", "de-DE");
    documentEntry.put("URI", fileName);
    documentEntry.put("entryUUID", documentEntryUuid);

    metadata.put("documentEntry", documentEntry);
    metadata.put(
        "comments",
        "QuestionnaireResponse from Oncology Screening Demo App with FHIR ID "
            + session.getQuestionnaireResponseFhirId()
    );

    EpaDocumentRequest request = new EpaDocumentRequest(
        metadata,
        fileName,
        Base64.getEncoder().encodeToString(pdf)
    );

    String serviceBaseUrl = stripTrailingSlash(epa.getServiceBaseUrl());
    String writePath = normalizePath(epa.getWriteDocumentPath());

    String requestJson;
    try {
      requestJson = objectMapper.writeValueAsString(request);
      log.debug("Serialized ePA request fileName={} requestBytes={}", fileName, requestJson.getBytes(StandardCharsets.UTF_8).length);
    } catch (JsonProcessingException e) {
      throw ApiException.validation("Could not serialize ePA document request");
    }

    RestClient restClient = RestClient.builder()
        .baseUrl(serviceBaseUrl)
        .requestFactory(new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()
        ))
        .build();

    try {
      log.info("Calling ePA service url={}{} documentEntryUuid={}", serviceBaseUrl, writePath, documentEntryUuid);
      restClient.post()
          .uri(writePath)
          .contentType(MediaType.APPLICATION_JSON)
          .accept(MediaType.APPLICATION_JSON)
          .body(requestJson)
          .retrieve()
          .onStatus(HttpStatusCode::isError, (req, res) -> {
            String body;
            try {
              body = new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException ex) {
              body = "";
            }

            log.info("ePA service returned HTTP error status={} documentEntryUuid={}", res.getStatusCode().value(), documentEntryUuid);
            String message = "ePA service returned HTTP " + res.getStatusCode().value();
            if (!body.isBlank()) {
              message += ": " + body;
            }

            throw ApiException.upstream(message);
          })
          .toBodilessEntity();

      log.info("ePA service accepted PDF sessionId={} documentEntryUuid={}", session.getId(), documentEntryUuid);
      return new EpaWriteResponse(
          "SUCCESS",
          "PDF report was handed over to the ePA service",
          documentEntryUuid,
          session.getQuestionnaireResponseFhirId()
      );
    } catch (RestClientException e) {
      log.info("Could not reach ePA service url={}{}", serviceBaseUrl, writePath);
      log.debug("ePA service call failed", e);
      throw ApiException.upstream(
          "Could not reach ePA service at "
              + serviceBaseUrl
              + writePath
              + ": "
              + rootCauseMessage(e)
      );
    }
  }

  private static boolean isConfigured(AppProperties.Epa epa) {
    return epa != null
        && epa.isEnabled()
        && !isBlank(epa.getServiceBaseUrl())
        && !isBlank(epa.getInsurantId());
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  private static String stripTrailingSlash(String value) {
    if (value == null) {
      return null;
    }
    return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
  }

  private static String normalizePath(String value) {
    if (value == null || value.isBlank()) {
      return "/documents";
    }
    return value.startsWith("/") ? value : "/" + value;
  }

  private static String rootCauseMessage(Throwable throwable) {
    Throwable current = throwable;
    while (current.getCause() != null && current.getCause() != current) {
      current = current.getCause();
    }
    if (current.getMessage() != null && !current.getMessage().isBlank()) {
      return current.getMessage();
    }
    return current.getClass().getSimpleName();
  }
}
