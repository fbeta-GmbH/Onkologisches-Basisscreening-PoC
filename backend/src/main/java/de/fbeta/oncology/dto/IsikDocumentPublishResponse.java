package de.fbeta.oncology.dto;

public record IsikDocumentPublishResponse(
    String status,
    String message,
    String documentReferenceId,
    String questionnaireResponseFhirId,
    String documentServerBaseUrl
) {}
