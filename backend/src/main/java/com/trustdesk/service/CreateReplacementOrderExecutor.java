package com.trustdesk.service;

import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.trustdesk.domain.ToolActionRequest;
import org.springframework.stereotype.Component;

@Component
public class CreateReplacementOrderExecutor implements SupportToolExecutor {

    private final ObjectMapper objectMapper;

    public CreateReplacementOrderExecutor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String toolName() {
        return "create_replacement_order";
    }

    @Override
    public JsonNode execute(ToolActionRequest action, String idempotencyKey) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("operation", toolName());
        result.put("status", "REPLACEMENT_CREATED");
        result.put("replacementOrderId", "rep_" + UUID.randomUUID());
        result.put("originalOrderId", action.getPayload().path("order_id").asText());
        result.put("sku", action.getPayload().path("sku").asText());
        result.put("message", "Replacement order created after human approval.");
        result.put("idempotencyKey", idempotencyKey);
        return result;
    }
}
