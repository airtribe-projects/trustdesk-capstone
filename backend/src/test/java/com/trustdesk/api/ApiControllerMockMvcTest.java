package com.trustdesk.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustdesk.api.dto.ActionApprovalResponse;
import com.trustdesk.api.dto.AuditEventResponse;
import com.trustdesk.api.dto.EvalComparisonResponse;
import com.trustdesk.domain.EvalRun;
import com.trustdesk.service.AuditEventService;
import com.trustdesk.service.EvalRunnerService;
import com.trustdesk.service.ToolActionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ApiControllerMockMvcTest {

    private final ToolActionService toolActionService = mock(ToolActionService.class);
    private final EvalRunnerService evalRunnerService = mock(EvalRunnerService.class);
    private final AuditEventService auditEventService = mock(AuditEventService.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new ToolActionController(toolActionService),
                        new EvalController(evalRunnerService),
                        new AuditEventController(auditEventService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void auditTrailEndpointReturnsChronologicalEventsFromService() throws Exception {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        when(auditEventService.list("tkt_9008")).thenReturn(java.util.List.of(
                new AuditEventResponse(firstId, "tkt_9008", UUID.randomUUID(), "ACTION_PROPOSED",
                        "ai@trustdesk.ai", "AI", "AI recommendation.", objectMapper.createObjectNode(),
                        java.time.OffsetDateTime.parse("2026-12-16T10:00:00Z")),
                new AuditEventResponse(secondId, "tkt_9008", UUID.randomUUID(), "ACTION_APPROVED",
                        "supervisor@trustdesk.ai", "SUPERVISOR", "Approved.", objectMapper.createObjectNode(),
                        java.time.OffsetDateTime.parse("2026-12-16T10:01:00Z"))));

        mockMvc.perform(get("/api/v1/tickets/tkt_9008/audit-events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventType").value("ACTION_PROPOSED"))
                .andExpect(jsonPath("$[1].eventType").value("ACTION_APPROVED"))
                .andExpect(jsonPath("$[1].actorRole").value("SUPERVISOR"));
    }

    @Test
    void approvalEndpointRequiresAndForwardsTheIdempotencyKey() throws Exception {
        UUID actionId = UUID.randomUUID();
        UUID traceId = UUID.randomUUID();
        var result = objectMapper.createObjectNode().put("status", "REVIEW_STARTED");
        when(toolActionService.approve(eq(actionId), eq("key-123"), eq(null), any()))
                .thenReturn(new ActionApprovalResponse(actionId, "EXECUTED", result,
                        "key-123", "supervisor@trustdesk.ai", false, traceId.toString(), traceId.toString()));

        mockMvc.perform(post("/api/v1/actions/{actionId}/approve", actionId)
                        .header("Idempotency-Key", "key-123")
                        .principal(UsernamePasswordAuthenticationToken.authenticated(
                                "supervisor@trustdesk.ai", null,
                                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                        "ROLE_SUPERVISOR")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXECUTED"))
                .andExpect(jsonPath("$.executionResult.status").value("REVIEW_STARTED"))
                .andExpect(jsonPath("$.replayed").value(false));

        verify(toolActionService).approve(eq(actionId), eq("key-123"), eq(null), any());
    }

    @Test
    void differentKeyAfterExecutionIsReturnedAsConflictProblemDetail() throws Exception {
        UUID actionId = UUID.randomUUID();
        when(toolActionService.approve(eq(actionId), eq("different-key"), eq(null), any()))
                .thenThrow(ApiException.conflict("Action was already executed with a different Idempotency-Key"));

        mockMvc.perform(post("/api/v1/actions/{actionId}/approve", actionId)
                        .header("Idempotency-Key", "different-key")
                        .principal(UsernamePasswordAuthenticationToken.authenticated(
                                "supervisor@trustdesk.ai", null, java.util.List.of())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("idempotency_conflict"));
    }

    @Test
    void agentApprovalForbiddenResponseUsesProblemDetail() throws Exception {
        UUID actionId = UUID.randomUUID();
        when(toolActionService.approve(eq(actionId), eq("key-agent"), eq(null), any()))
                .thenThrow(com.trustdesk.api.ApiException.forbidden(
                        "Supervisor role is required to approve or reject sensitive actions."));

        mockMvc.perform(post("/api/v1/actions/{actionId}/approve", actionId)
                        .header("Idempotency-Key", "key-agent")
                        .principal(UsernamePasswordAuthenticationToken.authenticated(
                                "agent@trustdesk.ai", null,
                                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                        "ROLE_AGENT")))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("forbidden"))
                .andExpect(jsonPath("$.detail").value(
                        "Supervisor role is required to approve or reject sensitive actions."));
    }

    @Test
    void supervisorReviewNoteIsAcceptedAndForwarded() throws Exception {
        UUID actionId = UUID.randomUUID();
        var result = objectMapper.createObjectNode().put("status", "REVIEW_STARTED");
        when(toolActionService.approve(eq(actionId), eq("key-note"), eq("Checked the order history."), any()))
                .thenReturn(new ActionApprovalResponse(actionId, "EXECUTED", result,
                        "key-note", "supervisor@trustdesk.ai", false, "approval-trace", "execution-trace"));

        mockMvc.perform(post("/api/v1/actions/{actionId}/approve", actionId)
                        .header("Idempotency-Key", "key-note")
                        .contentType(APPLICATION_JSON)
                        .content("{\"reviewNote\":\"Checked the order history.\"}")
                        .principal(UsernamePasswordAuthenticationToken.authenticated(
                                "supervisor@trustdesk.ai", null,
                                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                        "ROLE_SUPERVISOR")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewedBy").value("supervisor@trustdesk.ai"));

        verify(toolActionService).approve(eq(actionId), eq("key-note"),
                eq("Checked the order history."), any());
    }

    @Test
    void agentRejectForbiddenResponseUsesProblemDetail() throws Exception {
        UUID actionId = UUID.randomUUID();
        when(toolActionService.reject(eq(actionId), eq("Agent note"), any()))
                .thenThrow(ApiException.forbidden(
                        "Supervisor role is required to approve or reject sensitive actions."));

        mockMvc.perform(post("/api/v1/actions/{actionId}/reject", actionId)
                        .contentType(APPLICATION_JSON)
                        .content("{\"reason\":\"Agent note\"}")
                        .principal(UsernamePasswordAuthenticationToken.authenticated(
                                "agent@trustdesk.ai", null,
                                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                        "ROLE_AGENT")))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("forbidden"));
    }

    @Test
    void evaluationRunEndpointReturnsAcceptedAndStartsBackgroundWork() throws Exception {
        UUID evalRunId = UUID.randomUUID();
        EvalRun run = mock(EvalRun.class);
        when(run.getId()).thenReturn(evalRunId);
        when(evalRunnerService.createRun(null)).thenReturn(run);

        mockMvc.perform(post("/api/v1/evals/run"))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", "http://localhost/api/v1/evals/" + evalRunId))
                .andExpect(jsonPath("$.evalRunId").value(evalRunId.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"));

        verify(evalRunnerService).runAsync(evalRunId);
    }

    @Test
    void comparisonEndpointReturnsStructuredComparison() throws Exception {
        UUID baselineId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        var summary = new EvalComparisonResponse.RunSummary(baselineId,
                java.time.OffsetDateTime.parse("2026-01-01T00:00:00Z"),
                "v2.0", "mock", "baseline", 100, 100, 100, 100, 100, 80L);
        var candidate = new EvalComparisonResponse.RunSummary(candidateId,
                java.time.OffsetDateTime.parse("2026-01-02T00:00:00Z"),
                "v2.0", "mock", "candidate", 75, 100, 50, 100, 75, 100L);
        when(evalRunnerService.compare(baselineId, candidateId)).thenReturn(
                new EvalComparisonResponse(summary, candidate,
                        new EvalComparisonResponse.MetricDeltas(-25, 0, -50, 0, -25, 20),
                        true, java.util.List.of(new EvalComparisonResponse.CaseDiff(
                                "eval_001", "tkt_9001", true, false, "REGRESSED", "Case changed from pass to fail."))));

        mockMvc.perform(get("/api/v1/evals/compare")
                        .param("baselineRunId", baselineId.toString())
                        .param("candidateRunId", candidateId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deltas.triageAccuracy").value(-25))
                .andExpect(jsonPath("$.regressionDetected").value(true))
                .andExpect(jsonPath("$.caseDiffs[0].status").value("REGRESSED"));
    }

    @Test
    void comparisonEndpointReturnsNotFoundForInvalidRunIdAndBadRequestForSameIds() throws Exception {
        UUID id = UUID.randomUUID();
        when(evalRunnerService.compare(eq(id), eq(id)))
                .thenThrow(ApiException.badRequest("Baseline and candidate evaluation run IDs must be different."));

        mockMvc.perform(get("/api/v1/evals/compare")
                        .param("baselineRunId", "not-a-uuid")
                        .param("candidateRunId", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"));

        mockMvc.perform(get("/api/v1/evals/compare")
                        .param("baselineRunId", id.toString())
                        .param("candidateRunId", id.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("bad_request"));

        mockMvc.perform(get("/api/v1/evals/compare")
                        .param("baselineRunId", id.toString()))
                .andExpect(status().isBadRequest());
    }
}
