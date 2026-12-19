package com.trustdesk.api.dto;

public record TicketMessageResponse(
        String id,
        String ticketId,
        String senderRole,
        String senderName,
        String body,
        String traceId,
        String createdAt) {
}
