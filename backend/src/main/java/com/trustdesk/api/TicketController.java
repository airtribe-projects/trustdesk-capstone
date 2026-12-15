package com.trustdesk.api;

import com.trustdesk.api.dto.TicketDetailResponse;
import com.trustdesk.api.dto.TicketSummaryResponse;
import com.trustdesk.api.dto.DraftGenerationResponse;
import com.trustdesk.api.dto.TriageResponse;
import com.trustdesk.service.AiSupportOperationsService;
import com.trustdesk.service.AiJobService;
import com.trustdesk.service.AiJobWorker;
import com.trustdesk.service.TicketService;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final AiSupportOperationsService aiSupportOperationsService;
    private final AiJobService aiJobService;
    private final AiJobWorker aiJobWorker;

    public TicketController(TicketService ticketService,
                            AiSupportOperationsService aiSupportOperationsService,
                            AiJobService aiJobService,
                            AiJobWorker aiJobWorker) {
        this.ticketService = ticketService;
        this.aiSupportOperationsService = aiSupportOperationsService;
        this.aiJobService = aiJobService;
        this.aiJobWorker = aiJobWorker;
    }

    @GetMapping
    public Page<TicketSummaryResponse> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) Boolean escalated,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ticketService.list(status, category, priority, escalated, pageable);
    }

    @GetMapping("/{id}")
    public TicketDetailResponse get(@PathVariable String id) {
        return ticketService.get(id);
    }

    @PostMapping("/{id}/triage")
    public TriageResponse triage(@PathVariable String id) {
        return aiSupportOperationsService.triage(id);
    }

    @PostMapping("/{id}/draft")
    public DraftGenerationResponse draft(@PathVariable String id) {
        return aiSupportOperationsService.generateDraft(id);
    }

    @PostMapping("/{id}/analyze-async")
    public ResponseEntity<AsyncAnalysisAccepted> analyzeAsync(@PathVariable String id) {
        var job = aiJobService.create(id);
        aiJobWorker.execute(job.getId(), id);
        var location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/jobs/{jobId}")
                .buildAndExpand(job.getId())
                .toUri();
        return ResponseEntity.accepted().location(location)
                .body(new AsyncAnalysisAccepted(job.getId(), id, "PENDING"));
    }

    public record AsyncAnalysisAccepted(UUID jobId, String ticketId, String status) {
    }
}
