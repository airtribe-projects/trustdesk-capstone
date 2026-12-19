package com.trustdesk.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustdesk.domain.AuditEvent;
import com.trustdesk.domain.Ticket;
import com.trustdesk.repository.AuditEventRepository;
import com.trustdesk.repository.TicketRepository;
import org.junit.jupiter.api.Test;

class AuditEventServiceTest {

    private final AuditEventRepository auditEventRepository = mock(AuditEventRepository.class);
    private final TicketRepository ticketRepository = mock(TicketRepository.class);
    private final AuditEventService service = new AuditEventService(
            auditEventRepository, ticketRepository, new ObjectMapper());

    @Test
    void listsTicketAuditEventsInChronologicalOrder() {
        Ticket ticket = mock(Ticket.class);
        when(ticket.getTicketId()).thenReturn("tkt_9008");
        when(ticketRepository.existsById("tkt_9008")).thenReturn(true);
        AuditEvent first = event(ticket, "ACTION_PROPOSED", "2026-12-16T10:00:00Z");
        AuditEvent second = event(ticket, "ACTION_APPROVED", "2026-12-16T10:01:00Z");
        when(auditEventRepository.findByTicket_TicketIdOrderByCreatedAtAscIdAsc("tkt_9008"))
                .thenReturn(List.of(first, second));

        var result = service.list("tkt_9008");

        assertThat(result).extracting(event -> event.eventType())
                .containsExactly("ACTION_PROPOSED", "ACTION_APPROVED");
        verify(auditEventRepository).findByTicket_TicketIdOrderByCreatedAtAscIdAsc("tkt_9008");
    }

    private AuditEvent event(Ticket ticket, String type, String timestamp) {
        return new AuditEvent(ticket, UUID.randomUUID(), type, "supervisor@trustdesk.ai",
                "SUPERVISOR", "Reviewed.", new ObjectMapper().createObjectNode(),
                OffsetDateTime.parse(timestamp));
    }
}
