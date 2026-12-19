package com.trustdesk.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

public record ToolActionResponse(
        UUID id,
        String toolName,
        JsonNode payload,
        String status,
        String idempotencyKey,
        String recommendedBy,
        String reviewedBy,
        JsonNode executionResult,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
