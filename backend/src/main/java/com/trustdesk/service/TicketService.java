package com.trustdesk.service;

import java.util.List;

import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.TicketDetailResponse;
import com.trustdesk.api.dto.TicketSummaryResponse;
import com.trustdesk.api.dto.ToolActionResponse;
import com.trustdesk.api.dto.AiTraceResponse;
import com.trustdesk.domain.Ticket;
import com.trustdesk.repository.AiTraceRepository;
import com.trustdesk.repository.TicketDraftRepository;
import com.trustdesk.repository.TicketRepository;
import com.trustdesk.repository.ToolActionRequestRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketService {

    private static final List<String> VISIBLE_ACTION_STATUSES = List.of("PENDING_APPROVAL", "EXECUTED");
    private static final Pageable RECENT_TRACES = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"));

    private final TicketRepository ticketRepository;
    private final TicketDraftRepository ticketDraftRepository;
    private final ToolActionRequestRepository toolActionRequestRepository;
    private final AiTraceRepository aiTraceRepository;
    private final DtoMapper dtoMapper;
    private final TicketMessageService ticketMessageService;

    public TicketService(TicketRepository ticketRepository,
                         TicketDraftRepository ticketDraftRepository,
                         ToolActionRequestRepository toolActionRequestRepository,
                         AiTraceRepository aiTraceRepository,
                         DtoMapper dtoMapper,
                         TicketMessageService ticketMessageService) {
        this.ticketRepository = ticketRepository;
        this.ticketDraftRepository = ticketDraftRepository;
        this.toolActionRequestRepository = toolActionRequestRepository;
        this.aiTraceRepository = aiTraceRepository;
        this.dtoMapper = dtoMapper;
        this.ticketMessageService = ticketMessageService;
    }

    @Transactional(readOnly = true)
    public Page<TicketSummaryResponse> list(String status, String category, String priority,
                                            Boolean escalated, Pageable pageable) {
        return ticketRepository.findFiltered(blankToNull(status), blankToNull(category),
                blankToNull(priority), escalated, pageable).map(dtoMapper::toSummary);
    }

    @Transactional(readOnly = true)
    public TicketDetailResponse get(String ticketId) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> ApiException.notFound("Ticket", ticketId));
        var customer = dtoMapper.toResponse(ticket.getCustomer());
        var order = ticket.getOrder() == null ? null : dtoMapper.toResponse(ticket.getOrder());
        var draft = ticketDraftRepository.findFirstByTicket_TicketIdOrderByCreatedAtDesc(ticketId)
                .map(dtoMapper::toResponse)
                .orElse(null);
        List<ToolActionResponse> actions = toolActionRequestRepository
                .findByTicket_TicketIdAndStatusInOrderByCreatedAtDesc(ticketId, VISIBLE_ACTION_STATUSES)
                .stream().map(dtoMapper::toResponse).toList();
        List<AiTraceResponse> traces = aiTraceRepository
                .findByTicket_TicketIdOrderByCreatedAtDesc(ticketId, RECENT_TRACES)
                .stream().map(dtoMapper::toResponse).toList();

        return new TicketDetailResponse(ticket.getTicketId(), ticket.getChannel(), ticket.getSubject(),
                ticket.getBody(), ticket.getCreatedAt().toString(), ticket.getStatus(),
                ticket.getTriageCategory(), ticket.getPriority(), ticket.getSentiment(),
                ticket.isEscalationFlag(), ticket.getEscalationReason(), customer, order,
                draft, actions, traces, ticketMessageService.list(ticketId));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
