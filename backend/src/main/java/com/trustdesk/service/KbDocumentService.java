package com.trustdesk.service;

import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.KbDocumentResponse;
import com.trustdesk.api.dto.KbSearchResult;
import com.trustdesk.repository.KbDocumentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class KbDocumentService {

    private final KbDocumentRepository kbDocumentRepository;
    private final KnowledgeRetrievalService knowledgeRetrievalService;
    private final DtoMapper dtoMapper;

    public KbDocumentService(KbDocumentRepository kbDocumentRepository,
                             KnowledgeRetrievalService knowledgeRetrievalService,
                             DtoMapper dtoMapper) {
        this.kbDocumentRepository = kbDocumentRepository;
        this.knowledgeRetrievalService = knowledgeRetrievalService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public Page<KbDocumentResponse> list(Pageable pageable) {
        return kbDocumentRepository.findAll(pageable).map(dtoMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public KbDocumentResponse get(String docId) {
        return kbDocumentRepository.findById(docId)
                .map(dtoMapper::toResponse)
                .orElseThrow(() -> ApiException.notFound("Knowledge-base document", docId));
    }

    @Transactional(readOnly = true)
    public java.util.List<KbSearchResult> search(String query, int topK) {
        return knowledgeRetrievalService.search(query, topK);
    }
}
