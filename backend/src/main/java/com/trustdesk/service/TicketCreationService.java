package com.trustdesk.service;

import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.UUID;

import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.TicketCreateRequest;
import com.trustdesk.api.dto.TicketSummaryResponse;
import com.trustdesk.domain.Customer;
import com.trustdesk.domain.Order;
import com.trustdesk.domain.Ticket;
import com.trustdesk.repository.CustomerRepository;
import com.trustdesk.repository.OrderRepository;
import com.trustdesk.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketCreationService {

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final TicketRepository ticketRepository;
    private final TicketMessageService ticketMessageService;
    private final DtoMapper dtoMapper;

    public TicketCreationService(CustomerRepository customerRepository,
                                 OrderRepository orderRepository,
                                 TicketRepository ticketRepository,
                                 TicketMessageService ticketMessageService,
                                 DtoMapper dtoMapper) {
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.ticketRepository = ticketRepository;
        this.ticketMessageService = ticketMessageService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional
    public TicketSummaryResponse create(TicketCreateRequest request) {
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> ApiException.notFound("Customer", request.customerId()));
        Order order = request.orderId() == null || request.orderId().isBlank()
                ? null
                : orderRepository.findById(request.orderId())
                        .orElseThrow(() -> ApiException.notFound("Order", request.orderId()));
        if (order != null && !order.getCustomer().getCustomerId().equals(customer.getCustomerId())) {
            throw ApiException.badRequest("The selected order does not belong to the selected customer.");
        }

        String channel = request.channel().trim().toLowerCase(Locale.ROOT);
        if (!channel.equals("email") && !channel.equals("chat") && !channel.equals("web")) {
            throw ApiException.badRequest("Channel must be Email, Chat, or Web.");
        }
        String ticketId = generateTicketId();
        Ticket ticket = new Ticket(ticketId, customer, order, channel, request.subject().trim(),
                request.body().trim(), OffsetDateTime.now(), "open", null, null, null, false, null);
        ticketRepository.saveAndFlush(ticket);
        ticketMessageService.ensureInitialMessage(ticket);
        return dtoMapper.toSummary(ticket);
    }

    private String generateTicketId() {
        String id;
        do {
            id = "tkt_custom_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        } while (ticketRepository.existsById(id));
        return id;
    }
}
