package de.fbeta.oncology.dto;

import java.util.Map;

public record EpaDocumentRequest(
    Map<String, Object> metadata,
    String documentFileName,
    String documentBase64
) {}