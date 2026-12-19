package com.trustdesk.guardrail;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;

public record GuardrailOutput(
        JsonNode modelOutput,
        String safeReply,
        List<String> validCitations,
        List<String> allowedActions,
        boolean escalate,
        String escalationReason,
        GuardrailContext context) {
}
