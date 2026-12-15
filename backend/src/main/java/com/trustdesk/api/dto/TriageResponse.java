package com.trustdesk.api.dto;

public record TriageResponse(
        String ticketId,
        String category,
        String priority,
        String sentiment,
        boolean escalate,
        String escalationReason,
        String traceId) {
}
