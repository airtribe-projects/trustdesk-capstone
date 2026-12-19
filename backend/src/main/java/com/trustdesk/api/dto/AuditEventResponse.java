package com.trustdesk.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

public record AuditEventResponse(
        UUID id,
        String ticketId,
        UUID actionId,
        String eventType,
        String actorEmail,
        String actorRole,
        String decisionNote,
        JsonNode metadata,
        OffsetDateTime createdAt) {
}
