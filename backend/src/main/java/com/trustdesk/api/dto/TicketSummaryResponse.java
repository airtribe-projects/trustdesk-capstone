package com.trustdesk.api.dto;

public record TicketSummaryResponse(
        String ticketId,
        String customerId,
        String orderId,
        String channel,
        String subject,
        String createdAt,
        String status,
        String category,
        String priority,
        String sentiment,
        boolean escalated,
        String escalationReason) {
}
