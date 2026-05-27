package de.fbeta.oncology.dto;

import java.util.Map;

public record PublicFormResponse(
    String screeningSessionId,
    String status,
    String fhirBaseUrl,
    String patientId,
    String encounterId,
    String questionnaireId,
    String questionnaireCanonical,
    QuestionnaireDto questionnaire,
    Map<String, Object> questionnaireResource
) {}
