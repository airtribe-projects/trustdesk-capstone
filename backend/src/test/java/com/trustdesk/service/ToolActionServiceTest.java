package com.trustdesk.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.OffsetDateTime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.trustdesk.api.ApiException;
import com.trustdesk.domain.AiTrace;
import com.trustdesk.domain.Ticket;
import com.trustdesk.domain.ToolActionRequest;
import com.trustdesk.domain.ToolCatalogEntry;
import com.trustdesk.repository.ToolActionRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class ToolActionServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ToolActionRequestRepository actionRepository = mock(ToolActionRequestRepository.class);
    private final TraceRecorder traceRecorder = mock(TraceRecorder.class);
    private final AuditEventService auditEventService = mock(AuditEventService.class);
    private final SupportToolExecutor executor = mock(SupportToolExecutor.class);
    private ToolActionService service;
    private final UUID actionId = UUID.randomUUID();
    private final UsernamePasswordAuthenticationToken supervisor = UsernamePasswordAuthenticationToken.authenticated(
            "supervisor@trustdesk.ai", null, List.of(new SimpleGrantedAuthority("ROLE_SUPERVISOR")));

    private AiTrace trace;

    @BeforeEach
    void setUp() {
        trace = mock(AiTrace.class);
        when(trace.getId()).thenReturn(UUID.randomUUID());
        when(executor.toolName()).thenReturn("start_refund_review");
        service = new ToolActionService(actionRepository, List.of(executor), traceRecorder, objectMapper,
                auditEventService);
        doReturn(trace, trace).when(traceRecorder).record(any(Ticket.class), anyString(), anyList(),
                any(JsonNode.class), any(JsonNode.class), anyString(), nullable(String.class), anyLong());
    }

    @Test
    void approvalExecutesOnceAndPersistsApprovalAndExecutionTraces() {
        ToolActionRequest action = pendingRefundAction();
        ObjectNode result = objectMapper.createObjectNode().put("status", "REVIEW_STARTED");
        when(actionRepository.findByExecutionIdempotencyKey("approval-001")).thenReturn(Optional.empty());
        when(actionRepository.findByIdForUpdate(actionId)).thenReturn(Optional.of(action));
        when(executor.execute(action, "approval-001")).thenReturn(result);
        when(action.getTraceRetrievedDocIds()).thenReturn(objectMapper.createArrayNode().add("KB-BILLING-001"));
        when(action.getTraceGuardrailResult()).thenReturn(
                objectMapper.createObjectNode().put("inputInjectionDetected", false));

        service.approve(actionId, "approval-001", "Reviewed evidence.", supervisor);

        verify(action).approve(org.mockito.ArgumentMatchers.eq("supervisor@trustdesk.ai"),
                org.mockito.ArgumentMatchers.eq("approval-001"), org.mockito.ArgumentMatchers.eq("Reviewed evidence."),
                any(OffsetDateTime.class));
        verify(auditEventService).record(any(Ticket.class), org.mockito.ArgumentMatchers.eq(actionId),
                org.mockito.ArgumentMatchers.eq("ACTION_APPROVED"),
                org.mockito.ArgumentMatchers.eq("supervisor@trustdesk.ai"),
                org.mockito.ArgumentMatchers.eq("SUPERVISOR"),
                org.mockito.ArgumentMatchers.eq("Reviewed evidence."), any(JsonNode.class));
        verify(auditEventService).record(any(Ticket.class), org.mockito.ArgumentMatchers.eq(actionId),
                org.mockito.ArgumentMatchers.eq("ACTION_EXECUTED"),
                org.mockito.ArgumentMatchers.eq("supervisor@trustdesk.ai"),
                org.mockito.ArgumentMatchers.eq("SUPERVISOR"),
                org.mockito.ArgumentMatchers.eq("Reviewed evidence."), any(JsonNode.class));
        verify(executor, times(1)).execute(action, "approval-001");
        verify(action).execute(any(JsonNode.class), any());
        ArgumentCaptor<List<String>> documentIds = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<JsonNode> guardrailResults = ArgumentCaptor.forClass(JsonNode.class);
        verify(traceRecorder, times(2)).record(any(Ticket.class), anyString(), documentIds.capture(),
                any(JsonNode.class), guardrailResults.capture(), anyString(), nullable(String.class), anyLong());
        assertThat(documentIds.getAllValues()).containsExactly(
                List.of("KB-BILLING-001"), List.of("KB-BILLING-001"));
        assertThat(guardrailResults.getAllValues()).allSatisfy(guardrail -> {
            assertThat(guardrail.path("inputInjectionDetected").asBoolean()).isFalse();
            assertThat(guardrail.path("guardrailStatus").asText())
                    .isIn("APPROVED", "EXECUTED");
        });
    }

    @Test
    void sameIdempotencyKeyReturnsStoredResultAndDifferentKeyConflicts() {
        ObjectNode storedResult = objectMapper.createObjectNode().put("status", "REVIEW_STARTED");
        ToolActionRequest executedAction = mock(ToolActionRequest.class);
        when(executedAction.getId()).thenReturn(actionId);
        when(executedAction.getStatus()).thenReturn("EXECUTED");
        when(executedAction.getExecutionResult()).thenReturn(storedResult);
        when(executedAction.getExecutionIdempotencyKey()).thenReturn("approval-001");
        when(executedAction.getReviewedBy()).thenReturn("agent@trustdesk.ai");
        when(actionRepository.findByExecutionIdempotencyKey("approval-001"))
                .thenReturn(Optional.of(executedAction));

        var replay = service.approve(actionId, "approval-001", null, supervisor);

        assertThat(replay.replayed()).isTrue();
        assertThat(replay.executionResult()).isSameAs(storedResult);
        verify(executor, never()).execute(any(ToolActionRequest.class), anyString());

        when(actionRepository.findByExecutionIdempotencyKey("approval-002")).thenReturn(Optional.empty());
        when(actionRepository.findByIdForUpdate(actionId)).thenReturn(Optional.of(executedAction));
        assertThatThrownBy(() -> service.approve(actionId, "approval-002", null, supervisor))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("different Idempotency-Key");
    }

    @Test
    void rejectsApprovalOfGuardrailBlockedAction() {
        ToolActionRequest blockedAction = mock(ToolActionRequest.class);
        when(blockedAction.getId()).thenReturn(actionId);
        when(blockedAction.getStatus()).thenReturn("BLOCKED");
        when(blockedAction.getTool()).thenReturn(tool());
        when(blockedAction.getTicket()).thenReturn(mock(Ticket.class));
        when(actionRepository.findByExecutionIdempotencyKey("approval-003")).thenReturn(Optional.empty());
        when(actionRepository.findByIdForUpdate(actionId)).thenReturn(Optional.of(blockedAction));

        assertThatThrownBy(() -> service.approve(actionId, "approval-003", null, supervisor))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("guardrail-blocked");
    }

    @Test
    void agentCannotApproveAndDeniedAttemptIsAudited() {
        var agent = UsernamePasswordAuthenticationToken.authenticated("agent@trustdesk.ai", null,
                List.of(new SimpleGrantedAuthority("ROLE_AGENT")));
        ToolActionRequest action = pendingRefundAction();
        when(actionRepository.findById(actionId)).thenReturn(Optional.of(action));

        assertThatThrownBy(() -> service.approve(actionId, "approval-004", null, agent))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Supervisor role is required");

        verify(auditEventService).recordRbacDenial(any(Ticket.class), org.mockito.ArgumentMatchers.eq(actionId),
                org.mockito.ArgumentMatchers.eq("agent@trustdesk.ai"),
                org.mockito.ArgumentMatchers.eq("AGENT"), any(JsonNode.class));
        verify(executor, never()).execute(any(ToolActionRequest.class), anyString());
    }

    @Test
    void rejectionPersistsReviewNoteAndAppendsAuditEvent() {
        ToolActionRequest action = pendingRefundAction();
        when(actionRepository.findByIdForUpdate(actionId)).thenReturn(Optional.of(action));

        service.reject(actionId, "Insufficient evidence.", supervisor);

        verify(action).reject(org.mockito.ArgumentMatchers.eq("supervisor@trustdesk.ai"),
                org.mockito.ArgumentMatchers.eq("Insufficient evidence."), any(OffsetDateTime.class));
        verify(auditEventService).record(any(Ticket.class), org.mockito.ArgumentMatchers.eq(actionId),
                org.mockito.ArgumentMatchers.eq("ACTION_REJECTED"),
                org.mockito.ArgumentMatchers.eq("supervisor@trustdesk.ai"),
                org.mockito.ArgumentMatchers.eq("SUPERVISOR"),
                org.mockito.ArgumentMatchers.eq("Insufficient evidence."), any(JsonNode.class));
    }

    @Test
    void agentCannotRejectPendingAction() {
        var agent = UsernamePasswordAuthenticationToken.authenticated("agent@trustdesk.ai", null,
                List.of(new SimpleGrantedAuthority("ROLE_AGENT")));
        ToolActionRequest action = pendingRefundAction();
        when(actionRepository.findById(actionId)).thenReturn(Optional.of(action));

        assertThatThrownBy(() -> service.reject(actionId, "No note", agent))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Supervisor role is required");

        verify(auditEventService).recordRbacDenial(any(Ticket.class), org.mockito.ArgumentMatchers.eq(actionId),
                org.mockito.ArgumentMatchers.eq("agent@trustdesk.ai"),
                org.mockito.ArgumentMatchers.eq("AGENT"), any(JsonNode.class));
    }

    private ToolActionRequest pendingRefundAction() {
        ToolActionRequest action = mock(ToolActionRequest.class);
        Ticket ticket = mock(Ticket.class);
        when(action.getId()).thenReturn(actionId);
        when(action.getStatus()).thenReturn("PENDING_APPROVAL");
        when(action.getTicket()).thenReturn(ticket);
        when(action.getTool()).thenReturn(tool());
        when(ticket.getTriageCategory()).thenReturn("billing");
        when(action.getPayload()).thenReturn(objectMapper.createObjectNode()
                .put("order_id", "ord_5001")
                .put("reason", "duplicate billing charge")
                .put("amount", 100)
                .put("idempotency_key", "ai:tkt_9008:start_refund_review"));
        return action;
    }

    private ToolCatalogEntry tool() {
        return new ToolCatalogEntry("start_refund_review", "Starts a refund review.", "medium", true,
                objectMapper.createArrayNode().add("billing").add("refund"),
                objectMapper.createArrayNode().add("order_id").add("reason").add("amount")
                        .add("idempotency_key"), null);
    }
}
