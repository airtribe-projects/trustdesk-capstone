package com.trustdesk.api.dto;

import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

public record ActionApprovalResponse(
        UUID actionId,
        String status,
        JsonNode executionResult,
        String executionIdempotencyKey,
        String reviewedBy,
        boolean replayed,
        String approvalTraceId,
        String executionTraceId) {
}
