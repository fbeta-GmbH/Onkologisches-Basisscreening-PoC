package de.fbeta.oncology.mirth;

import ca.uhn.fhir.context.FhirContext;
import com.sun.net.httpserver.HttpServer;
import de.fbeta.oncology.config.AppProperties;
import de.fbeta.oncology.dto.MirthExportResponse;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.model.ScreeningSessionStatus;
import org.hl7.fhir.r4.model.QuestionnaireResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MirthQuestionnaireResponseExportServiceTest {
  private HttpServer server;
  private final AtomicReference<String> requestBody = new AtomicReference<>();
  private final AtomicReference<String> requestContentType = new AtomicReference<>();

  @BeforeEach
  void startServer() throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/fhir/questionnaire-response", exchange -> {
      requestContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
      requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
      byte[] response = "{\"status\":\"accepted\"}".getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().set("Content-Type", "application/json");
      exchange.sendResponseHeaders(202, response.length);
      exchange.getResponseBody().write(response);
      exchange.close();
    });
    server.start();
  }

  @AfterEach
  void stopServer() {
    server.stop(0);
  }

  @Test
  void sendsCompletedQuestionnaireResponseAsFhirJson() {
    FhirService fhirService = mock(FhirService.class);
    QuestionnaireResponse questionnaireResponse = new QuestionnaireResponse();
    questionnaireResponse.setStatus(QuestionnaireResponse.QuestionnaireResponseStatus.COMPLETED);
    questionnaireResponse.setId("QuestionnaireResponse/qr-1");
    when(fhirService.getQuestionnaireResponse("QuestionnaireResponse/qr-1"))
        .thenReturn(questionnaireResponse);

    AppProperties properties = new AppProperties();
    properties.getMirthExport().setEnabled(true);
    properties.getMirthExport().setEndpointUrl(
        "http://127.0.0.1:" + server.getAddress().getPort() + "/fhir/questionnaire-response"
    );

    MirthQuestionnaireResponseExportService service = new MirthQuestionnaireResponseExportService(
        fhirService,
        FhirContext.forR4(),
        properties
    );

    MirthExportResponse response = service.exportQuestionnaireResponse(completedSession());

    assertThat(response.status()).isEqualTo("SUCCESS");
    assertThat(response.mirthHttpStatus()).isEqualTo(202);
    assertThat(requestContentType.get()).startsWith("application/fhir+json");
    assertThat(requestBody.get()).contains("\"resourceType\":\"QuestionnaireResponse\"");
    assertThat(requestBody.get()).contains("\"status\":\"completed\"");
  }

  @Test
  void rejectsExportWhenFeatureIsDisabled() {
    MirthQuestionnaireResponseExportService service = new MirthQuestionnaireResponseExportService(
        mock(FhirService.class),
        FhirContext.forR4(),
        new AppProperties()
    );

    assertThatThrownBy(() -> service.exportQuestionnaireResponse(completedSession()))
        .isInstanceOf(ApiException.class)
        .hasMessageContaining("Mirth-Export ist deaktiviert");
  }

  private static ScreeningSession completedSession() {
    ScreeningSession session = new ScreeningSession();
    session.setId(UUID.randomUUID());
    session.setStatus(ScreeningSessionStatus.COMPLETED);
    session.setQuestionnaireResponseFhirId("QuestionnaireResponse/qr-1");
    return session;
  }
}
