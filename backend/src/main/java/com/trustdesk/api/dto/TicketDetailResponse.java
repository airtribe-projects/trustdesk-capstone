package com.trustdesk.api.dto;

import java.util.List;

public record TicketDetailResponse(
        String ticketId,
        String channel,
        String subject,
        String body,
        String createdAt,
        String status,
        String category,
        String priority,
        String sentiment,
        boolean escalated,
        String escalationReason,
        CustomerResponse customer,
        OrderResponse order,
        TicketDraftResponse latestDraft,
        List<ToolActionResponse> toolActions,
        List<AiTraceResponse> recentTraces,
        List<TicketMessageResponse> messages) {
}
