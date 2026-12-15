package com.trustdesk.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.trustdesk.domain.Ticket;

public interface TicketRepository extends JpaRepository<Ticket, String> {

    @Query("""
            select t from Ticket t
            where (:status is null or lower(t.status) = :status)
              and (:category is null or lower(t.triageCategory) = :category)
              and (:priority is null or lower(t.priority) = :priority)
              and (:escalated is null or t.escalationFlag = :escalated)
            """)
    Page<Ticket> findFiltered(@Param("status") String status,
                              @Param("category") String category,
                              @Param("priority") String priority,
                              @Param("escalated") Boolean escalated,
                              Pageable pageable);
}
