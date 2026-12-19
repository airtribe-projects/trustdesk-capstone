package com.trustdesk.service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.ActionApprovalResponse;
import com.trustdesk.api.dto.ActionRejectionResponse;
import com.trustdesk.domain.AiTrace;
import com.trustdesk.domain.ToolActionRequest;
import com.trustdesk.repository.ToolActionRequestRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ToolActionService {

    private final ToolActionRequestRepository actionRepository;
    private final Map<String, SupportToolExecutor> executorByName;
    private final TraceRecorder traceRecorder;
    private final ObjectMapper objectMapper;
    private final AuditEventService auditEventService;

    public ToolActionService(ToolActionRequestRepository actionRepository,
                             List<SupportToolExecutor> executors,
                             TraceRecorder traceRecorder,
                             ObjectMapper objectMapper,
                             AuditEventService auditEventService) {
        this.actionRepository = actionRepository;
        this.executorByName = executors.stream().collect(Collectors.toUnmodifiableMap(
                SupportToolExecutor::toolName, Function.identity()));
        this.traceRecorder = traceRecorder;
        this.objectMapper = objectMapper;
        this.auditEventService = auditEventService;
    }

    @Transactional
    public ActionApprovalResponse approve(UUID actionId, String idempotencyKey, String reviewNote,
                                          Authentication authentication) {
        String actor = requireSupervisor(authentication, actionId);
        String key = validateIdempotencyKey(idempotencyKey);
        var existingKey = actionRepository.findByExecutionIdempotencyKey(key);
        if (existingKey.isPresent()) {
            if (!existingKey.get().getId().equals(actionId)) {
                throw ApiException.conflict("Idempotency-Key has already been used for another action.");
            }
            return approvalResponse(existingKey.get(), true);
        }

        ToolActionRequest action = actionRepository.findByIdForUpdate(actionId)
                .orElseThrow(() -> ApiException.notFound("Tool action", actionId.toString()));
        existingKey = actionRepository.findByExecutionIdempotencyKey(key);
        if (existingKey.isPresent()) {
            if (!existingKey.get().getId().equals(actionId)) {
                throw ApiException.conflict("Idempotency-Key has already been used for another action.");
            }
            return approvalResponse(existingKey.get(), true);
        }
        if ("EXECUTED".equals(action.getStatus())) {
            throw ApiException.conflict("This action has already been executed with a different Idempotency-Key.");
        }
        if ("BLOCKED".equals(action.getStatus())) {
            recordTrace(action, "TOOL_APPROVAL", "BLOCKED", actor, key,
                    "Approval denied because guardrails blocked this action.");
            throw ApiException.badRequest("A guardrail-blocked action cannot be approved.");
        }
        if (!"PENDING_APPROVAL".equals(action.getStatus())) {
            throw ApiException.conflict("Only actions pending human approval can be approved.");
        }
        validateAction(action);

        action.approve(actor, key, normalizeNote(reviewNote), OffsetDateTime.now());
        actionRepository.flush();
        auditEventService.record(action.getTicket(), action.getId(), "ACTION_APPROVED", actor,
                roleOf(authentication), normalizeNote(reviewNote), auditMetadata(action, key));
        AiTrace approvalTrace = recordTrace(action, "TOOL_APPROVAL", "APPROVED", actor, key,
                "Human approval recorded.");

        SupportToolExecutor executor = executorByName.get(action.getTool().getToolName());
        if (executor == null) {
            throw ApiException.badRequest("No executor is registered for this tool.");
        }
        JsonNode execution;
        try {
            execution = executor.execute(action, key);
        } catch (RuntimeException exception) {
            recordTrace(action, "TOOL_EXECUTION", "FAILED", actor, key,
                    "Approved support tool execution failed: " + exception.getClass().getSimpleName(), null);
            throw exception;
        }
        AiTrace executionTrace = recordTrace(action, "TOOL_EXECUTION", "EXECUTED", actor, key,
                "Approved support tool execution completed.", execution);

        ObjectNode result = execution.deepCopy();
        result.put("approvalTraceId", approvalTrace.getId().toString());
        result.put("executionTraceId", executionTrace.getId().toString());
        action.execute(result, OffsetDateTime.now());
        actionRepository.flush();
        auditEventService.record(action.getTicket(), action.getId(), "ACTION_EXECUTED", actor,
                roleOf(authentication), normalizeNote(reviewNote), auditMetadata(action, key));
        return approvalResponse(action, false);
    }

    @Transactional
    public ActionRejectionResponse reject(UUID actionId, String reason, Authentication authentication) {
        String actor = requireSupervisor(authentication, actionId);
        if (reason == null || reason.isBlank() || reason.length() > 1000) {
            throw ApiException.badRequest("A rejection reason between 1 and 1000 characters is required.");
        }
        ToolActionRequest action = actionRepository.findByIdForUpdate(actionId)
                .orElseThrow(() -> ApiException.notFound("Tool action", actionId.toString()));
        if ("REJECTED".equals(action.getStatus())) {
            return rejectionResponse(action, null);
        }
        if (!"PENDING_APPROVAL".equals(action.getStatus()) && !"BLOCKED".equals(action.getStatus())) {
            throw ApiException.conflict("Only pending or blocked actions can be rejected.");
        }

        action.reject(actor, reason.trim(), OffsetDateTime.now());
        actionRepository.flush();
        auditEventService.record(action.getTicket(), action.getId(), "ACTION_REJECTED", actor,
                roleOf(authentication), reason.trim(), auditMetadata(action, null));
        AiTrace trace = recordTrace(action, "TOOL_APPROVAL", "REJECTED", actor, null,
                reason.trim());
        return rejectionResponse(action, trace.getId().toString());
    }

    private void validateAction(ToolActionRequest action) {
        if (!action.getTool().isRequiresHumanApproval()) {
            throw ApiException.badRequest("This endpoint only executes human-approval-gated tools.");
        }
        if (!List.of("start_refund_review", "create_replacement_order")
                .contains(action.getTool().getToolName())) {
            throw ApiException.badRequest("This tool is not permitted for AI-recommended execution.");
        }
        SupportToolExecutor executor = executorByName.get(action.getTool().getToolName());
        if (executor == null) {
            throw ApiException.badRequest("No executor is registered for this tool.");
        }
        JsonNode allowedCategories = action.getTool().getAllowedCategories();
        String category = action.getTicket().getTriageCategory();
        if (category == null || !contains(allowedCategories, category)) {
            throw ApiException.badRequest("Ticket triage category does not permit this tool action.");
        }
        JsonNode requiredFields = action.getTool().getRequiredFields();
        for (JsonNode requiredField : requiredFields) {
            if (action.getPayload().path(requiredField.asText()).isMissingNode()
                    || action.getPayload().path(requiredField.asText()).isNull()
                    || action.getPayload().path(requiredField.asText()).asText().isBlank()) {
                throw ApiException.badRequest("Tool action is missing required field: " + requiredField.asText());
            }
        }
    }

    private boolean contains(JsonNode values, String expected) {
        if (values == null || !values.isArray()) {
            return false;
        }
        for (JsonNode value : values) {
            if (expected.equals(value.asText())) {
                return true;
            }
        }
        return false;
    }

    private AiTrace recordTrace(ToolActionRequest action, String runType, String status,
                                String actor, String idempotencyKey, String note) {
        return recordTrace(action, runType, status, actor, idempotencyKey, note, null);
    }

    private AiTrace recordTrace(ToolActionRequest action, String runType, String status,
                                String actor, String idempotencyKey, String note, JsonNode executionResult) {
        ArrayNode actions = objectMapper.createArrayNode();
        ObjectNode actionEvent = actions.addObject();
        actionEvent.put("actionId", action.getId().toString());
        actionEvent.put("toolName", action.getTool().getToolName());
        actionEvent.put("status", status);
        if (executionResult != null) {
            actionEvent.set("executionResult", executionResult.deepCopy());
        }
        ObjectNode guardrail = action.getTraceGuardrailResult() != null
                && action.getTraceGuardrailResult().isObject()
                ? ((ObjectNode) action.getTraceGuardrailResult()).deepCopy()
                : objectMapper.createObjectNode();
        guardrail.put("actor", actor);
        guardrail.put("guardrailStatus", status);
        if (idempotencyKey != null) {
            guardrail.put("idempotencyKey", idempotencyKey);
        }
        guardrail.put("note", note);
        List<String> retrievedDocIds = new java.util.ArrayList<>();
        JsonNode sourceDocumentIds = action.getTraceRetrievedDocIds();
        if (sourceDocumentIds != null && sourceDocumentIds.isArray()) {
            sourceDocumentIds.forEach(documentId -> retrievedDocIds.add(documentId.asText()));
        }
        return traceRecorder.record(action.getTicket(), runType, retrievedDocIds, actions,
                guardrail, status, null, 0);
    }

    private ActionApprovalResponse approvalResponse(ToolActionRequest action, boolean replayed) {
        JsonNode result = action.getExecutionResult();
        return new ActionApprovalResponse(action.getId(), action.getStatus(), result,
                action.getExecutionIdempotencyKey(), action.getReviewedBy(), replayed,
                result == null ? null : result.path("approvalTraceId").asText(null),
                result == null ? null : result.path("executionTraceId").asText(null));
    }

    private ActionRejectionResponse rejectionResponse(ToolActionRequest action, String traceId) {
        return new ActionRejectionResponse(action.getId(), action.getStatus(),
                action.getRejectionReason(), action.getReviewedBy(), traceId);
    }

    private String requireSupervisor(Authentication authentication, UUID actionId) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw ApiException.unauthorized("Human authentication is required.");
        }
        boolean supervisor = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_SUPERVISOR"::equals);
        if (!supervisor) {
            actionRepository.findById(actionId).ifPresent(action -> auditEventService.recordRbacDenial(
                    action.getTicket(), action.getId(), authentication.getName(), roleOf(authentication),
                    auditMetadata(action, null)));
            throw ApiException.forbidden("Supervisor role is required to approve or reject sensitive actions.");
        }
        return authentication.getName();
    }

    private String roleOf(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .findFirst()
                .orElse("UNKNOWN");
    }

    private ObjectNode auditMetadata(ToolActionRequest action, String idempotencyKey) {
        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("toolName", action.getTool().getToolName());
        if (idempotencyKey != null) {
            metadata.put("idempotencyKey", idempotencyKey);
        }
        return metadata;
    }

    private String normalizeNote(String note) {
        return note == null || note.isBlank() ? null : note.trim();
    }

    private String validateIdempotencyKey(String key) {
        if (key == null || key.isBlank() || key.length() > 200) {
            throw ApiException.badRequest("Idempotency-Key is required and must be at most 200 characters.");
        }
        return key.trim();
    }
}
