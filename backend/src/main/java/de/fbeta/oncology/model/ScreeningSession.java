package de.fbeta.oncology.model;

import java.time.Instant;
import java.util.UUID;

public class ScreeningSession {
  private UUID id;
  private String patientFhirId;
  private String encounterFhirId;
  private String questionnaireFhirId;
  private ScreeningSessionStatus status;
  private String tokenHash;
  private Instant tokenExpiresAt;
  private Instant openedAt;
  private Instant completedAt;
  private String questionnaireResponseFhirId;
  private Instant createdAt;
  private Instant updatedAt;

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }
  public String getPatientFhirId() { return patientFhirId; }
  public void setPatientFhirId(String patientFhirId) { this.patientFhirId = patientFhirId; }
  public String getEncounterFhirId() { return encounterFhirId; }
  public void setEncounterFhirId(String encounterFhirId) { this.encounterFhirId = encounterFhirId; }
  public String getQuestionnaireFhirId() { return questionnaireFhirId; }
  public void setQuestionnaireFhirId(String questionnaireFhirId) { this.questionnaireFhirId = questionnaireFhirId; }
  public ScreeningSessionStatus getStatus() { return status; }
  public void setStatus(ScreeningSessionStatus status) { this.status = status; }
  public String getTokenHash() { return tokenHash; }
  public void setTokenHash(String tokenHash) { this.tokenHash = tokenHash; }
  public Instant getTokenExpiresAt() { return tokenExpiresAt; }
  public void setTokenExpiresAt(Instant tokenExpiresAt) { this.tokenExpiresAt = tokenExpiresAt; }
  public Instant getOpenedAt() { return openedAt; }
  public void setOpenedAt(Instant openedAt) { this.openedAt = openedAt; }
  public Instant getCompletedAt() { return completedAt; }
  public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
  public String getQuestionnaireResponseFhirId() { return questionnaireResponseFhirId; }
  public void setQuestionnaireResponseFhirId(String questionnaireResponseFhirId) { this.questionnaireResponseFhirId = questionnaireResponseFhirId; }
  public Instant getCreatedAt() { return createdAt; }
  public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
  public Instant getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
