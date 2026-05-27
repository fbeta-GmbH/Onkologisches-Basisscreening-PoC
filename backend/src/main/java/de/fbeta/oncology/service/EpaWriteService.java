package de.fbeta.oncology.service;

import ca.uhn.fhir.context.FhirContext;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.fbeta.oncology.config.AppProperties;
import de.fbeta.oncology.dto.EpaDocumentRequest;
import de.fbeta.oncology.dto.EpaWriteResponse;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.model.ScreeningSessionStatus;
import org.hl7.fhir.r4.model.QuestionnaireResponse;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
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
  private final FhirService fhirService;
  private final FhirContext fhirContext;
  private final AppProperties properties;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public EpaWriteService(
      FhirService fhirService,
      FhirContext fhirContext,
      AppProperties properties,
      ObjectMapper objectMapper
  ) {
    this.fhirService = fhirService;
    this.fhirContext = fhirContext;
    this.properties = properties;
    this.objectMapper = objectMapper;
    this.clock = Clock.systemUTC();
  }

  public EpaWriteResponse writeQuestionnaireResponse(ScreeningSession session) {
    AppProperties.Epa epa = properties.getEpa();

    if (!isConfigured(epa)) {
      throw ApiException.validation(
          "ePA-Senden nicht möglich: Der ePA-Client ist nicht konfiguriert. "
              + "Setze EPA_ENABLED=true, EPA_SERVICE_BASE_URL und EPA_INSURANT_ID."
      );
    }

    if (session.getStatus() != ScreeningSessionStatus.COMPLETED
        || session.getQuestionnaireResponseFhirId() == null) {
      throw ApiException.validation(
          "Only completed ScreeningSessions with a QuestionnaireResponse can be written to ePA"
      );
    }

    QuestionnaireResponse qr =
        fhirService.getQuestionnaireResponse(session.getQuestionnaireResponseFhirId());

    String xml = fhirContext.newXmlParser().encodeResourceToString(qr);
    String documentEntryUuid = "urn:uuid:" + UUID.randomUUID();
    String fileName = "questionnaire-response-" + session.getId() + ".xml";

    Map<String, Object> metadata = new LinkedHashMap<>();
    metadata.put("insurantId", epa.getInsurantId().trim());

    Map<String, Object> documentEntry = new LinkedHashMap<>();
    documentEntry.put(
        "creationTime",
        DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .withZone(ZoneOffset.UTC)
            .format(clock.instant())
    );
    documentEntry.put("title", epa.getDocumentTitlePrefix() + " " + session.getId());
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
        Base64.getEncoder().encodeToString(xml.getBytes(StandardCharsets.UTF_8))
    );

    String requestJson;
    try {
      requestJson = objectMapper.writeValueAsString(request);
    } catch (JsonProcessingException e) {
      throw ApiException.validation("Could not serialize ePA document request: " + e.getMessage());
    }

    RestClient restClient = RestClient.builder()
        .baseUrl(stripTrailingSlash(epa.getServiceBaseUrl()))
        .build();

    try {
      System.out.println("EPA DEBUG REQUEST JSON LENGTH = " + requestJson.length());
      System.out.println("EPA DEBUG REQUEST JSON = " + requestJson);
      System.out.println("EPA DEBUG URL = " + stripTrailingSlash(epa.getServiceBaseUrl()) + normalizePath(epa.getWriteDocumentPath()));
      restClient.post()
          .uri(normalizePath(epa.getWriteDocumentPath()))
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

            String message = "ePA service returned HTTP " + res.getStatusCode().value();
            if (body != null && !body.isBlank()) {
              message += ": " + body;
            }

            throw ApiException.validation(message);
          })
          .toBodilessEntity();

      return new EpaWriteResponse(
          "SUCCESS",
          "QuestionnaireResponse was handed over to the ePA service",
          documentEntryUuid,
          session.getQuestionnaireResponseFhirId()
      );
    } catch (ApiException e) {
      throw e;
    } catch (RestClientException e) {
      throw ApiException.validation(
          "Could not write QuestionnaireResponse to ePA service: " + e.getMessage()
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
}
