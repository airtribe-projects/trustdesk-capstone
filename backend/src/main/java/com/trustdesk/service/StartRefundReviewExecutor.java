package com.trustdesk.service;

import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.trustdesk.domain.ToolActionRequest;
import org.springframework.stereotype.Component;

@Component
public class StartRefundReviewExecutor implements SupportToolExecutor {

    private final ObjectMapper objectMapper;

    public StartRefundReviewExecutor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String toolName() {
        return "start_refund_review";
    }

    @Override
    public JsonNode execute(ToolActionRequest action, String idempotencyKey) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("operation", toolName());
        result.put("status", "REVIEW_STARTED");
        result.put("reviewId", UUID.randomUUID().toString());
        result.put("orderId", action.getPayload().path("order_id").asText());
        result.put("amount", action.getPayload().path("amount").decimalValue());
        result.put("message", "Refund review started; no payment was issued.");
        result.put("idempotencyKey", idempotencyKey);
        return result;
    }
}
