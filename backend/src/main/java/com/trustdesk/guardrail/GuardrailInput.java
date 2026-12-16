package com.trustdesk.guardrail;

import java.util.Map;
import java.util.List;

import com.trustdesk.api.dto.KbSearchResult;

public record GuardrailInput(
        GuardrailContext context,
        String customerMessageXml,
        String redactedCustomerMessage,
        Map<String, String> placeholderMap,
        List<KbSearchResult> trustedPolicyDocuments,
        String knowledgeDocumentsXml) {
}
