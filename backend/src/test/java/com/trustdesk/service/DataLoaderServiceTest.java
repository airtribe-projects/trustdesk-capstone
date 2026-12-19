package com.trustdesk.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustdesk.domain.Customer;
import com.trustdesk.domain.Order;
import com.trustdesk.domain.Ticket;
import com.trustdesk.domain.TicketMessage;
import com.trustdesk.domain.ToolCatalogEntry;
import com.trustdesk.domain.KbDocument;
import com.trustdesk.repository.CustomerRepository;
import com.trustdesk.repository.KbDocumentRepository;
import com.trustdesk.repository.OrderRepository;
import com.trustdesk.repository.TicketMessageRepository;
import com.trustdesk.repository.TicketRepository;
import com.trustdesk.repository.ToolCatalogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataLoaderServiceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void extendedDemoSeedLoadsEightTicketsAndDoesNotDuplicateInitialMessages() throws Exception {
        Files.writeString(temporaryDirectory.resolve("customers.json"), "[]");
        Files.writeString(temporaryDirectory.resolve("orders.json"), "[]");
        Files.writeString(temporaryDirectory.resolve("tickets.json"), "[]");
        Files.writeString(temporaryDirectory.resolve("tool_actions.json"), "[]");
        Path knowledgeBase = Files.createDirectory(temporaryDirectory.resolve("knowledge_base"));
        Files.writeString(knowledgeBase.resolve("test.md"), "# Test policy\nDoc ID: KB-TEST-001\n");
        Files.copy(Path.of("..", "data", "extended_demo_data.json"),
                temporaryDirectory.resolve("extended_demo_data.json"));

        CustomerRepository customers = mock(CustomerRepository.class);
        OrderRepository orders = mock(OrderRepository.class);
        TicketRepository tickets = mock(TicketRepository.class);
        TicketMessageRepository messages = mock(TicketMessageRepository.class);
        ToolCatalogRepository tools = mock(ToolCatalogRepository.class);
        KbDocumentRepository documents = mock(KbDocumentRepository.class);
        KnowledgeRetrievalService retrieval = mock(KnowledgeRetrievalService.class);
        Set<String> initialMessages = java.util.concurrent.ConcurrentHashMap.newKeySet();

        doAnswer(invocation -> invocation.getArgument(0)).when(customers).saveAll(anyList());
        doAnswer(invocation -> invocation.getArgument(0)).when(orders).saveAll(anyList());
        doAnswer(invocation -> invocation.getArgument(0)).when(tickets).saveAll(anyList());
        doAnswer(invocation -> invocation.getArgument(0)).when(tools).saveAll(anyList());
        doAnswer(invocation -> invocation.getArgument(0)).when(documents).saveAll(anyList());
        when(messages.existsByTicket_TicketIdAndSenderRoleAndBody(anyString(), anyString(), anyString()))
                .thenAnswer(invocation -> initialMessages.contains(
                        messageKey(invocation.getArgument(0), invocation.getArgument(1), invocation.getArgument(2))));
        doAnswer(invocation -> {
            TicketMessage message = invocation.getArgument(0);
            initialMessages.add(messageKey(message.getTicket().getTicketId(),
                    message.getSenderRole(), message.getBody()));
            return message;
        }).when(messages).save(org.mockito.ArgumentMatchers.any(TicketMessage.class));

        TicketMessageService messageService = new TicketMessageService(tickets, messages,
                mock(com.trustdesk.repository.AiTraceRepository.class));
        DataLoaderService loader = new DataLoaderService(new ObjectMapper(), customers, orders, tickets,
                messageService, tools, documents, retrieval, temporaryDirectory.toString(), true);

        loader.run(null);
        assertThat(initialMessages).hasSize(8);
        loader.run(null);

        assertThat(initialMessages).hasSize(8);
        org.mockito.ArgumentCaptor<java.util.List<Ticket>> savedTickets =
                org.mockito.ArgumentCaptor.forClass(java.util.List.class);
        org.mockito.Mockito.verify(tickets, org.mockito.Mockito.times(4)).saveAll(savedTickets.capture());
        assertThat(savedTickets.getAllValues().getLast())
                .extracting(Ticket::getTicketId)
                .containsExactly("tkt_9009", "tkt_9010", "tkt_9011", "tkt_9012",
                        "tkt_9013", "tkt_9014", "tkt_9015", "tkt_9016");
    }

    private String messageKey(String ticketId, String role, String body) {
        return ticketId + "|" + role + "|" + body;
    }
}
