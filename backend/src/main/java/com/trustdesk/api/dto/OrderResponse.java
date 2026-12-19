package com.trustdesk.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.databind.JsonNode;

public record OrderResponse(
        String orderId,
        String customerId,
        String status,
        LocalDate placedAt,
        LocalDate deliveredAt,
        LocalDate eligibleReturnUntil,
        BigDecimal total,
        String currency,
        String paymentStatus,
        String trackingNumber,
        JsonNode items) {
}
