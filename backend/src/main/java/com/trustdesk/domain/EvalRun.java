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

    @Column(name = "prompt_version", nullable = false)
    private String promptVersion;

    @Column(name = "chat_model")
    private String chatModel;

    @Column(name = "provider_name")
    private String providerName;

    @Column(name = "run_label")
    private String runLabel;

    @Column(name = "avg_latency_ms")
    private Long avgLatencyMs;

    @Column(name = "total_duration_ms")
    private Long totalDurationMs;

    protected EvalRun() {
    }

    public EvalRun(OffsetDateTime createdAt, JsonNode emptySummary, String promptVersion,
                   String chatModel, String providerName, String runLabel) {
        this.status = "PENDING";
        this.totalCases = 0;
        this.summaryMetrics = emptySummary;
        this.createdAt = createdAt;
        this.promptVersion = promptVersion;
        this.chatModel = chatModel;
        this.providerName = providerName;
        this.runLabel = runLabel;
    }

    public EvalRun(OffsetDateTime createdAt, JsonNode emptySummary) {
        this(createdAt, emptySummary, "v1.0", null, null, null);
    }

    public void start(OffsetDateTime time) {
        this.status = "RUNNING";
        this.startedAt = time;
    }

    public void complete(int total, JsonNode summary, OffsetDateTime time,
                         String actualChatModel, long averageLatencyMs, long durationMs) {
        this.status = "COMPLETED";
        this.totalCases = total;
        this.summaryMetrics = summary;
        this.completedAt = time;
        this.chatModel = actualChatModel;
        this.avgLatencyMs = averageLatencyMs;
        this.totalDurationMs = durationMs;
    }

    public void fail(String message, int total, JsonNode summary, OffsetDateTime time,
                     String actualChatModel, long averageLatencyMs, long durationMs) {
        this.status = "FAILED";
        this.errorMessage = message;
        this.totalCases = total;
        this.summaryMetrics = summary;
        this.completedAt = time;
        this.chatModel = actualChatModel;
        this.avgLatencyMs = averageLatencyMs;
        this.totalDurationMs = durationMs;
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

    public String getPromptVersion() {
        return promptVersion;
    }

    public String getChatModel() {
        return chatModel;
    }

    public String getProviderName() {
        return providerName;
    }

    public String getRunLabel() {
        return runLabel;
    }

    public Long getAvgLatencyMs() {
        return avgLatencyMs;
    }

    public Long getTotalDurationMs() {
        return totalDurationMs;
    }
}
