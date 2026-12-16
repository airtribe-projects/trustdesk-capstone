package com.trustdesk.service;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.TicketMessageRequest;
import com.trustdesk.api.dto.TicketMessageResponse;
import com.trustdesk.domain.AiTrace;
import com.trustdesk.domain.Ticket;
import com.trustdesk.domain.TicketMessage;
import com.trustdesk.repository.AiTraceRepository;
import com.trustdesk.repository.TicketMessageRepository;
import com.trustdesk.repository.TicketRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketMessageService {

    private static final String INITIAL_MESSAGE_SUFFIX = ":initial-customer-message";

    private final TicketRepository ticketRepository;
    private final TicketMessageRepository ticketMessageRepository;
    private final AiTraceRepository aiTraceRepository;

    public TicketMessageService(TicketRepository ticketRepository,
                                TicketMessageRepository ticketMessageRepository,
                                AiTraceRepository aiTraceRepository) {
        this.ticketRepository = ticketRepository;
        this.ticketMessageRepository = ticketMessageRepository;
        this.aiTraceRepository = aiTraceRepository;
    }

    @Transactional(readOnly = true)
    public List<TicketMessageResponse> list(String ticketId) {
        Ticket ticket = findTicket(ticketId);
        List<TicketMessage> messages =
                ticketMessageRepository.findByTicket_TicketIdOrderByCreatedAtAscIdAsc(ticketId);
        return withInitialMessage(ticket, messages).stream().map(this::toResponse).toList();
    }

    @Transactional
    public TicketMessageResponse post(String ticketId, TicketMessageRequest request,
                                      Authentication authentication) {
        Ticket ticket = findTicket(ticketId);
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getName() == null || authentication.getName().isBlank()) {
            throw ApiException.unauthorized("An authenticated user is required to post a ticket message.");
        }

        UUID traceId = parseTraceId(request.traceId());
        if (traceId != null) {
            AiTrace trace = aiTraceRepository.findById(traceId)
                    .orElseThrow(() -> ApiException.badRequest("The referenced AI trace does not exist."));
            if (!trace.getTicket().getTicketId().equals(ticketId)) {
                throw ApiException.badRequest("The referenced AI trace belongs to a different ticket.");
            }
        }

        boolean agent = request.senderRole() == TicketMessageRequest.SenderRole.AGENT;
        if (agent && !hasSupportRole(authentication)) {
            throw ApiException.forbidden("Only an authenticated agent or supervisor may post as an agent.");
        }
        String senderName = agent ? authentication.getName() : ticket.getCustomer().getName();
        TicketMessage message = new TicketMessage(UUID.randomUUID(), ticket,
                request.senderRole().name(), senderName, request.body().trim(), traceId,
                OffsetDateTime.now());
        ticketMessageRepository.save(message);

        if (agent) {
            if (!isTerminal(ticket.getStatus())) {
                ticket.updateStatus("WAITING_ON_CUSTOMER");
            }
        } else {
            ticket.updateStatus("OPEN");
        }
        ticketRepository.flush();
        return toResponse(message);
    }

    @Transactional
    public void ensureInitialMessage(Ticket ticket) {
        if (ticketMessageRepository.existsByTicket_TicketIdAndSenderRoleAndBody(
                ticket.getTicketId(), "CUSTOMER", ticket.getBody())) {
            return;
        }
        ticketMessageRepository.save(new TicketMessage(UUID.randomUUID(), ticket, "CUSTOMER",
                ticket.getCustomer().getName(), ticket.getBody(), null, ticket.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public List<TicketMessage> conversation(String ticketId) {
        Ticket ticket = findTicket(ticketId);
        return withInitialMessage(ticket,
                ticketMessageRepository.findByTicket_TicketIdOrderByCreatedAtAscIdAsc(ticketId));
    }

    private Ticket findTicket(String ticketId) {
        return ticketRepository.findById(ticketId)
                .orElseThrow(() -> ApiException.notFound("Ticket", ticketId));
    }

    private UUID parseTraceId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw ApiException.badRequest("traceId must be a valid UUID.");
        }
    }

    private boolean hasSupportRole(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_AGENT")
                        || authority.getAuthority().equals("ROLE_SUPERVISOR"));
    }

    private boolean isTerminal(String status) {
        return "RESOLVED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status);
    }

    private TicketMessageResponse initialMessageResponse(Ticket ticket) {
        return new TicketMessageResponse(
                UUID.nameUUIDFromBytes((ticket.getTicketId() + INITIAL_MESSAGE_SUFFIX)
                        .getBytes(StandardCharsets.UTF_8)).toString(),
                ticket.getTicketId(), "CUSTOMER", ticket.getCustomer().getName(), ticket.getBody(),
                null, ticket.getCreatedAt().toString());
    }

    private List<TicketMessage> withInitialMessage(Ticket ticket, List<TicketMessage> messages) {
        boolean hasInitialMessage = messages.stream().anyMatch(message ->
                message.getSenderRole().equals("CUSTOMER")
                        && message.getCreatedAt().equals(ticket.getCreatedAt())
                        && message.getBody().equals(ticket.getBody()));
        if (hasInitialMessage) {
            return messages;
        }
        TicketMessage initial = new TicketMessage(
                UUID.nameUUIDFromBytes((ticket.getTicketId() + INITIAL_MESSAGE_SUFFIX)
                        .getBytes(StandardCharsets.UTF_8)),
                ticket, "CUSTOMER", ticket.getCustomer().getName(), ticket.getBody(), null,
                ticket.getCreatedAt());
        return java.util.stream.Stream.concat(java.util.stream.Stream.of(initial), messages.stream())
                .sorted(java.util.Comparator.comparing(TicketMessage::getCreatedAt)
                        .thenComparing(message -> message.getId().toString()))
                .toList();
    }

    private TicketMessageResponse toResponse(TicketMessage message) {
        return new TicketMessageResponse(message.getId().toString(), message.getTicket().getTicketId(),
                message.getSenderRole(), message.getSenderName(), message.getBody(),
                message.getTraceId() == null ? null : message.getTraceId().toString(),
                message.getCreatedAt().toString());
    }
}
