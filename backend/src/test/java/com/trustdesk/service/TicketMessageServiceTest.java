package com.trustdesk.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustdesk.api.dto.TicketMessageRequest;
import com.trustdesk.domain.AiTrace;
import com.trustdesk.domain.Customer;
import com.trustdesk.domain.Ticket;
import com.trustdesk.domain.TicketMessage;
import com.trustdesk.repository.AiTraceRepository;
import com.trustdesk.repository.TicketMessageRepository;
import com.trustdesk.repository.TicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class TicketMessageServiceTest {

    private final TicketRepository ticketRepository = mock(TicketRepository.class);
    private final TicketMessageRepository messageRepository = mock(TicketMessageRepository.class);
    private final AiTraceRepository traceRepository = mock(AiTraceRepository.class);
    private final TicketMessageService service =
            new TicketMessageService(ticketRepository, messageRepository, traceRepository);
    private final Customer customer = new Customer("cust_1", "Casey Customer", "casey@example.com",
            "standard", "IN", LocalDate.parse("2024-01-01"), true,
            new ObjectMapper().createArrayNode());
    private final Ticket ticket = new Ticket("tkt_1", customer, null, "email", "Billing issue",
            "I was charged twice.", OffsetDateTime.parse("2024-02-01T10:00:00Z"),
            "OPEN", null, null, null, false, null);

    @BeforeEach
    void setUp() {
        when(ticketRepository.findById("tkt_1")).thenReturn(Optional.of(ticket));
        when(messageRepository.save(any(TicketMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void postingAgentReplySetsAuthenticatedSenderAndWaitingStatusAndPersistsTrace() {
        UUID traceId = UUID.randomUUID();
        AiTrace trace = mock(AiTrace.class);
        when(trace.getTicket()).thenReturn(ticket);
        when(traceRepository.findById(traceId)).thenReturn(Optional.of(trace));
        var authentication = new UsernamePasswordAuthenticationToken("agent@trustdesk.ai", null,
                List.of(new SimpleGrantedAuthority("ROLE_AGENT")));

        var response = service.post("tkt_1", new TicketMessageRequest(
                TicketMessageRequest.SenderRole.AGENT, "Please confirm the payment details.", traceId.toString()),
                authentication);

        assertThat(ticket.getStatus()).isEqualTo("WAITING_ON_CUSTOMER");
        assertThat(response.senderRole()).isEqualTo("AGENT");
        assertThat(response.senderName()).isEqualTo("agent@trustdesk.ai");
        assertThat(response.traceId()).isEqualTo(traceId.toString());
        verify(messageRepository).save(org.mockito.ArgumentMatchers.argThat(message ->
                message.getTraceId().equals(traceId)
                        && message.getSenderRole().equals("AGENT")
                        && message.getBody().equals("Please confirm the payment details.")));
    }

    @Test
    void postingCustomerReplyReopensTicketAsLinkedCustomer() {
        ticket.updateStatus("WAITING_ON_CUSTOMER");
        var authentication = new UsernamePasswordAuthenticationToken("agent@trustdesk.ai", null,
                List.of(new SimpleGrantedAuthority("ROLE_AGENT")));

        var response = service.post("tkt_1", new TicketMessageRequest(
                TicketMessageRequest.SenderRole.CUSTOMER,
                "Payment date March 2, amount 42 INR, last four digits 1234.", null), authentication);

        assertThat(ticket.getStatus()).isEqualTo("OPEN");
        assertThat(response.senderRole()).isEqualTo("CUSTOMER");
        assertThat(response.senderName()).isEqualTo("Casey Customer");
        assertThat(response.traceId()).isNull();
    }

    @Test
    void initialSeedMessageUsesStableIdAndIsNotDuplicatedOnRestart() {
        AtomicBoolean initialMessageExists = new AtomicBoolean(false);
        when(messageRepository.existsByTicket_TicketIdAndSenderRoleAndBody(
                "tkt_1", "CUSTOMER", ticket.getBody()))
                .thenAnswer(invocation -> initialMessageExists.get());
        when(messageRepository.save(any(TicketMessage.class))).thenAnswer(invocation -> {
            initialMessageExists.set(true);
            return invocation.getArgument(0);
        });

        service.ensureInitialMessage(ticket);
        service.ensureInitialMessage(ticket);

        verify(messageRepository, org.mockito.Mockito.times(1)).save(any(TicketMessage.class));
        assertThat(initialMessageExists.get()).isTrue();
    }
}
