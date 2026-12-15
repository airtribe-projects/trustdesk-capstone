package com.trustdesk.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.trustdesk.domain.TicketDraft;

public interface TicketDraftRepository extends JpaRepository<TicketDraft, java.util.UUID> {

    Optional<TicketDraft> findFirstByTicket_TicketIdOrderByCreatedAtDesc(String ticketId);
}
