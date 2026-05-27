package de.fbeta.oncology.dto;

import java.time.Instant;

public record PatientQuestionnaireStatusDto(
    String screeningSessionId,
    String questionnaireId,
    String questionnaireTitle,
    String questionnaireVersion,
    String encounterId,
    String encounterReason,
    String status,
    Instant createdAt,
    Instant openedAt,
    Instant completedAt,
    String questionnaireResponseFhirId
) {}
