package com.trustdesk.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.trustdesk.domain.ToolActionRequest;

public interface SupportToolExecutor {

    String toolName();

    JsonNode execute(ToolActionRequest action, String idempotencyKey);
}
