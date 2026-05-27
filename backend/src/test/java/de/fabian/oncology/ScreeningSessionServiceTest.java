package de.fbeta.oncology;

import de.fbeta.oncology.config.AppProperties;
import de.fbeta.oncology.dto.CreateScreeningSessionResponse;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.mapper.QuestionnaireDtoMapper;
import de.fbeta.oncology.mapper.QuestionnaireResponseMapper;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.model.ScreeningSessionStatus;
import de.fbeta.oncology.service.PublicFormService;
import de.fbeta.oncology.service.ScreeningSessionService;
import de.fbeta.oncology.service.TokenService;
import de.fbeta.oncology.store.ScreeningSessionStore;
import de.fbeta.oncology.store.TokenStore;
import org.hl7.fhir.r4.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ScreeningSessionServiceTest {
  FhirService fhirService;
  AppProperties props;
  ScreeningSessionStore sessionStore;
  TokenStore tokenStore;
  TokenService tokenService;
  ScreeningSessionService sessionService;
  PublicFormService publicFormService;

  Patient patient;
  Encounter encounter;
  Encounter wrongEncounter;
  Questionnaire questionnaire;

  @BeforeEach
  void setUp() {
    fhirService = mock(FhirService.class);
    props = new AppProperties();
    props.setPublicFrontendUrl("http://localhost:5173");
    props.setFhirServerBaseUrl("http://localhost:8081/fhir");
    props.setTokenTtlMinutes(120);
    sessionStore = new ScreeningSessionStore();
    tokenStore = new TokenStore();
    tokenService = spy(new TokenService(props));
    sessionService = new ScreeningSessionService(fhirService, sessionStore, tokenStore, tokenService, props);
    publicFormService = new PublicFormService(sessionService, fhirService, new QuestionnaireDtoMapper(), new QuestionnaireResponseMapper(), props);

    patient = new Patient();
    patient.setId("p1");
    encounter = new Encounter();
    encounter.setId("e1");
    encounter.setSubject(new Reference("Patient/p1"));
    wrongEncounter = new Encounter();
    wrongEncounter.setId("e2");
    wrongEncounter.setSubject(new Reference("Patient/other"));
    questionnaire = new Questionnaire();
    questionnaire.setId("q1");
    questionnaire.setUrl("http://example/q1");
    questionnaire.setVersion("1.0.0");
    questionnaire.addItem().setLinkId("pain-level").setText("Pain").setType(Questionnaire.QuestionnaireItemType.INTEGER).setRequired(true);
    questionnaire.addItem().setLinkId("fatigue-level").setText("Fatigue").setType(Questionnaire.QuestionnaireItemType.INTEGER).setRequired(true);
    questionnaire.addItem().setLinkId("weight-loss").setText("Weight loss").setType(Questionnaire.QuestionnaireItemType.BOOLEAN).setRequired(true);
    questionnaire.addItem().setLinkId("appetite-loss").setText("Appetite loss").setType(Questionnaire.QuestionnaireItemType.BOOLEAN).setRequired(true);
    questionnaire.addItem().setLinkId("assessment-date").setText("Date").setType(Questionnaire.QuestionnaireItemType.DATE).setRequired(true);

    when(fhirService.getPatient("Patient/p1")).thenReturn(patient);
    when(fhirService.getEncounter("Encounter/e1")).thenReturn(encounter);
    when(fhirService.getQuestionnaire("Questionnaire/q1")).thenReturn(questionnaire);
  }

  @Test
  void createsScreeningSessionSuccessfully() {
    doReturn("plain-token").when(tokenService).generateToken();
    CreateScreeningSessionResponse response = sessionService.create("Patient/p1", "Encounter/e1", "Questionnaire/q1");
    ScreeningSession session = sessionService.get(UUID.fromString(response.screeningSessionId()));
    assertEquals(ScreeningSessionStatus.CREATED, session.getStatus());
    assertEquals("Patient/p1", session.getPatientFhirId());
    assertEquals("Encounter/e1", session.getEncounterFhirId());
    assertTrue(response.fillUrl().endsWith("/fill/plain-token"));
  }

  @Test
  void encounterMustBelongToPatient() {
    CreateScreeningSessionResponse response = sessionService.create("Patient/p1", "Encounter/e1", "Questionnaire/q1");
    assertNotNull(response.screeningSessionId());
  }

  @Test
  void rejectsEncounterFromOtherPatient() {
    when(fhirService.getEncounter("Encounter/e2")).thenReturn(wrongEncounter);
    ApiException ex = assertThrows(ApiException.class, () -> sessionService.create("Patient/p1", "Encounter/e2", "Questionnaire/q1"));
    assertEquals("VALIDATION_ERROR", ex.getCode());
  }

  @Test
  void tokenIsOnlyStoredHashed() {
    doReturn("secret-token").when(tokenService).generateToken();
    CreateScreeningSessionResponse response = sessionService.create("Patient/p1", "Encounter/e1", "Questionnaire/q1");
    ScreeningSession session = sessionService.get(UUID.fromString(response.screeningSessionId()));
    assertNotEquals("secret-token", session.getTokenHash());
    assertEquals(64, session.getTokenHash().length());
  }

  @Test
  void formCanBeLoadedWithValidToken() {
    doReturn("valid-token").when(tokenService).generateToken();
    sessionService.create("Patient/p1", "Encounter/e1", "Questionnaire/q1");
    var form = publicFormService.open("valid-token");
    assertEquals("OPENED", form.status());
    assertEquals("Questionnaire/q1", form.questionnaire().id());
  }

  @Test
  void invalidTokenReturns404() {
    ApiException ex = assertThrows(ApiException.class, () -> sessionService.resolveByToken("invalid"));
    assertEquals("NOT_FOUND", ex.getCode());
  }

  @Test
  void expiredTokenReturns410() {
    doReturn("expired-token").when(tokenService).generateToken();
    CreateScreeningSessionResponse response = sessionService.create("Patient/p1", "Encounter/e1", "Questionnaire/q1");
    ScreeningSession session = sessionService.get(UUID.fromString(response.screeningSessionId()));
    session.setTokenExpiresAt(Instant.now().minusSeconds(1));
    sessionStore.save(session);
    ApiException ex = assertThrows(ApiException.class, () -> sessionService.resolveByToken("expired-token"));
    assertEquals("TOKEN_EXPIRED", ex.getCode());
  }

  @Test
  void completedScreeningCannotBeSubmittedTwice() {
    doReturn("submit-token").when(tokenService).generateToken();
    sessionService.create("Patient/p1", "Encounter/e1", "Questionnaire/q1");
    when(fhirService.createQuestionnaireResponse(any())).thenReturn("QuestionnaireResponse/qr1");
    publicFormService.submit("submit-token", validPayload());
    ApiException ex = assertThrows(ApiException.class, () -> publicFormService.submit("submit-token", validPayload()));
    assertEquals("ALREADY_SUBMITTED", ex.getCode());
  }

  @Test
  void submitWithPatientOrEncounterIdIsRejected() {
    doReturn("reject-token").when(tokenService).generateToken();
    sessionService.create("Patient/p1", "Encounter/e1", "Questionnaire/q1");
    ApiException ex = assertThrows(ApiException.class, () -> publicFormService.submit("reject-token", Map.of("patientId", "Patient/p1", "answers", Map.of())));
    assertEquals("VALIDATION_ERROR", ex.getCode());
  }

  @Test
  void questionnaireResponseContainsSubjectAndEncounter() {
    ScreeningSession session = new ScreeningSession();
    session.setId(UUID.randomUUID());
    session.setPatientFhirId("Patient/p1");
    session.setEncounterFhirId("Encounter/e1");
    QuestionnaireResponse qr = new QuestionnaireResponseMapper().map(session, questionnaire, validAnswers());
    assertEquals("Patient/p1", qr.getSubject().getReference());
    assertEquals("Encounter/e1", qr.getEncounter().getReference());
  }

  @Test
  void questionnaireResponseIsStoredInFhirServerAndSessionCompleted() {
    doReturn("store-token").when(tokenService).generateToken();
    CreateScreeningSessionResponse response = sessionService.create("Patient/p1", "Encounter/e1", "Questionnaire/q1");
    when(fhirService.createQuestionnaireResponse(any())).thenReturn("QuestionnaireResponse/abc");
    var submit = publicFormService.submit("store-token", validPayload());
    verify(fhirService).createQuestionnaireResponse(any(QuestionnaireResponse.class));
    ScreeningSession session = sessionService.get(UUID.fromString(response.screeningSessionId()));
    assertEquals(ScreeningSessionStatus.COMPLETED, session.getStatus());
    assertEquals("QuestionnaireResponse/abc", submit.questionnaireResponseId());
  }

  private Map<String, Object> validPayload() { return Map.of("answers", validAnswers()); }

  private Map<String, Object> validAnswers() {
    return Map.of(
        "pain-level", 6,
        "fatigue-level", 4,
        "weight-loss", true,
        "appetite-loss", false,
        "assessment-date", "2026-05-17"
    );
  }
}
