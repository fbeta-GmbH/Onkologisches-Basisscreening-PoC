package de.fbeta.oncology.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateEncounterRequest(
    @NotBlank String reason,
    String type,
    String status,
    String startedAt
) {}
