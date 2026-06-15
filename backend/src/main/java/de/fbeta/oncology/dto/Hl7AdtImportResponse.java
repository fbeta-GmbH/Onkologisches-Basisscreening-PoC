package de.fbeta.oncology.dto;

public record Hl7AdtImportResponse(
    String eventType,
    String messageControlId,
    String patientIdentifier,
    String patientReference,
    String encounterIdentifier,
    String encounterReference,
    boolean patientCreated,
    Boolean encounterCreated
) {}
