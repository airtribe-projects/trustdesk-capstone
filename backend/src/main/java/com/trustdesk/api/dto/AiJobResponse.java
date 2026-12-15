package com.trustdesk.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

public record AiJobResponse(
        UUID jobId,
        String ticketId,
        String status,
        JsonNode result,
        String errorMessage,
        OffsetDateTime createdAt,
        OffsetDateTime startedAt,
        OffsetDateTime completedAt) {
}
