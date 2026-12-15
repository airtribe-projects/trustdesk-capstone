package com.trustdesk.service;

import java.time.OffsetDateTime;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.trustdesk.domain.AiTrace;
import com.trustdesk.domain.Ticket;
import com.trustdesk.repository.AiTraceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TraceRecorder {

    private final AiTraceRepository aiTraceRepository;
    private final ObjectMapper objectMapper;

    public TraceRecorder(AiTraceRepository aiTraceRepository, ObjectMapper objectMapper) {
        this.aiTraceRepository = aiTraceRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AiTrace record(Ticket ticket, String runType, List<String> retrievedDocIds,
                         JsonNode toolActions, JsonNode guardrailResult, String finalStatus,
                         String modelUsed, long latencyMs) {
        ArrayNode documentIds = objectMapper.createArrayNode();
        retrievedDocIds.forEach(documentIds::add);
        ArrayNode safeActions = toolActions != null && toolActions.isArray()
                ? ((ArrayNode) toolActions).deepCopy() : objectMapper.createArrayNode();
        JsonNode safeGuardrail = guardrailResult != null && guardrailResult.isObject()
                ? guardrailResult.deepCopy() : objectMapper.createObjectNode();
        AiTrace trace = new AiTrace(ticket, runType, documentIds, safeActions, safeGuardrail,
                finalStatus, modelUsed, Math.max(0, latencyMs), OffsetDateTime.now());
        return aiTraceRepository.saveAndFlush(trace);
    }
}
