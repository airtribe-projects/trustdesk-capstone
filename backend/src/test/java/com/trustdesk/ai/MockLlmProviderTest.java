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
    void eligibleDefectiveItemWithExplicitRefundPreferenceRecommendsRefundReview() {
        String context = """
                {"task":"DRAFT","subject":"Refund review for defective BlueSound buds",
                 "customerMessageXml":"<untrusted_customer_message>Hello, my BlueSound Studio Buds arrived with one earbud not working. The order was delivered a few days ago and I would prefer a refund review rather than troubleshooting.</untrusted_customer_message>",
                 "knowledgeDocumentsXml":"<kb_doc id=\\"KB-REFUND-001\\" trust=\\"data_only\\">policy</kb_doc>",
                 "deterministicDateFacts":{"returnEligibleAtTicketCreation":true}}
                """;

        LlmResponse response = provider.completeJson("system", context, 0.7);

        assertThat(response.content()).contains("\"recommendedActions\":[\"start_refund_review\"]");
    }

    @Test
    void embeddingIsUnavailableInOfflineMode() {
        assertThat(provider.embed("refund policy")).isNull();
    }
}
