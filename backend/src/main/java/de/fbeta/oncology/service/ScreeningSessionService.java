package de.fbeta.oncology.service;

import de.fbeta.oncology.config.AppProperties;
import de.fbeta.oncology.dto.CreateScreeningSessionResponse;
import de.fbeta.oncology.exception.ApiException;
import de.fbeta.oncology.fhir.FhirService;
import de.fbeta.oncology.model.ScreeningSession;
import de.fbeta.oncology.model.ScreeningSessionStatus;
import de.fbeta.oncology.store.ScreeningSessionStore;
import de.fbeta.oncology.store.TokenStore;
import org.hl7.fhir.r4.model.Encounter;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Questionnaire;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class ScreeningSessionService {
  private final FhirService fhirService;
  private final ScreeningSessionStore sessionStore;
  private final TokenStore tokenStore;
  private final TokenService tokenService;
  private final AppProperties properties;

  public ScreeningSessionService(FhirService fhirService, ScreeningSessionStore sessionStore, TokenStore tokenStore, TokenService tokenService, AppProperties properties) {
    this.fhirService = fhirService;
    this.sessionStore = sessionStore;
    this.tokenStore = tokenStore;
    this.tokenService = tokenService;
    this.properties = properties;
  }

  public CreateScreeningSessionResponse create(String patientId, String encounterId, String questionnaireId) {
    Patient patient = fhirService.getPatient(patientId);
    Encounter encounter = fhirService.getEncounter(encounterId);
    Questionnaire questionnaire = fhirService.getQuestionnaire(questionnaireId);

    String patientRef = FhirService.toReference(patient);
    String encounterRef = FhirService.toReference(encounter);
    String questionnaireRef = FhirService.toReference(questionnaire);

    if (!encounter.hasSubject() || !patientRef.equals(encounter.getSubject().getReference())) {
      throw ApiException.validation("Encounter.subject must reference the selected Patient");
    }

    String token = tokenService.generateToken();
    String tokenHash = tokenService.hashToken(token);
    Instant now = Instant.now();

    ScreeningSession session = new ScreeningSession();
    session.setId(UUID.randomUUID());
    session.setPatientFhirId(patientRef);
    session.setEncounterFhirId(encounterRef);
    session.setQuestionnaireFhirId(questionnaireRef);
    session.setStatus(ScreeningSessionStatus.CREATED);
    session.setTokenHash(tokenHash);
    session.setTokenExpiresAt(tokenService.newExpiry());
    session.setCreatedAt(now);
    session.setUpdatedAt(now);

    sessionStore.save(session);
    tokenStore.put(tokenHash, session.getId());

    return new CreateScreeningSessionResponse(session.getId().toString(), session.getStatus().name(), properties.getPublicFrontendUrl() + "/fill/" + token, session.getTokenExpiresAt());
  }

  public ScreeningSession get(UUID id) {
    return sessionStore.findById(id).orElseThrow(() -> ApiException.notFound("ScreeningSession not found"));
  }

  public List<ScreeningSession> findByPatient(String patientId) {
    String patientReference = FhirService.normalizeReference(patientId);
    return sessionStore.findAll().stream()
        .filter(session -> patientReference.equals(session.getPatientFhirId()))
        .sorted(Comparator.comparing(ScreeningSession::getCreatedAt).reversed())
        .toList();
  }

  public ScreeningSession resolveByToken(String token) {
    String tokenHash = tokenService.hashToken(token);
    UUID sessionId = tokenStore.findSessionIdByTokenHash(tokenHash).orElseThrow(() -> ApiException.notFound("Invalid token"));
    ScreeningSession session = get(sessionId);
    if (Instant.now().isAfter(session.getTokenExpiresAt())) {
      session.setStatus(ScreeningSessionStatus.EXPIRED);
      sessionStore.save(session);
      throw ApiException.tokenExpired("Token expired");
    }
    return session;
  }

  public void markOpened(ScreeningSession session) {
    if (session.getOpenedAt() == null) session.setOpenedAt(Instant.now());
    if (session.getStatus() == ScreeningSessionStatus.CREATED) session.setStatus(ScreeningSessionStatus.OPENED);
    sessionStore.save(session);
  }

  public void complete(ScreeningSession session, String questionnaireResponseFhirId) {
    if (session.getStatus() == ScreeningSessionStatus.COMPLETED) throw ApiException.alreadySubmitted("ScreeningSession already submitted");
    session.setStatus(ScreeningSessionStatus.COMPLETED);
    session.setCompletedAt(Instant.now());
    session.setQuestionnaireResponseFhirId(questionnaireResponseFhirId);
    sessionStore.save(session);
  }
}
