package com.trustdesk.domain;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "eval_runs")
public class EvalRun {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String status;

    @Column(name = "started_at")
    private OffsetDateTime startedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @Column(name = "total_cases", nullable = false)
    private int totalCases;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "summary_metrics", nullable = false, columnDefinition = "jsonb")
    private JsonNode summaryMetrics;

    @Column(name = "error_message")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected EvalRun() {
    }

    public EvalRun(OffsetDateTime createdAt, JsonNode emptySummary) {
        this.status = "PENDING";
        this.totalCases = 0;
        this.summaryMetrics = emptySummary;
        this.createdAt = createdAt;
    }

    public void start(OffsetDateTime time) {
        this.status = "RUNNING";
        this.startedAt = time;
    }

    public void complete(int total, JsonNode summary, OffsetDateTime time) {
        this.status = "COMPLETED";
        this.totalCases = total;
        this.summaryMetrics = summary;
        this.completedAt = time;
    }

    public void fail(String message, int total, JsonNode summary, OffsetDateTime time) {
        this.status = "FAILED";
        this.errorMessage = message;
        this.totalCases = total;
        this.summaryMetrics = summary;
        this.completedAt = time;
    }

    public UUID getId() {
        return id;
    }

    public String getStatus() {
        return status;
    }

    public OffsetDateTime getStartedAt() {
        return startedAt;
    }

    public OffsetDateTime getCompletedAt() {
        return completedAt;
    }

    public int getTotalCases() {
        return totalCases;
    }

    public JsonNode getSummaryMetrics() {
        return summaryMetrics;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
