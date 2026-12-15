package com.trustdesk.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.trustdesk.domain.AiTrace;

public interface AiTraceRepository extends JpaRepository<AiTrace, java.util.UUID> {

    @Query("""
            select trace from AiTrace trace
            where (:ticketId is null or trace.ticket.ticketId = :ticketId)
            """)
    Page<AiTrace> findFiltered(@Param("ticketId") String ticketId, Pageable pageable);

    Page<AiTrace> findByTicket_TicketIdOrderByCreatedAtDesc(String ticketId, Pageable pageable);
}
