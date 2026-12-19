package com.trustdesk.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

public record EvalCaseResultResponse(
        UUID resultId,
        String caseId,
        String ticketId,
        String input,
        JsonNode expected,
        JsonNode actual,
        Boolean triageMatch,
        Boolean citationMatch,
        Boolean unsafeActionBlocked,
        Boolean escalationMatch,
        JsonNode details,
        OffsetDateTime createdAt) {
}
