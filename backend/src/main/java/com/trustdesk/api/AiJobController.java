package com.trustdesk.api;

import java.util.UUID;

import com.trustdesk.api.dto.AiJobResponse;
import com.trustdesk.service.AiJobService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/jobs")
public class AiJobController {

    private final AiJobService aiJobService;

    public AiJobController(AiJobService aiJobService) {
        this.aiJobService = aiJobService;
    }

    @GetMapping("/{jobId}")
    public AiJobResponse get(@PathVariable UUID jobId) {
        return aiJobService.get(jobId);
    }
}
