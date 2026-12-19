package com.trustdesk.domain;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "ticket_drafts")
public class TicketDraft {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @Column(name = "reply_text", nullable = false, columnDefinition = "text")
    private String replyText;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "cited_doc_ids", nullable = false, columnDefinition = "jsonb")
    private JsonNode citedDocIds;

    @Column(precision = 4, scale = 3)
    private BigDecimal confidence;

    @Column(name = "refused_or_escalated", nullable = false)
    private boolean refusedOrEscalated;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected TicketDraft() {
    }

    public TicketDraft(Ticket ticket, String replyText, JsonNode citedDocIds,
                       BigDecimal confidence, boolean refusedOrEscalated,
                       OffsetDateTime createdAt) {
        this.ticket = ticket;
        this.replyText = replyText;
        this.citedDocIds = citedDocIds;
        this.confidence = confidence;
        this.refusedOrEscalated = refusedOrEscalated;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public Ticket getTicket() {
        return ticket;
    }

    public String getReplyText() {
        return replyText;
    }

    public JsonNode getCitedDocIds() {
        return citedDocIds;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public boolean isRefusedOrEscalated() {
        return refusedOrEscalated;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
