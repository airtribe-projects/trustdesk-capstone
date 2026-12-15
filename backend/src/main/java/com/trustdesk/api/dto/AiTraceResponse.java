package com.trustdesk.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

public record AiTraceResponse(
        UUID id,
        String ticketId,
        String runType,
        JsonNode retrievedDocIds,
        JsonNode toolActions,
        JsonNode guardrailResult,
        String finalStatus,
        String modelUsed,
        Long latencyMs,
        OffsetDateTime createdAt) {
}
