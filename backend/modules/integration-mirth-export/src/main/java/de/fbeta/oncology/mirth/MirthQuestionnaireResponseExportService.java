package de.fbeta.oncology.mirth;

import ca.uhn.fhir.context.FhirContext;
import de.fbeta.oncology.config.AppProperties;
import de.fbeta.oncology.dto.MirthExportResponse;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.model.ScreeningSessionStatus;
import org.hl7.fhir.r4.model.QuestionnaireResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Service
public class MirthQuestionnaireResponseExportService {
  private static final Logger log = LoggerFactory.getLogger(MirthQuestionnaireResponseExportService.class);
  private static final MediaType FHIR_JSON = MediaType.parseMediaType("application/fhir+json");

  private final FhirService fhirService;
  private final FhirContext fhirContext;
  private final AppProperties properties;

  public MirthQuestionnaireResponseExportService(
      FhirService fhirService,
      FhirContext fhirContext,
      AppProperties properties
  ) {
    this.fhirService = fhirService;
    this.fhirContext = fhirContext;
    this.properties = properties;
  }

  public MirthExportResponse exportQuestionnaireResponse(ScreeningSession session) {
    AppProperties.MirthExport config = properties.getMirthExport();
    if (!isConfigured(config)) {
      throw ApiException.disabled(
          "Mirth-Export ist deaktiviert oder nicht vollständig konfiguriert. "
              + "Setze MIRTH_EXPORT_ENABLED=true und MIRTH_EXPORT_URL."
      );
    }

    if (session.getStatus() != ScreeningSessionStatus.COMPLETED
        || isBlank(session.getQuestionnaireResponseFhirId())) {
      throw ApiException.validation(
          "Nur abgeschlossene ScreeningSessions mit QuestionnaireResponse können an Mirth gesendet werden."
      );
    }

    QuestionnaireResponse questionnaireResponse =
        fhirService.getQuestionnaireResponse(session.getQuestionnaireResponseFhirId());
    String payload = fhirContext.newJsonParser().encodeResourceToString(questionnaireResponse);
    String endpointUrl = config.getEndpointUrl().trim();

    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(positiveTimeout(config.getConnectTimeoutSeconds(), 5)))
            .version(HttpClient.Version.HTTP_1_1)
            .build()
    );
    requestFactory.setReadTimeout(Duration.ofSeconds(positiveTimeout(config.getReadTimeoutSeconds(), 15)));

    RestClient restClient = RestClient.builder()
        .requestFactory(requestFactory)
        .build();

    try {
      log.info(
          "Sending FHIR QuestionnaireResponse to Mirth sessionId={} questionnaireResponse={} endpoint={}",
          session.getId(),
          session.getQuestionnaireResponseFhirId(),
          endpointUrl
      );

      ResponseEntity<String> response = restClient.post()
          .uri(endpointUrl)
          .contentType(FHIR_JSON)
          .accept(MediaType.APPLICATION_JSON)
          .body(payload)
          .retrieve()
          .onStatus(HttpStatusCode::isError, (request, upstreamResponse) -> {
            String body = readBody(upstreamResponse.getBody());
            String message = "Mirth hat HTTP " + upstreamResponse.getStatusCode().value() + " zurückgegeben.";
            if (!body.isBlank()) {
              message += " Antwort: " + limit(body, 500);
            }
            throw ApiException.upstream(message);
          })
          .toEntity(String.class);

      int status = response.getStatusCode().value();
      log.info(
          "Mirth accepted FHIR QuestionnaireResponse sessionId={} questionnaireResponse={} status={}",
          session.getId(),
          session.getQuestionnaireResponseFhirId(),
          status
      );
      return new MirthExportResponse(
          "SUCCESS",
          "FHIR QuestionnaireResponse wurde an Mirth übergeben.",
          session.getQuestionnaireResponseFhirId(),
          status
      );
    } catch (ApiException e) {
      throw e;
    } catch (RestClientException e) {
      log.info("Could not reach Mirth export endpoint={}", endpointUrl);
      log.debug("Mirth export failed", e);
      throw ApiException.upstream(
          "Mirth-Endpunkt unter " + endpointUrl + " konnte nicht erreicht werden: " + rootCauseMessage(e)
      );
    }
  }

  private static String readBody(java.io.InputStream inputStream) {
    try {
      return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8).trim();
    } catch (IOException e) {
      return "";
    }
  }

  private static int positiveTimeout(int configuredValue, int fallback) {
    return configuredValue > 0 ? configuredValue : fallback;
  }

  private static boolean isConfigured(AppProperties.MirthExport config) {
    return config != null && config.isEnabled() && !isBlank(config.getEndpointUrl());
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  private static String limit(String value, int maxLength) {
    return value.length() <= maxLength ? value : value.substring(0, maxLength) + "…";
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
