package com.trustdesk.repository;

import java.util.List;
import java.util.UUID;

import com.trustdesk.domain.TicketMessage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketMessageRepository extends JpaRepository<TicketMessage, UUID> {

    List<TicketMessage> findByTicket_TicketIdOrderByCreatedAtAscIdAsc(String ticketId);

    boolean existsByTicket_TicketIdAndSenderRoleAndBody(String ticketId, String senderRole, String body);
}
