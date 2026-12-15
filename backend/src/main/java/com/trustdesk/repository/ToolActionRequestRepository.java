package com.trustdesk.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import com.trustdesk.domain.ToolActionRequest;

public interface ToolActionRequestRepository extends JpaRepository<ToolActionRequest, java.util.UUID> {

    List<ToolActionRequest> findByTicket_TicketIdAndStatusInOrderByCreatedAtDesc(
            String ticketId, Collection<String> statuses);

    Optional<ToolActionRequest> findByIdempotencyKey(String idempotencyKey);

    Optional<ToolActionRequest> findByExecutionIdempotencyKey(String executionIdempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select action from ToolActionRequest action where action.id = :id")
    Optional<ToolActionRequest> findByIdForUpdate(@Param("id") java.util.UUID id);
}
