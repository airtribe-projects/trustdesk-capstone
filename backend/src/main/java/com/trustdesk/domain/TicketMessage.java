package com.trustdesk.domain;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "ticket_messages")
public class TicketMessage {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @Column(name = "sender_role", nullable = false)
    private String senderRole;

    @Column(name = "sender_name", nullable = false)
    private String senderName;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(name = "trace_id")
    private UUID traceId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected TicketMessage() {
    }

    public TicketMessage(UUID id, Ticket ticket, String senderRole, String senderName,
                         String body, UUID traceId, OffsetDateTime createdAt) {
        this.id = id;
        this.ticket = ticket;
        this.senderRole = senderRole;
        this.senderName = senderName;
        this.body = body;
        this.traceId = traceId;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public Ticket getTicket() {
        return ticket;
    }

    public String getSenderRole() {
        return senderRole;
    }

    public String getSenderName() {
        return senderName;
    }

    public String getBody() {
        return body;
    }

    public UUID getTraceId() {
        return traceId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
