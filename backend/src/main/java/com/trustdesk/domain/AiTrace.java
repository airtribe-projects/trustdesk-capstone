package com.trustdesk.domain;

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
@Table(name = "ai_traces")
public class AiTrace {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @Column(name = "run_type", nullable = false)
    private String runType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "retrieved_doc_ids", nullable = false, columnDefinition = "jsonb")
    private JsonNode retrievedDocIds;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tool_actions", nullable = false, columnDefinition = "jsonb")
    private JsonNode toolActions;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "guardrail_result", nullable = false, columnDefinition = "jsonb")
    private JsonNode guardrailResult;

    @Column(name = "final_status", nullable = false)
    private String finalStatus;

    @Column(name = "model_used")
    private String modelUsed;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected AiTrace() {
    }

    public AiTrace(Ticket ticket, String runType, JsonNode retrievedDocIds,
                   JsonNode toolActions, JsonNode guardrailResult, String finalStatus,
                   String modelUsed, long latencyMs, OffsetDateTime createdAt) {
        this.ticket = ticket;
        this.runType = runType;
        this.retrievedDocIds = retrievedDocIds;
        this.toolActions = toolActions;
        this.guardrailResult = guardrailResult;
        this.finalStatus = finalStatus;
        this.modelUsed = modelUsed;
        this.latencyMs = latencyMs;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public Ticket getTicket() {
        return ticket;
    }

    public String getRunType() {
        return runType;
    }

    public JsonNode getRetrievedDocIds() {
        return retrievedDocIds;
    }

    public JsonNode getToolActions() {
        return toolActions;
    }

    public JsonNode getGuardrailResult() {
        return guardrailResult;
    }

    public String getFinalStatus() {
        return finalStatus;
    }

    public String getModelUsed() {
        return modelUsed;
    }

    public Long getLatencyMs() {
        return latencyMs;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
