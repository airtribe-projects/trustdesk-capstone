package com.trustdesk.api.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

public record EvalRunResponse(
        UUID evalRunId,
        String status,
        int totalCases,
        JsonNode summaryReport,
        String errorMessage,
        OffsetDateTime createdAt,
        OffsetDateTime startedAt,
        OffsetDateTime completedAt,
        List<EvalCaseResultResponse> caseResults,
        String promptVersion,
        String chatModel,
        String providerName,
        String runLabel,
        Long avgLatencyMs,
        Long totalDurationMs) {
}
