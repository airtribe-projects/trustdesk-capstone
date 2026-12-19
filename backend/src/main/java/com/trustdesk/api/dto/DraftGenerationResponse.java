package com.trustdesk.api.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record DraftGenerationResponse(
        UUID draftId,
        String ticketId,
        String replyText,
        List<String> citations,
        List<ToolActionResponse> toolActions,
        BigDecimal confidence,
        boolean escalate,
        String escalationReason,
        String traceId) {
}
