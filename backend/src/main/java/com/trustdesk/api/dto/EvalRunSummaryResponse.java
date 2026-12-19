package com.trustdesk.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

public record EvalRunSummaryResponse(
        UUID evalRunId,
        String status,
        int totalCases,
        JsonNode summaryReport,
        OffsetDateTime createdAt,
        String promptVersion,
        String chatModel,
        String providerName,
        String runLabel,
        Long avgLatencyMs,
        Long totalDurationMs) {
}
