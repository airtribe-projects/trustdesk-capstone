package com.trustdesk.service;

import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class AiJobWorker {

    private static final Logger LOGGER = LoggerFactory.getLogger(AiJobWorker.class);

    private final AiJobService aiJobService;
    private final AiSupportOperationsService aiSupportOperationsService;
    private final ObjectMapper objectMapper;

    public AiJobWorker(AiJobService aiJobService,
                       AiSupportOperationsService aiSupportOperationsService,
                       ObjectMapper objectMapper) {
        this.aiJobService = aiJobService;
        this.aiSupportOperationsService = aiSupportOperationsService;
        this.objectMapper = objectMapper;
    }

    @Async("taskExecutor")
    public void execute(UUID jobId, String ticketId) {
        try {
            aiJobService.markRunning(jobId);
            var triage = aiSupportOperationsService.triage(ticketId);
            var draft = aiSupportOperationsService.generateDraft(ticketId);
            var result = objectMapper.createObjectNode();
            result.set("triage", objectMapper.valueToTree(triage));
            result.set("draft", objectMapper.valueToTree(draft));
            aiJobService.markCompleted(jobId, result);
        } catch (RuntimeException exception) {
            LOGGER.error("AI analysis job {} failed for ticket {}", jobId, ticketId, exception);
            try {
                aiJobService.markFailed(jobId, "AI analysis failed; review the associated traces.");
            } catch (RuntimeException persistenceException) {
                exception.addSuppressed(persistenceException);
                LOGGER.error("Could not persist failure status for AI job {}", jobId, persistenceException);
            }
        }
    }
}
