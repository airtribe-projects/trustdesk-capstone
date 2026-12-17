package com.trustdesk.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TicketCreateRequest(
        @NotBlank String customerId,
        String orderId,
        @NotBlank String channel,
        @NotBlank @Size(max = 500) String subject,
        @NotBlank @Size(max = 10000) String body) {
}
