package com.trustdesk.guardrail;

import java.util.List;

import com.trustdesk.api.dto.KbSearchResult;

public record GuardrailInput(
        GuardrailContext context,
        String customerMessageXml,
        List<KbSearchResult> trustedPolicyDocuments,
        String knowledgeDocumentsXml) {
}
