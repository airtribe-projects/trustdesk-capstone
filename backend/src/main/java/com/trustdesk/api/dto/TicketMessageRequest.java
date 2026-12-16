package com.trustdesk.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TicketMessageRequest(
        @NotNull SenderRole senderRole,
        @NotBlank @Size(max = 20000) String body,
        String traceId) {

    public enum SenderRole {
        AGENT,
        CUSTOMER
    }
}
