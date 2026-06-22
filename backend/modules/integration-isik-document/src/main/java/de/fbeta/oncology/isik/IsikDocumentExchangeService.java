package de.fbeta.oncology.isik;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.rest.api.MethodOutcome;
import ca.uhn.fhir.rest.client.api.IGenericClient;
import ca.uhn.fhir.rest.server.exceptions.BaseServerResponseException;
import de.fbeta.oncology.config.AppProperties;
import de.fbeta.oncology.dto.IsikDocumentPublishResponse;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.model.ScreeningSessionStatus;
import de.fbeta.oncology.service.PdfReportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.hl7.fhir.r4.model.Attachment;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.Coding;
import org.hl7.fhir.r4.model.DocumentReference;
import org.hl7.fhir.r4.model.Enumerations;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.QuestionnaireResponse;
import org.hl7.fhir.r4.model.Reference;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class IsikDocumentExchangeService {
  private static final Logger log = LoggerFactory.getLogger(IsikDocumentExchangeService.class);
  private final FhirContext fhirContext;
  private final FhirService fhirService;
  private final PdfReportService pdfReportService;
  private final AppProperties properties;
  private final Clock clock;

  public IsikDocumentExchangeService(
      FhirContext fhirContext,
      FhirService fhirService,
      PdfReportService pdfReportService,
      AppProperties properties
  ) {
    this.fhirContext = fhirContext;
    this.fhirService = fhirService;
    this.pdfReportService = pdfReportService;
    this.properties = properties;
    this.clock = Clock.systemUTC();
  }

  public IsikDocumentPublishResponse publishScreeningPdf(ScreeningSession session) {
    log.info("Publishing screening PDF as ISiK DocumentReference sessionId={} questionnaireResponse={}", session.getId(), session.getQuestionnaireResponseFhirId());
    AppProperties.IsikDocumentExchange config = properties.getIsikDocumentExchange();

    if (!isConfigured(config)) {
      log.info("ISiK publish skipped because configuration is incomplete or disabled");
      throw ApiException.validation(
          "ISiK-Dokumentenaustausch ist deaktiviert oder nicht vollständig konfiguriert. "
              + "Setze ISIK_DOCUMENT_EXCHANGE_ENABLED=true und ISIK_DOCUMENT_SERVER_BASE_URL."
      );
    }

    if (session.getStatus() != ScreeningSessionStatus.COMPLETED
        || session.getQuestionnaireResponseFhirId() == null) {
      throw ApiException.validation(
          "Nur abgeschlossene ScreeningSessions mit QuestionnaireResponse können als ISiK-Dokument veröffentlicht werden."
      );
    }

    QuestionnaireResponse questionnaireResponse =
        fhirService.getQuestionnaireResponse(session.getQuestionnaireResponseFhirId());
    byte[] pdf = pdfReportService.completedQuestionnairePdf(session);
    log.debug("Prepared ISiK PDF sessionId={} bytes={}", session.getId(), pdf.length);
    DocumentReference documentReference = buildDocumentReference(session, questionnaireResponse, pdf, config);

    String baseUrl = stripTrailingSlash(config.getServerBaseUrl());
    IGenericClient documentServerClient = fhirContext.newRestfulGenericClient(baseUrl);

    try {
      log.info("Calling ISiK document server baseUrl={} sessionId={}", baseUrl, session.getId());
      MethodOutcome outcome = documentServerClient
          .create()
          .resource(documentReference)
          .execute();

      String documentReferenceId = "DocumentReference/" + outcome.getId().getIdPart();
      log.info("Published ISiK DocumentReference id={} sessionId={}", documentReferenceId, session.getId());
      return new IsikDocumentPublishResponse(
          "SUCCESS",
          "PDF wurde als ISiK DocumentReference veröffentlicht.",
          documentReferenceId,
          session.getQuestionnaireResponseFhirId(),
          baseUrl
      );
    } catch (BaseServerResponseException e) {
      log.info("ISiK document server returned HTTP {}", e.getStatusCode());
      log.debug("ISiK document server error", e);
      throw ApiException.upstream(
          "ISiK-Dokumentenserver hat HTTP " + e.getStatusCode() + " zurückgegeben: " + safeMessage(e)
      );
    } catch (RuntimeException e) {
      log.info("Could not reach ISiK document server baseUrl={}", baseUrl);
      log.debug("ISiK document server call failed", e);
      throw ApiException.upstream(
          "ISiK-Dokumentenserver unter " + baseUrl + " konnte nicht erreicht werden: " + rootCauseMessage(e)
      );
    }
  }

  private DocumentReference buildDocumentReference(
      ScreeningSession session,
      QuestionnaireResponse questionnaireResponse,
      byte[] pdf,
      AppProperties.IsikDocumentExchange config
  ) {
    Instant now = clock.instant();
    String title = config.getDocumentTitlePrefix() + " " + session.getId();
    log.debug("Building ISiK DocumentReference sessionId={} title={}", session.getId(), title);

    DocumentReference documentReference = new DocumentReference();
    documentReference.setStatus(Enumerations.DocumentReferenceStatus.CURRENT);
    documentReference.setMasterIdentifier(new Identifier()
        .setSystem(config.getMasterIdentifierSystem())
        .setValue("urn:uuid:" + UUID.randomUUID()));
    documentReference.setSubject(new Reference(normalizeReference(session.getPatientFhirId(), "Patient")));
    documentReference.setDate(Date.from(now));
    documentReference.setDescription(
        "PDF-Bericht zur onkologischen Basisscreening-QuestionnaireResponse "
            + session.getQuestionnaireResponseFhirId()
    );

    if (session.getEncounterFhirId() != null && !session.getEncounterFhirId().isBlank()) {
      documentReference.getContext().addEncounter(
          new Reference(normalizeReference(session.getEncounterFhirId(), "Encounter"))
      );
    }

    if (questionnaireResponse.hasAuthored()) {
      documentReference.setDate(questionnaireResponse.getAuthored());
    }

    documentReference.setType(new CodeableConcept()
        .setText(config.getDocumentTypeText()));
    documentReference.addCategory(new CodeableConcept()
        .setText(config.getDocumentCategoryText()));

    Attachment attachment = new Attachment();
    attachment.setContentType("application/pdf");
    attachment.setLanguage("de-DE");
    attachment.setTitle(title + ".pdf");
    attachment.setCreation(Date.from(now));
    attachment.setData(pdf);

    documentReference.addContent()
        .setAttachment(attachment)
        .setFormat(new Coding()
            .setSystem("http://ihe.net/fhir/ihe.formatcode.fhir/CodeSystem/formatcode")
            .setCode("urn:ihe:iti:xds:2017:mimeTypeSufficient")
            .setDisplay("mimeType Sufficient"));

    return documentReference;
  }

  private static boolean isConfigured(AppProperties.IsikDocumentExchange config) {
    return config != null && config.isEnabled() && !isBlank(config.getServerBaseUrl());
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  private static String stripTrailingSlash(String value) {
    return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
  }

  private static String normalizeReference(String value, String resourceType) {
    if (value == null || value.isBlank()) {
      throw ApiException.validation(resourceType + " reference is required");
    }
    return value.contains("/") ? value : resourceType + "/" + value;
  }

  private static String safeMessage(BaseServerResponseException e) {
    if (e.getResponseBody() != null && !e.getResponseBody().isBlank()) {
      return e.getResponseBody();
    }
    return e.getMessage() == null ? "Keine Fehlerdetails" : e.getMessage();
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
