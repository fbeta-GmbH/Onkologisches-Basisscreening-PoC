package de.fbeta.oncology.dto;

import java.time.Instant;

public record CreateScreeningSessionResponse(String screeningSessionId, String status, String fillUrl, Instant tokenExpiresAt) {}
