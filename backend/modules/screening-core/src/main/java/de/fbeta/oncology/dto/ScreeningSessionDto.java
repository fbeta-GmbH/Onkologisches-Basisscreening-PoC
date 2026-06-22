package de.fbeta.oncology.dto;

import de.fbeta.oncology.model.ScreeningSession;
import java.time.Instant;

public record ScreeningSessionDto(
    String id,
    String patientFhirId,
    String encounterFhirId,
    String questionnaireFhirId,
    String status,
    Instant tokenExpiresAt,
    Instant openedAt,
    Instant completedAt,
    String questionnaireResponseFhirId,
    Instant createdAt,
    Instant updatedAt
) {
  public static ScreeningSessionDto from(ScreeningSession s) {
    return new ScreeningSessionDto(s.getId().toString(), s.getPatientFhirId(), s.getEncounterFhirId(), s.getQuestionnaireFhirId(), s.getStatus().name(), s.getTokenExpiresAt(), s.getOpenedAt(), s.getCompletedAt(), s.getQuestionnaireResponseFhirId(), s.getCreatedAt(), s.getUpdatedAt());
  }
}
