package com.trustdesk.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustdesk.api.dto.ActionApprovalResponse;
import com.trustdesk.domain.EvalRun;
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
    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new ToolActionController(toolActionService),
                        new EvalController(evalRunnerService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void approvalEndpointRequiresAndForwardsTheIdempotencyKey() throws Exception {
        UUID actionId = UUID.randomUUID();
        UUID traceId = UUID.randomUUID();
        var result = objectMapper.createObjectNode().put("status", "REVIEW_STARTED");
        when(toolActionService.approve(eq(actionId), eq("key-123"), any()))
                .thenReturn(new ActionApprovalResponse(actionId, "EXECUTED", result,
                        "key-123", "agent@trustdesk.ai", false, traceId.toString(), traceId.toString()));

        mockMvc.perform(post("/api/v1/actions/{actionId}/approve", actionId)
                        .header("Idempotency-Key", "key-123")
                        .principal(UsernamePasswordAuthenticationToken.authenticated(
                                "agent@trustdesk.ai", null, java.util.List.of())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXECUTED"))
                .andExpect(jsonPath("$.executionResult.status").value("REVIEW_STARTED"))
                .andExpect(jsonPath("$.replayed").value(false));

        verify(toolActionService).approve(eq(actionId), eq("key-123"), any());
    }

    @Test
    void differentKeyAfterExecutionIsReturnedAsConflictProblemDetail() throws Exception {
        UUID actionId = UUID.randomUUID();
        when(toolActionService.approve(eq(actionId), eq("different-key"), any()))
                .thenThrow(ApiException.conflict("Action was already executed with a different Idempotency-Key"));

        mockMvc.perform(post("/api/v1/actions/{actionId}/approve", actionId)
                        .header("Idempotency-Key", "different-key")
                        .principal(UsernamePasswordAuthenticationToken.authenticated(
                                "agent@trustdesk.ai", null, java.util.List.of())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("idempotency_conflict"));
    }

    @Test
    void evaluationRunEndpointReturnsAcceptedAndStartsBackgroundWork() throws Exception {
        UUID evalRunId = UUID.randomUUID();
        EvalRun run = mock(EvalRun.class);
        when(run.getId()).thenReturn(evalRunId);
        when(evalRunnerService.createRun()).thenReturn(run);

        mockMvc.perform(post("/api/v1/evals/run"))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", "http://localhost/api/v1/evals/" + evalRunId))
                .andExpect(jsonPath("$.evalRunId").value(evalRunId.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"));

        verify(evalRunnerService).runAsync(evalRunId);
    }
}
