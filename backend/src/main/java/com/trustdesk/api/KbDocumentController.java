package com.trustdesk.api;

import com.trustdesk.api.dto.KbDocumentResponse;
import com.trustdesk.api.dto.KbSearchResult;
import com.trustdesk.service.KbDocumentService;
import com.trustdesk.service.KnowledgeRetrievalService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/kb-documents")
public class KbDocumentController {

    private final KbDocumentService kbDocumentService;

    public KbDocumentController(KbDocumentService kbDocumentService) {
        this.kbDocumentService = kbDocumentService;
    }

    @GetMapping
    public Page<KbDocumentResponse> list(
            @PageableDefault(size = 20, sort = "docId", direction = Sort.Direction.ASC) Pageable pageable) {
        return kbDocumentService.list(pageable);
    }

    @GetMapping("/search")
    public java.util.List<KbSearchResult> search(
            @RequestParam(name = "q") String query,
            @RequestParam(defaultValue = "" + KnowledgeRetrievalService.DEFAULT_TOP_K) int topK) {
        return kbDocumentService.search(query, topK);
    }

    @GetMapping("/{id}")
    public KbDocumentResponse get(@PathVariable String id) {
        return kbDocumentService.get(id);
    }
}
