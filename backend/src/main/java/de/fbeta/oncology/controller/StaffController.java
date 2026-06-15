package de.fbeta.oncology.controller;

import ca.uhn.fhir.context.FhirContext;
import de.fbeta.oncology.config.AppProperties;
import de.fbeta.oncology.dto.*;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.isik.IsikDocumentExchangeService;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.model.ScreeningSessionStatus;
import de.fbeta.oncology.service.PdfReportService;
import de.fbeta.oncology.service.EpaWriteService;
import de.fbeta.oncology.service.ScreeningSessionService;
import jakarta.validation.Valid;
import org.hl7.fhir.r4.model.Encounter;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Questionnaire;
import org.hl7.fhir.r4.model.QuestionnaireResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/staff")
public class StaffController {
  private final FhirService fhirService;
  private final ScreeningSessionService screeningSessionService;
  private final PdfReportService pdfReportService;
  private final EpaWriteService epaWriteService;
  private final IsikDocumentExchangeService isikDocumentExchangeService;
  private final AppProperties properties;
  private final FhirContext fhirContext;

  public StaffController(FhirService fhirService, ScreeningSessionService screeningSessionService, PdfReportService pdfReportService, EpaWriteService epaWriteService, IsikDocumentExchangeService isikDocumentExchangeService, AppProperties properties, FhirContext fhirContext) {
    this.fhirService = fhirService;
    this.screeningSessionService = screeningSessionService;
    this.pdfReportService = pdfReportService;
    this.epaWriteService = epaWriteService;
    this.isikDocumentExchangeService = isikDocumentExchangeService;
    this.properties = properties;
    this.fhirContext = fhirContext;
  }


  @GetMapping("/features")
  public AppFeatureConfigDto getFeatureConfig() {
    AppProperties.IsikDocumentExchange isik = properties.getIsikDocumentExchange();
    boolean isikEnabled = isik != null && isik.isEnabled()
        && isik.getServerBaseUrl() != null && !isik.getServerBaseUrl().isBlank();
    AppProperties.MirthIntegration mirth = properties.getMirthIntegration();
    boolean mirthEnabled = mirth != null && mirth.isEnabled();
    return new AppFeatureConfigDto(isikEnabled, mirthEnabled);
  }

  @GetMapping("/patients")
  public List<PatientSummaryDto> searchPatients(@RequestParam(required = false) String query) {
    return fhirService.searchPatients(query);
  }

  @GetMapping("/patients/{patientId}")
  public PatientSummaryDto getPatient(@PathVariable String patientId) {
    Patient patient = fhirService.getPatient(patientId);
    return fhirService.toPatientSummary(patient);
  }

  @GetMapping("/patients/{patientId}/encounters")
  public List<EncounterDto> getEncounters(@PathVariable String patientId) {
    return fhirService.getEncountersForPatient("Patient/" + patientId);
  }

  @PostMapping("/patients/{patientId}/encounters")
  public EncounterDto createEncounter(@PathVariable String patientId, @Valid @RequestBody CreateEncounterRequest request) {
    return fhirService.createEncounterForPatient(patientId, request);
  }

  @GetMapping("/patients/{patientId}/questionnaire-statuses")
  public List<PatientQuestionnaireStatusDto> getQuestionnaireStatuses(@PathVariable String patientId) {
    return screeningSessionService.findByPatient(patientId).stream().map(session -> {
      Questionnaire questionnaire = fhirService.getQuestionnaire(session.getQuestionnaireFhirId());
      Encounter encounter = fhirService.getEncounter(session.getEncounterFhirId());
      String reason = encounter.hasReasonCode() && encounter.getReasonCodeFirstRep().hasText()
          ? encounter.getReasonCodeFirstRep().getText()
          : null;
      return new PatientQuestionnaireStatusDto(
          session.getId().toString(),
          session.getQuestionnaireFhirId(),
          questionnaire.hasTitle() ? questionnaire.getTitle() : session.getQuestionnaireFhirId(),
          questionnaire.hasVersion() ? questionnaire.getVersion() : null,
          session.getEncounterFhirId(),
          reason,
          session.getStatus().name(),
          session.getCreatedAt(),
          session.getOpenedAt(),
          session.getCompletedAt(),
          session.getQuestionnaireResponseFhirId()
      );
    }).toList();
  }

  @GetMapping("/questionnaires")
  public List<QuestionnaireSummaryDto> questionnaires() {
    return fhirService.getActiveQuestionnaires();
  }

  @PostMapping(value = "/questionnaires/upload", consumes = MediaType.APPLICATION_JSON_VALUE)
  public QuestionnaireSummaryDto uploadQuestionnaire(@RequestBody String questionnaireJson) {
    return fhirService.uploadQuestionnaireJson(questionnaireJson);
  }

  @PostMapping("/screening-sessions")
  public CreateScreeningSessionResponse createSession(@Valid @RequestBody CreateScreeningSessionRequest request) {
    return screeningSessionService.create(request.patientId(), request.encounterId(), request.questionnaireId());
  }

  @GetMapping("/screening-sessions/{id}")
  public ScreeningSessionDto getSession(@PathVariable UUID id) {
    return ScreeningSessionDto.from(screeningSessionService.get(id));
  }

  @GetMapping(value = "/screening-sessions/{id}/response", produces = "application/fhir+json")
  public String getResponse(@PathVariable UUID id) {
    ScreeningSession session = screeningSessionService.get(id);
    if (session.getQuestionnaireResponseFhirId() == null) throw ApiException.notFound("No QuestionnaireResponse for this ScreeningSession");
    QuestionnaireResponse qr = fhirService.getQuestionnaireResponse(session.getQuestionnaireResponseFhirId());
    return fhirContext.newJsonParser().encodeResourceToString(qr);
  }

  @PostMapping("/screening-sessions/{id}/write-to-epa")
  public EpaWriteResponse writeResponseToEpa(@PathVariable UUID id) {
    ScreeningSession session = screeningSessionService.get(id);
    return epaWriteService.writeQuestionnaireResponse(session);
  }


  @PostMapping("/screening-sessions/{id}/publish-isik-document")
  public IsikDocumentPublishResponse publishIsikDocument(@PathVariable UUID id) {
    ScreeningSession session = screeningSessionService.get(id);
    return isikDocumentExchangeService.publishScreeningPdf(session);
  }

  @GetMapping(value = "/screening-sessions/{id}/response.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
  public ResponseEntity<byte[]> getResponsePdf(@PathVariable UUID id) {
    ScreeningSession session = screeningSessionService.get(id);
    if (session.getStatus() != ScreeningSessionStatus.COMPLETED || session.getQuestionnaireResponseFhirId() == null) {
      throw ApiException.validation("Only completed ScreeningSessions can be downloaded as PDF");
    }
    byte[] pdf = pdfReportService.completedQuestionnairePdf(session);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=questionnaire-" + session.getId() + ".pdf")
        .contentType(MediaType.APPLICATION_PDF)
        .body(pdf);
  }
}
