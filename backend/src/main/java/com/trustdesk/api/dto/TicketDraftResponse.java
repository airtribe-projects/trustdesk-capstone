package com.trustdesk.api.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

public record TicketDraftResponse(
        UUID id,
        String replyText,
        JsonNode citedDocIds,
        BigDecimal confidence,
        boolean refusedOrEscalated,
        OffsetDateTime createdAt) {
}
