package com.trustdesk.service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.AuditEventResponse;
import com.trustdesk.domain.AuditEvent;
import com.trustdesk.domain.Ticket;
import com.trustdesk.repository.AuditEventRepository;
import com.trustdesk.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

@Service
public class AuditEventService {

    private final AuditEventRepository auditEventRepository;
    private final TicketRepository ticketRepository;
    private final ObjectMapper objectMapper;

    public AuditEventService(AuditEventRepository auditEventRepository,
                             TicketRepository ticketRepository,
                             ObjectMapper objectMapper) {
        this.auditEventRepository = auditEventRepository;
        this.ticketRepository = ticketRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AuditEvent record(Ticket ticket, UUID actionId, String eventType, String actorEmail,
                             String actorRole, String decisionNote, JsonNode metadata) {
        ObjectNode safeMetadata = metadata != null && metadata.isObject()
                ? ((ObjectNode) metadata).deepCopy() : objectMapper.createObjectNode();
        return auditEventRepository.save(new AuditEvent(ticket, actionId, eventType, actorEmail,
                actorRole, decisionNote, safeMetadata, OffsetDateTime.now()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordRbacDenial(Ticket ticket, UUID actionId, String actorEmail,
                                 String actorRole, JsonNode metadata) {
        record(ticket, actionId, "APPROVAL_DENIED_RBAC", actorEmail, actorRole,
                "Supervisor role is required to review this action.", metadata);
    }

    @Transactional(readOnly = true)
    public List<AuditEventResponse> list(String ticketId) {
        if (!ticketRepository.existsById(ticketId)) {
            throw ApiException.notFound("Ticket", ticketId);
        }
        return auditEventRepository.findByTicket_TicketIdOrderByCreatedAtAscIdAsc(ticketId).stream()
                .map(event -> new AuditEventResponse(event.getId(), event.getTicket().getTicketId(),
                        event.getActionId(), event.getEventType(), event.getActorEmail(), event.getActorRole(),
                        event.getDecisionNote(), event.getMetadata(), event.getCreatedAt()))
                .toList();
    }
}
