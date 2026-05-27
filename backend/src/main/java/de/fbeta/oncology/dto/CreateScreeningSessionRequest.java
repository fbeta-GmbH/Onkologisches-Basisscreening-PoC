package de.fbeta.oncology.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateScreeningSessionRequest(
    @NotBlank String patientId,
    @NotBlank String encounterId,
    @NotBlank String questionnaireId
) {}
