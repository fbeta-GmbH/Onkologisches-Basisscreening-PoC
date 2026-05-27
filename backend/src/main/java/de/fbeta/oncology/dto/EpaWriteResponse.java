package de.fbeta.oncology.dto;

public record EpaWriteResponse(
    String status,
    String message,
    String documentEntryUuid,
    String questionnaireResponseFhirId
) {}
