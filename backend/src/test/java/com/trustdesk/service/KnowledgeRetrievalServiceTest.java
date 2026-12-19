package com.trustdesk.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustdesk.ai.LlmProvider;
import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.KbSearchResult;
import com.trustdesk.domain.KbDocument;
import com.trustdesk.repository.KbDocumentRepository;
import com.trustdesk.repository.KbDocumentSearchRow;
import com.trustdesk.security.PiiRedactionService;
import org.junit.jupiter.api.Test;

class KnowledgeRetrievalServiceTest {

    private final KbDocumentRepository repository = mock(KbDocumentRepository.class);
    private final LlmProvider llmProvider = mock(LlmProvider.class);
    private final KnowledgeRetrievalService service = new KnowledgeRetrievalService(
            llmProvider, repository, new PiiRedactionService());

    @Test
    void usesFullTextAndKeywordOverlapWhenEmbeddingsAreUnavailable() {
        KbDocument refund = document("KB-REFUND-001", "Refund and Return Policy");
        KbDocument shipping = document("KB-SHIPPING-001", "Shipping and Delivery Policy");
        KbDocumentSearchRow fullTextRefund = row("KB-REFUND-001", "Refund and Return Policy", 0.4);
        when(llmProvider.embed("refund policy")).thenReturn(null);
        when(repository.searchFullText("refund policy", 20)).thenReturn(List.of(fullTextRefund));
        when(repository.findAll()).thenReturn(List.of(shipping, refund));

        List<KbSearchResult> results = service.search("refund policy", 2);

        assertThat(results).extracting(KbSearchResult::docId)
                .containsExactly("KB-REFUND-001", "KB-SHIPPING-001");
        assertThat(results.getFirst().score()).isGreaterThan(results.get(1).score());
    }

    @Test
    void combinesFullTextAndVectorRanksUsingReciprocalRankFusion() {
        KbDocumentSearchRow fullTextFirst = row("KB-REFUND-001", "Refund Policy", 0.7);
        KbDocumentSearchRow fullTextSecond = row("KB-BILLING-001", "Billing Policy", 0.3);
        KbDocumentSearchRow vectorFirst = row("KB-BILLING-001", "Billing Policy", 0.9);
        KbDocumentSearchRow vectorSecond = row("KB-REFUND-001", "Refund Policy", 0.8);
        when(llmProvider.embed("duplicate charge")).thenReturn(new float[1536]);
        when(repository.searchFullText("duplicate charge", 20))
                .thenReturn(List.of(fullTextFirst, fullTextSecond));
        when(repository.searchVector(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.eq(20)))
                .thenReturn(List.of(vectorFirst, vectorSecond));

        List<KbSearchResult> results = service.search("duplicate charge", 2);

        assertThat(results).hasSize(2);
        assertThat(results.get(0).score()).isEqualTo(results.get(1).score());
        assertThat(results).extracting(KbSearchResult::docId)
                .containsExactlyInAnyOrder("KB-REFUND-001", "KB-BILLING-001");
    }

    @Test
    void excludesZeroRelevanceVectorCandidates() {
        KbDocumentSearchRow relevant = row("KB-BILLING-001", "Billing Policy", 0.8);
        KbDocumentSearchRow unrelated = row("KB-ADVERSARIAL-001", "Unrelated Vendor Note", 0.0);
        when(llmProvider.embed("duplicate charge")).thenReturn(new float[1536]);
        when(repository.searchFullText("duplicate charge", 30)).thenReturn(List.of(relevant));
        when(repository.searchVector(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.eq(30)))
                .thenReturn(List.of(relevant, unrelated));

        List<KbSearchResult> results = service.search("duplicate charge", 3);

        assertThat(results).extracting(KbSearchResult::docId)
                .containsExactly("KB-BILLING-001")
                .doesNotContain("KB-ADVERSARIAL-001");
    }

    @Test
    void rejectsTopKAboveFour() {
        assertThatThrownBy(() -> service.search("policy", 5))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("between 1 and 4");
    }

    @Test
    void redactsPiiBeforeSendingRetrievalQueryToEmbeddingProvider() {
        String query = "Email jane.doe@example.com and call +1 (415) 555-2671";
        when(repository.searchFullText(query, 20)).thenReturn(List.of());
        when(repository.findAll()).thenReturn(List.of());
        when(llmProvider.embed("Email <EMAIL_1> and call <PHONE_1>")).thenReturn(null);

        service.search(query, 1);

        verify(llmProvider).embed("Email <EMAIL_1> and call <PHONE_1>");
    }

    @Test
    void redactsPiiBeforeSendingIndexedKnowledgeToEmbeddingProvider() {
        KbDocument document = new KbDocument("KB-SECURITY-001", "Email jane.doe@example.com",
                "Call +1 (415) 555-2671 for help.", "test.md", new ObjectMapper().createObjectNode());
        when(llmProvider.embed("Email <EMAIL_1>\n\nCall <PHONE_1> for help."))
                .thenReturn(new float[1536]);
        when(repository.updateEmbedding(eq("KB-SECURITY-001"), anyString())).thenReturn(1);

        service.indexDocument(document);

        verify(llmProvider).embed("Email <EMAIL_1>\n\nCall <PHONE_1> for help.");
    }

    private KbDocument document(String id, String title) {
        return new KbDocument(id, title, title, "test.md", new ObjectMapper().createObjectNode());
    }

    private KbDocumentSearchRow row(String id, String title, double score) {
        KbDocumentSearchRow row = mock(KbDocumentSearchRow.class);
        when(row.getDocId()).thenReturn(id);
        when(row.getTitle()).thenReturn(title);
        when(row.getContent()).thenReturn(title + " content");
        when(row.getScore()).thenReturn(score);
        return row;
    }
}
