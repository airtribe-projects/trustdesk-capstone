package com.trustdesk.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.TicketCreateRequest;
import com.trustdesk.domain.Customer;
import com.trustdesk.domain.Ticket;
import com.trustdesk.repository.CustomerRepository;
import com.trustdesk.repository.OrderRepository;
import com.trustdesk.repository.TicketRepository;
import org.junit.jupiter.api.Test;

class TicketCreationServiceTest {

    @Test
    void createsOpenTicketAndSeedsInitialCustomerMessage() {
        Customer customer = new Customer("cust_1007", "Mira Shah", "mira@example.com", "standard",
                "IN", LocalDate.parse("2025-08-14"), true, new ObjectMapper().createArrayNode());
        CustomerRepository customers = mock(CustomerRepository.class);
        TicketRepository tickets = mock(TicketRepository.class);
        TicketMessageService messages = mock(TicketMessageService.class);
        when(customers.findById("cust_1007")).thenReturn(Optional.of(customer));

        TicketCreationService service = new TicketCreationService(customers,
                mock(OrderRepository.class), tickets, messages, new DtoMapper());
        var response = service.create(new TicketCreateRequest("cust_1007", null, "Web",
                "  New issue  ", "  Please help.  "));

        assertThat(response.ticketId()).startsWith("tkt_custom_");
        assertThat(response.customerId()).isEqualTo("cust_1007");
        assertThat(response.channel()).isEqualTo("web");
        assertThat(response.status()).isEqualTo("open");
        assertThat(response.subject()).isEqualTo("New issue");
        org.mockito.ArgumentCaptor<Ticket> savedTicket = org.mockito.ArgumentCaptor.forClass(Ticket.class);
        verify(tickets).saveAndFlush(savedTicket.capture());
        assertThat(savedTicket.getValue().getBody()).isEqualTo("Please help.");
        verify(messages).ensureInitialMessage(savedTicket.getValue());
    }

    @Test
    void returnsNotFoundWhenCustomerDoesNotExist() {
        CustomerRepository customers = mock(CustomerRepository.class);
        when(customers.findById("missing")).thenReturn(Optional.empty());
        TicketCreationService service = new TicketCreationService(customers,
                mock(OrderRepository.class), mock(TicketRepository.class),
                mock(TicketMessageService.class), new DtoMapper());

        assertThatThrownBy(() -> service.create(new TicketCreateRequest(
                "missing", null, "email", "Subject", "Message")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Customer not found");
    }
}
