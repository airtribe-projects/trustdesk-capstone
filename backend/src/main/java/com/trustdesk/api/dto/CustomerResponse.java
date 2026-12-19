package com.trustdesk.api.dto;

import java.time.LocalDate;

import com.fasterxml.jackson.databind.JsonNode;

public record CustomerResponse(
        String customerId,
        String name,
        String email,
        String tier,
        String country,
        LocalDate createdAt,
        boolean verified,
        JsonNode tags) {
}
