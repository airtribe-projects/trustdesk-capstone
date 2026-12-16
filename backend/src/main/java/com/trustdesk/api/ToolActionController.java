package com.trustdesk.api;

import java.util.UUID;

import com.trustdesk.api.dto.ActionApprovalResponse;
import com.trustdesk.api.dto.ActionApprovalRequest;
import com.trustdesk.api.dto.ActionRejectionRequest;
import com.trustdesk.api.dto.ActionRejectionResponse;
import com.trustdesk.service.ToolActionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/actions")
public class ToolActionController {

    private final ToolActionService toolActionService;

    public ToolActionController(ToolActionService toolActionService) {
        this.toolActionService = toolActionService;
    }

    @PostMapping("/{actionId}/approve")
    public ResponseEntity<ActionApprovalResponse> approve(
            @PathVariable UUID actionId,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody(required = false) ActionApprovalRequest request,
            Authentication authentication) {
        String reviewNote = request == null ? null : request.reviewNote();
        return ResponseEntity.ok(toolActionService.approve(actionId, idempotencyKey, reviewNote, authentication));
    }

    @PostMapping("/{actionId}/reject")
    public ActionRejectionResponse reject(@PathVariable UUID actionId,
                                          @Valid @RequestBody ActionRejectionRequest request,
                                          Authentication authentication) {
        return toolActionService.reject(actionId, request.reason(), authentication);
    }
}
