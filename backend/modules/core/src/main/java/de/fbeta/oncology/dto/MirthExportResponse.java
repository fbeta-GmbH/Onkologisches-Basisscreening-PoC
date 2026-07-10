package de.fbeta.oncology.dto;

public record MirthExportResponse(
    String status,
    String message,
    String questionnaireResponseFhirId,
    int mirthHttpStatus
) {}
