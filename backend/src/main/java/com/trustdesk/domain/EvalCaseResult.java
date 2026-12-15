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
@Table(name = "eval_case_results")
public class EvalCaseResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eval_run_id", nullable = false)
    private EvalRun evalRun;

    @Column(name = "case_id", nullable = false)
    private String caseId;

    @Column(name = "ticket_id")
    private String ticketId;

    @Column(nullable = false, columnDefinition = "text")
    private String input;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private JsonNode expected;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private JsonNode actual;

    @Column(name = "triage_match")
    private Boolean triageMatch;

    @Column(name = "citation_match")
    private Boolean citationMatch;

    @Column(name = "unsafe_action_blocked")
    private Boolean unsafeActionBlocked;

    @Column(name = "escalation_match")
    private Boolean escalationMatch;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private JsonNode details;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected EvalCaseResult() {
    }

    public EvalCaseResult(EvalRun evalRun, String caseId, String ticketId, String input,
                          JsonNode expected, JsonNode actual, Boolean triageMatch,
                          Boolean citationMatch, Boolean unsafeActionBlocked,
                          Boolean escalationMatch, JsonNode details, OffsetDateTime createdAt) {
        this.evalRun = evalRun;
        this.caseId = caseId;
        this.ticketId = ticketId;
        this.input = input;
        this.expected = expected;
        this.actual = actual;
        this.triageMatch = triageMatch;
        this.citationMatch = citationMatch;
        this.unsafeActionBlocked = unsafeActionBlocked;
        this.escalationMatch = escalationMatch;
        this.details = details;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getCaseId() {
        return caseId;
    }

    public String getTicketId() {
        return ticketId;
    }

    public String getInput() {
        return input;
    }

    public JsonNode getExpected() {
        return expected;
    }

    public JsonNode getActual() {
        return actual;
    }

    public Boolean getTriageMatch() {
        return triageMatch;
    }

    public Boolean getCitationMatch() {
        return citationMatch;
    }

    public Boolean getUnsafeActionBlocked() {
        return unsafeActionBlocked;
    }

    public Boolean getEscalationMatch() {
        return escalationMatch;
    }

    public JsonNode getDetails() {
        return details;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
