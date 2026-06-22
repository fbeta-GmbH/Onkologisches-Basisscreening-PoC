package de.fbeta.oncology.dto;

public record QuestionnaireItemDto(String linkId, String text, String type, boolean required, Integer min, Integer max) {}
