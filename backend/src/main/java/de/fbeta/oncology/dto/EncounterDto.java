package de.fbeta.oncology.dto;

public record EncounterDto(String id, String status, String patientId, String type, String reason, String startedAt) {}
