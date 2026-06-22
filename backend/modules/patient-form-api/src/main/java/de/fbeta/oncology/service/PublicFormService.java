package de.fbeta.oncology.service;

import de.fbeta.oncology.dto.PublicFormResponse;
import de.fbeta.oncology.dto.SubmitFormResponse;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.mapper.QuestionnaireDtoMapper;
import de.fbeta.oncology.mapper.QuestionnaireResponseMapper;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.model.ScreeningSessionStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.hl7.fhir.r4.model.Questionnaire;
import org.hl7.fhir.r4.model.QuestionnaireResponse;
import de.fbeta.oncology.config.AppProperties;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class PublicFormService {
  private static final Logger log = LoggerFactory.getLogger(PublicFormService.class);
  private final ScreeningSessionService sessionService;
  private final FhirService fhirService;
  private final QuestionnaireDtoMapper questionnaireDtoMapper;
  private final QuestionnaireResponseMapper responseMapper;
  private final AppProperties appProperties;

  public PublicFormService(ScreeningSessionService sessionService, FhirService fhirService, QuestionnaireDtoMapper questionnaireDtoMapper, QuestionnaireResponseMapper responseMapper, AppProperties appProperties) {
    this.sessionService = sessionService;
    this.fhirService = fhirService;
    this.questionnaireDtoMapper = questionnaireDtoMapper;
    this.responseMapper = responseMapper;
    this.appProperties = appProperties;
  }

  public PublicFormResponse open(String token) {
    log.info("Opening public form tokenPresent={}", token != null && !token.isBlank());
    ScreeningSession session = sessionService.resolveByToken(token);
    sessionService.markOpened(session);
    Questionnaire questionnaire = fhirService.getQuestionnaire(session.getQuestionnaireFhirId());
    String canonical = questionnaire.hasUrl()
        ? questionnaire.getUrl() + (questionnaire.hasVersion() ? "|" + questionnaire.getVersion() : "")
        : null;
    log.debug("Prepared public form sessionId={} questionnaire={} canonical={}", session.getId(), session.getQuestionnaireFhirId(), canonical);
    return new PublicFormResponse(
        session.getId().toString(),
        session.getStatus().name(),
        appProperties.getFhirServerBaseUrl(),
        session.getPatientFhirId(),
        session.getEncounterFhirId(),
        session.getQuestionnaireFhirId(),
        canonical,
        questionnaireDtoMapper.toDto(questionnaire),
        fhirService.toJsonMap(questionnaire)
    );
  }

  public SubmitFormResponse submit(String token, Map<String, Object> payload) {
    log.info("Submitting public form tokenPresent={} payloadKeys={}", token != null && !token.isBlank(), payload == null ? 0 : payload.size());
    if (payload == null) {
      throw ApiException.validation("Request body must not be empty");
    }
    if (payload.containsKey("patientId") || payload.containsKey("encounterId") || payload.containsKey("questionnaireId") || payload.containsKey("screeningSessionId")) {
      throw ApiException.validation("patientId, encounterId, questionnaireId and screeningSessionId must not be submitted by patient frontend");
    }
    Object answersObject = payload.get("answers");
    Object questionnaireResponseObject = payload.get("questionnaireResponse");
    if (!(answersObject instanceof Map<?, ?>) && !(questionnaireResponseObject instanceof Map<?, ?>)) {
      throw ApiException.validation("answers object or questionnaireResponse object is required");
    }

    ScreeningSession session = sessionService.resolveByToken(token);
    if (session.getStatus() == ScreeningSessionStatus.COMPLETED) throw ApiException.alreadySubmitted("ScreeningSession already submitted");

    Questionnaire questionnaire = fhirService.getQuestionnaire(session.getQuestionnaireFhirId());
    Map<String, Object> answers;
    if (answersObject instanceof Map<?, ?> rawAnswers) {
      log.debug("Using answers object from public form payload");
      @SuppressWarnings("unchecked")
      Map<String, Object> castAnswers = (Map<String, Object>) rawAnswers;
      answers = castAnswers;
    } else {
      log.debug("Extracting answers from questionnaireResponse payload");
      @SuppressWarnings("unchecked")
      Map<String, Object> questionnaireResponse = (Map<String, Object>) questionnaireResponseObject;
      answers = responseMapper.extractAnswers(questionnaireResponse);
    }
    QuestionnaireResponse qr = responseMapper.map(session, questionnaire, answers);
    String qrId = fhirService.createQuestionnaireResponse(qr);
    sessionService.complete(session, qrId);
    log.info("Submitted public form sessionId={} questionnaireResponse={}", session.getId(), qrId);
    return new SubmitFormResponse(session.getId().toString(), session.getStatus().name(), qrId);
  }
}
