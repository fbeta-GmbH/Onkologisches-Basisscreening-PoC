package de.fbeta.oncology.controller;

import ca.uhn.fhir.context.FhirContext;
import de.fbeta.oncology.config.AppProperties;
import de.fbeta.oncology.dto.AppFeatureConfigDto;
import de.fbeta.oncology.dto.CreateEncounterRequest;
import de.fbeta.oncology.dto.CreateScreeningSessionRequest;
import de.fbeta.oncology.dto.CreateScreeningSessionResponse;
import de.fbeta.oncology.dto.EncounterDto;
import de.fbeta.oncology.dto.PatientQuestionnaireStatusDto;
import de.fbeta.oncology.dto.PatientSummaryDto;
import de.fbeta.oncology.dto.QuestionnaireSummaryDto;
import de.fbeta.oncology.dto.ScreeningSessionDto;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.service.ScreeningSessionService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.hl7.fhir.r4.model.Encounter;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Questionnaire;
import org.hl7.fhir.r4.model.QuestionnaireResponse;
import org.springframework.http.MediaType;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/staff")
public class StaffController {
  private static final Logger log = LoggerFactory.getLogger(StaffController.class);
  private final FhirService fhirService;
  private final ScreeningSessionService screeningSessionService;
  private final AppProperties properties;
  private final FhirContext fhirContext;

  public StaffController(
      FhirService fhirService,
      ScreeningSessionService screeningSessionService,
      AppProperties properties,
      FhirContext fhirContext
  ) {
    this.fhirService = fhirService;
    this.screeningSessionService = screeningSessionService;
    this.properties = properties;
    this.fhirContext = fhirContext;
  }

  @GetMapping("/features")
  public AppFeatureConfigDto getFeatureConfig() {
    boolean pdfModulePresent = ClassUtils.isPresent(
        "de.fbeta.oncology.service.PdfReportService",
        getClass().getClassLoader()
    );

    AppProperties.IsikDocumentExchange isik = properties.getIsikDocumentExchange();
    boolean isikConfigured = isik != null && isik.isEnabled()
        && isik.getServerBaseUrl() != null && !isik.getServerBaseUrl().isBlank();
    boolean isikModulePresent = ClassUtils.isPresent(
        "de.fbeta.oncology.isik.IsikDocumentExchangeService",
        getClass().getClassLoader()
    );

    AppProperties.Epa epa = properties.getEpa();
    boolean epaConfigured = epa != null && epa.isEnabled()
        && epa.getServiceBaseUrl() != null && !epa.getServiceBaseUrl().isBlank()
        && epa.getInsurantId() != null && !epa.getInsurantId().isBlank();
    boolean epaModulePresent = ClassUtils.isPresent(
        "de.fbeta.oncology.service.EpaWriteService",
        getClass().getClassLoader()
    );

    AppProperties.MirthIntegration mirth = properties.getMirthIntegration();
    boolean mirthConfigured = mirth != null && mirth.isEnabled();
    boolean mirthModulePresent = ClassUtils.isPresent(
        "de.fbeta.oncology.integration.hl7.Hl7AdtImportService",
        getClass().getClassLoader()
    );

    AppProperties.MirthExport mirthExport = properties.getMirthExport();
    boolean mirthExportConfigured = mirthExport != null
        && mirthExport.isEnabled()
        && mirthExport.getEndpointUrl() != null
        && !mirthExport.getEndpointUrl().isBlank();
    boolean mirthExportModulePresent = ClassUtils.isPresent(
        "de.fbeta.oncology.mirth.MirthQuestionnaireResponseExportService",
        getClass().getClassLoader()
    );

    log.debug(
        "Feature config pdfModulePresent={} isikEnabled={} epaEnabled={} mirthImportEnabled={} mirthExportEnabled={}",
        pdfModulePresent,
        isikConfigured && isikModulePresent,
        epaConfigured && epaModulePresent,
        mirthConfigured && mirthModulePresent,
        mirthExportConfigured && mirthExportModulePresent
    );
    return new AppFeatureConfigDto(
        pdfModulePresent,
        isikConfigured && isikModulePresent,
        epaConfigured && epaModulePresent,
        mirthConfigured && mirthModulePresent,
        mirthExportConfigured && mirthExportModulePresent
    );
  }

  @GetMapping("/patients")
  public List<PatientSummaryDto> searchPatients(@RequestParam(value = "query", required = false) String query) {
    log.info("GET /api/staff/patients queryPresent={}", query != null && !query.isBlank());
    return fhirService.searchPatients(query);
  }

  @GetMapping("/patients/{patientId}")
  public PatientSummaryDto getPatient(@PathVariable("patientId") String patientId) {
    log.info("GET /api/staff/patients/{}", patientId);
    Patient patient = fhirService.getPatient(patientId);
    return fhirService.toPatientSummary(patient);
  }

  @GetMapping("/patients/{patientId}/encounters")
  public List<EncounterDto> getEncounters(@PathVariable("patientId") String patientId) {
    log.info("GET /api/staff/patients/{}/encounters", patientId);
    return fhirService.getEncountersForPatient("Patient/" + patientId);
  }

  @PostMapping("/patients/{patientId}/encounters")
  public EncounterDto createEncounter(@PathVariable("patientId") String patientId, @Valid @RequestBody CreateEncounterRequest request) {
    log.info("POST /api/staff/patients/{}/encounters", patientId);
    return fhirService.createEncounterForPatient(patientId, request);
  }

  @GetMapping("/patients/{patientId}/questionnaire-statuses")
  public List<PatientQuestionnaireStatusDto> getQuestionnaireStatuses(@PathVariable("patientId") String patientId) {
    log.info("GET /api/staff/patients/{}/questionnaire-statuses", patientId);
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
    log.info("GET /api/staff/questionnaires");
    return fhirService.getActiveQuestionnaires();
  }

  @PostMapping(value = "/questionnaires/upload", consumes = MediaType.APPLICATION_JSON_VALUE)
  public QuestionnaireSummaryDto uploadQuestionnaire(@RequestBody String questionnaireJson) {
    log.info("POST /api/staff/questionnaires/upload size={} chars", questionnaireJson == null ? 0 : questionnaireJson.length());
    return fhirService.uploadQuestionnaireJson(questionnaireJson);
  }

  @PostMapping("/screening-sessions")
  public CreateScreeningSessionResponse createSession(@Valid @RequestBody CreateScreeningSessionRequest request) {
    log.info("POST /api/staff/screening-sessions patientId={} encounterId={} questionnaireId={}", request.patientId(), request.encounterId(), request.questionnaireId());
    return screeningSessionService.create(request.patientId(), request.encounterId(), request.questionnaireId());
  }

  @GetMapping("/screening-sessions/{id}")
  public ScreeningSessionDto getSession(@PathVariable("id") UUID id) {
    log.info("GET /api/staff/screening-sessions/{}", id);
    return ScreeningSessionDto.from(screeningSessionService.get(id));
  }

  @GetMapping(value = "/screening-sessions/{id}/response", produces = "application/fhir+json")
  public String getResponse(@PathVariable("id") UUID id) {
    log.info("GET /api/staff/screening-sessions/{}/response", id);
    ScreeningSession session = screeningSessionService.get(id);
    if (session.getQuestionnaireResponseFhirId() == null) {
      throw ApiException.notFound("No QuestionnaireResponse for this ScreeningSession");
    }
    QuestionnaireResponse qr = fhirService.getQuestionnaireResponse(session.getQuestionnaireResponseFhirId());
    return fhirContext.newJsonParser().encodeResourceToString(qr);
  }
}
