package de.fbeta.oncology.dto;

import java.util.List;

public record QuestionnaireDto(String id, String title, String version, java.util.List<QuestionnaireItemDto> items) {}
