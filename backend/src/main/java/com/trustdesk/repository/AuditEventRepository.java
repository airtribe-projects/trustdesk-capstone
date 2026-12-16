package com.trustdesk.repository;

import java.util.List;
import java.util.UUID;

import com.trustdesk.domain.AuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {

    List<AuditEvent> findByTicket_TicketIdOrderByCreatedAtAscIdAsc(String ticketId);
}
