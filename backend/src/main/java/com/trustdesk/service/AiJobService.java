package com.trustdesk.service;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.AiJobResponse;
import com.trustdesk.domain.AiJob;
import com.trustdesk.domain.Ticket;
import com.trustdesk.repository.AiJobRepository;
import com.trustdesk.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiJobService {

    private final AiJobRepository aiJobRepository;
    private final TicketRepository ticketRepository;

    public AiJobService(AiJobRepository aiJobRepository, TicketRepository ticketRepository) {
        this.aiJobRepository = aiJobRepository;
        this.ticketRepository = ticketRepository;
    }

    @Transactional
    public AiJob create(String ticketId) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> ApiException.notFound("Ticket", ticketId));
        return aiJobRepository.saveAndFlush(new AiJob(ticket, OffsetDateTime.now()));
    }

    @Transactional(readOnly = true)
    public AiJobResponse get(UUID jobId) {
        return aiJobRepository.findById(jobId)
                .map(this::toResponse)
                .orElseThrow(() -> ApiException.notFound("AI job", jobId.toString()));
    }

    @Transactional
    public void markRunning(UUID jobId) {
        AiJob job = load(jobId);
        job.start(OffsetDateTime.now());
    }

    @Transactional
    public void markCompleted(UUID jobId, JsonNode result) {
        AiJob job = load(jobId);
        job.complete(result, OffsetDateTime.now());
    }

    @Transactional
    public void markFailed(UUID jobId, String message) {
        AiJob job = load(jobId);
        job.fail(message, OffsetDateTime.now());
    }

    private AiJob load(UUID jobId) {
        return aiJobRepository.findById(jobId)
                .orElseThrow(() -> ApiException.notFound("AI job", jobId.toString()));
    }

    private AiJobResponse toResponse(AiJob job) {
        return new AiJobResponse(job.getId(), job.getTicket().getTicketId(), job.getStatus(),
                job.getResult(), job.getErrorMessage(), job.getCreatedAt(),
                job.getStartedAt(), job.getCompletedAt());
    }
}
