package de.fbeta.oncology.dto;

public record AppFeatureConfigDto(
    boolean isikDocumentExchangeEnabled,
    boolean mirthIntegrationEnabled
) {}
