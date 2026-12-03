package com.placemate.dto.response;

import java.time.Instant;

/** JSON body of GET /api/health. A record is an immutable data carrier (Java 16+). */
public record HealthResponse(String status, String application, String database, Instant timestamp) {
}
