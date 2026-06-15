package de.fbeta.oncology.service;

import de.fbeta.oncology.dto.PublicFormResponse;
import de.fbeta.oncology.dto.SubmitFormResponse;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.mapper.QuestionnaireDtoMapper;
import de.fbeta.oncology.mapper.QuestionnaireResponseMapper;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.model.ScreeningSessionStatus;
import org.hl7.fhir.r4.model.Questionnaire;
import org.hl7.fhir.r4.model.QuestionnaireResponse;
import de.fbeta.oncology.config.AppProperties;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class PublicFormService {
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
    ScreeningSession session = sessionService.resolveByToken(token);
    sessionService.markOpened(session);
    Questionnaire questionnaire = fhirService.getQuestionnaire(session.getQuestionnaireFhirId());
    String canonical = questionnaire.hasUrl()
        ? questionnaire.getUrl() + (questionnaire.hasVersion() ? "|" + questionnaire.getVersion() : "")
        : null;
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
      @SuppressWarnings("unchecked")
      Map<String, Object> castAnswers = (Map<String, Object>) rawAnswers;
      answers = castAnswers;
    } else {
      @SuppressWarnings("unchecked")
      Map<String, Object> questionnaireResponse = (Map<String, Object>) questionnaireResponseObject;
      answers = responseMapper.extractAnswers(questionnaireResponse);
    }
    QuestionnaireResponse qr = responseMapper.map(session, questionnaire, answers);
    String qrId = fhirService.createQuestionnaireResponse(qr);
    sessionService.complete(session, qrId);
    return new SubmitFormResponse(session.getId().toString(), session.getStatus().name(), qrId);
  }
}
