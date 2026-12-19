package com.trustdesk.service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import com.trustdesk.ai.LlmProvider;
import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.KbSearchResult;
import com.trustdesk.domain.KbDocument;
import com.trustdesk.repository.KbDocumentRepository;
import com.trustdesk.repository.KbDocumentSearchRow;
import com.trustdesk.security.PiiRedactionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class KnowledgeRetrievalService {

    private static final Logger LOGGER = LoggerFactory.getLogger(KnowledgeRetrievalService.class);
    private static final int RRF_CONSTANT = 60;
    public static final int DEFAULT_TOP_K = 3;
    private static final int MAX_TOP_K = 4;
    private static final Pattern NON_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");

    private final LlmProvider llmProvider;
    private final KbDocumentRepository kbDocumentRepository;
    private final PiiRedactionService piiRedactionService;

    public KnowledgeRetrievalService(LlmProvider llmProvider, KbDocumentRepository kbDocumentRepository,
                                     PiiRedactionService piiRedactionService) {
        this.llmProvider = llmProvider;
        this.kbDocumentRepository = kbDocumentRepository;
        this.piiRedactionService = piiRedactionService;
    }

    @Transactional
    public void indexDocument(KbDocument document) {
        String text = document.getTitle() + "\n\n" + document.getContent();
        float[] embedding = llmProvider.embed(piiRedactionService.redact(text).redactedText());
        if (embedding == null) {
            if (kbDocumentRepository.clearEmbedding(document.getDocId()) != 1) {
                throw new IllegalStateException("Knowledge-base document was not persisted before embedding: "
                        + document.getDocId());
            }
            return;
        }
        if (embedding.length != 1536) {
            throw new IllegalStateException("Embedding provider returned " + embedding.length
                    + " dimensions; kb_documents requires 1536");
        }
        if (!isFinite(embedding)) {
            throw new IllegalStateException("Embedding provider returned a non-finite value for "
                    + document.getDocId());
        }
        if (kbDocumentRepository.updateEmbedding(document.getDocId(), toPgVectorLiteral(embedding)) != 1) {
            throw new IllegalStateException("Knowledge-base document was not persisted before embedding: "
                    + document.getDocId());
        }
    }

    @Transactional(readOnly = true)
    public List<KbSearchResult> search(String query, int topK) {
        if (query == null || query.isBlank()) {
            throw ApiException.badRequest("Search query must not be blank.");
        }
        if (topK < 1 || topK > MAX_TOP_K) {
            throw ApiException.badRequest("topK must be between 1 and " + MAX_TOP_K + ".");
        }

        int candidateLimit = Math.min(500, Math.max(topK * 10, 20));
        List<KbDocumentSearchRow> fullTextResults =
                kbDocumentRepository.searchFullText(query.trim(), candidateLimit);
        float[] queryEmbedding = llmProvider.embed(piiRedactionService.redact(query.trim()).redactedText());
        if (queryEmbedding == null) {
            return lexicalFallback(query, topK, fullTextResults);
        }
        if (queryEmbedding.length != 1536) {
            LOGGER.warn("Query embedding dimension was {}; expected 1536; falling back to lexical retrieval",
                    queryEmbedding.length);
            return lexicalFallback(query, topK, fullTextResults);
        }
        if (!isFinite(queryEmbedding)) {
            LOGGER.warn("Query embedding contained non-finite values; falling back to lexical retrieval");
            return lexicalFallback(query, topK, fullTextResults);
        }

        List<KbDocumentSearchRow> vectorResults = kbDocumentRepository.searchVector(
                toPgVectorLiteral(queryEmbedding), candidateLimit);
        Map<String, RankedDocument> combined = new LinkedHashMap<>();
        addRrfRanks(combined, relevantRows(fullTextResults));
        addRrfRanks(combined, relevantRows(vectorResults));
        return combined.values().stream()
                .sorted(Comparator.comparingDouble(RankedDocument::score).reversed()
                        .thenComparing(result -> result.document().getDocId()))
                .limit(topK)
                .map(result -> toSearchResult(result.document(), result.score()))
                .toList();
    }

    private List<KbSearchResult> lexicalFallback(String query, int topK,
                                                 List<KbDocumentSearchRow> fullTextResults) {
        Map<String, Double> fullTextScores = new HashMap<>();
        fullTextResults.forEach(result -> fullTextScores.put(result.getDocId(), result.getScore()));
        List<String> queryTokens = tokenize(query);
        if (queryTokens.isEmpty()) {
            return List.of();
        }

        return kbDocumentRepository.findAll().stream()
                .map(document -> {
                    double keywordScore = keywordOverlap(queryTokens,
                            document.getTitle() + " " + document.getContent());
                    double textScore = fullTextScores.getOrDefault(document.getDocId(), 0.0);
                    return new KbSearchResult(document.getDocId(), document.getTitle(), document.getContent(),
                            normalizeTextScore(textScore) + keywordScore);
                })
                .filter(result -> result.score() > 0)
                .sorted(Comparator.comparingDouble(KbSearchResult::score).reversed()
                        .thenComparing(KbSearchResult::docId))
                .limit(topK)
                .toList();
    }

    private void addRrfRanks(Map<String, RankedDocument> combined, List<KbDocumentSearchRow> rankedRows) {
        for (int index = 0; index < rankedRows.size(); index++) {
            KbDocumentSearchRow row = rankedRows.get(index);
            double rrfScore = 1.0 / (RRF_CONSTANT + index + 1);
            RankedDocument existing = combined.get(row.getDocId());
            if (existing == null) {
                combined.put(row.getDocId(), new RankedDocument(row, rrfScore));
            } else {
                combined.put(row.getDocId(), new RankedDocument(existing.document(), existing.score() + rrfScore));
            }
        }
    }

    private List<KbDocumentSearchRow> relevantRows(List<KbDocumentSearchRow> rows) {
        return rows.stream().filter(row -> row.getScore() > 0).toList();
    }

    private KbSearchResult toSearchResult(KbDocumentSearchRow document, double score) {
        return new KbSearchResult(document.getDocId(), document.getTitle(), document.getContent(), score);
    }

    private double keywordOverlap(List<String> queryTokens, String documentText) {
        List<String> documentTokens = tokenize(documentText);
        if (documentTokens.isEmpty()) {
            return 0;
        }
        long matchingTerms = queryTokens.stream().distinct()
                .filter(documentTokens::contains)
                .count();
        return (double) matchingTerms / queryTokens.stream().distinct().count();
    }

    private double normalizeTextScore(double score) {
        return score <= 0 ? 0 : score / (score + 1);
    }

    private List<String> tokenize(String text) {
        return NON_WORD.splitAsStream(text.toLowerCase(Locale.ROOT))
                .filter(token -> token.length() > 1)
                .distinct()
                .toList();
    }

    private String toPgVectorLiteral(float[] embedding) {
        StringBuilder literal = new StringBuilder(embedding.length * 12 + 2).append('[');
        for (int index = 0; index < embedding.length; index++) {
            if (index > 0) {
                literal.append(',');
            }
            literal.append(String.format(Locale.ROOT, "%.8f", embedding[index]));
        }
        return literal.append(']').toString();
    }

    private boolean isFinite(float[] embedding) {
        for (float value : embedding) {
            if (!Float.isFinite(value)) {
                return false;
            }
        }
        return true;
    }

    private record RankedDocument(KbDocumentSearchRow document, double score) {
    }
}
