package de.fbeta.oncology.dto;

public record AppFeatureConfigDto(
    boolean pdfReportingEnabled,
    boolean isikDocumentExchangeEnabled,
    boolean epaExportEnabled,
    boolean mirthIntegrationEnabled,
    boolean mirthExportEnabled
) {}
