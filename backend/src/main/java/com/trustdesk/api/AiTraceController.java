package com.trustdesk.api;

import com.trustdesk.api.dto.AiTraceResponse;
import com.trustdesk.service.AiTraceService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/traces")
public class AiTraceController {

    private final AiTraceService aiTraceService;

    public AiTraceController(AiTraceService aiTraceService) {
        this.aiTraceService = aiTraceService;
    }

    @GetMapping
    public Page<AiTraceResponse> list(
            @RequestParam(required = false) String ticketId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return aiTraceService.list(ticketId, pageable);
    }
}
