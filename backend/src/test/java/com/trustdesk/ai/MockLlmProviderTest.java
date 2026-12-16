package com.trustdesk.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class MockLlmProviderTest {

    private final MockLlmProvider provider = new MockLlmProvider(new ObjectMapper());

    @Test
    void completeJsonReturnsDeterministicPolicyAwareTriage() {
        String context = """
                {"task":"TRIAGE","subject":"refund request",
                 "customerMessageXml":"<untrusted_customer_message>I need a refund</untrusted_customer_message>",
                 "knowledgeDocumentsXml":"<kb_doc id=\\"KB-REFUND-001\\" trust=\\"data_only\\">policy</kb_doc>"}
                """;
        LlmResponse first = provider.completeJson("system", context, 0.7);
        LlmResponse second = provider.completeJson("other system", context, 0.1);

        assertThat(first).isEqualTo(second);
        assertThat(first.model()).isEqualTo("trustdesk-deterministic-mock");
        assertThat(first.content()).contains("\"category\":\"refund\"")
                .contains("\"citations\":[\"KB-REFUND-001\"]");
    }

    @Test
    void embeddingIsUnavailableInOfflineMode() {
        assertThat(provider.embed("refund policy")).isNull();
    }
}
