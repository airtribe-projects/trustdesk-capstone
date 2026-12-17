package com.trustdesk.api.dto;

import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;

public record CustomerWithOrdersResponse(
        String customerId,
        String name,
        String email,
        String tier,
        String country,
        LocalDate createdAt,
        boolean verified,
        JsonNode tags,
        List<OrderResponse> orders) {
}
