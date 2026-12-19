package com.trustdesk.domain;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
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
@Table(name = "tool_action_requests")
public class ToolActionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tool_name", nullable = false)
    private ToolCatalogEntry tool;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private JsonNode payload;

    @Column(nullable = false)
    private String status;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "execution_idempotency_key", unique = true)
    private String executionIdempotencyKey;

    @Column(name = "recommended_by", nullable = false)
    private String recommendedBy;

    @Column(name = "reviewed_by")
    private String reviewedBy;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "review_note")
    private String reviewNote;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "execution_result", columnDefinition = "jsonb")
    private JsonNode executionResult;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "trace_retrieved_doc_ids", nullable = false, columnDefinition = "jsonb")
    private JsonNode traceRetrievedDocIds = JsonNodeFactory.instance.arrayNode();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "trace_guardrail_result", nullable = false, columnDefinition = "jsonb")
    private JsonNode traceGuardrailResult = JsonNodeFactory.instance.objectNode();

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ToolActionRequest() {
    }

    public ToolActionRequest(Ticket ticket, ToolCatalogEntry tool, JsonNode payload, String status,
                             String idempotencyKey, String recommendedBy, OffsetDateTime createdAt) {
        this(ticket, tool, payload, status, idempotencyKey, recommendedBy, createdAt,
                JsonNodeFactory.instance.arrayNode(), JsonNodeFactory.instance.objectNode());
    }

    public ToolActionRequest(Ticket ticket, ToolCatalogEntry tool, JsonNode payload, String status,
                             String idempotencyKey, String recommendedBy, OffsetDateTime createdAt,
                             JsonNode traceRetrievedDocIds, JsonNode traceGuardrailResult) {
        this.ticket = ticket;
        this.tool = tool;
        this.payload = payload;
        this.status = status;
        this.idempotencyKey = idempotencyKey;
        this.recommendedBy = recommendedBy;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
        this.traceRetrievedDocIds = traceRetrievedDocIds == null
                ? JsonNodeFactory.instance.arrayNode() : traceRetrievedDocIds;
        this.traceGuardrailResult = traceGuardrailResult == null
                ? JsonNodeFactory.instance.objectNode() : traceGuardrailResult;
    }

    public UUID getId() {
        return id;
    }

    public Ticket getTicket() {
        return ticket;
    }

    public ToolCatalogEntry getTool() {
        return tool;
    }

    public JsonNode getPayload() {
        return payload;
    }

    public String getStatus() {
        return status;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getExecutionIdempotencyKey() {
        return executionIdempotencyKey;
    }

    public String getRecommendedBy() {
        return recommendedBy;
    }

    public String getReviewedBy() {
        return reviewedBy;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public String getReviewNote() {
        return reviewNote;
    }

    public JsonNode getExecutionResult() {
        return executionResult;
    }

    public JsonNode getTraceRetrievedDocIds() {
        return traceRetrievedDocIds;
    }

    public JsonNode getTraceGuardrailResult() {
        return traceGuardrailResult;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void approve(String actor, String executionKey, String note, OffsetDateTime updatedAt) {
        this.status = "APPROVED";
        this.reviewedBy = actor;
        this.executionIdempotencyKey = executionKey;
        this.reviewNote = note;
        this.updatedAt = updatedAt;
    }

    public void execute(JsonNode result, OffsetDateTime updatedAt) {
        this.status = "EXECUTED";
        this.executionResult = result;
        this.updatedAt = updatedAt;
    }

    public void reject(String actor, String reason, OffsetDateTime updatedAt) {
        this.status = "REJECTED";
        this.reviewedBy = actor;
        this.rejectionReason = reason;
        this.reviewNote = reason;
        this.updatedAt = updatedAt;
    }
}
