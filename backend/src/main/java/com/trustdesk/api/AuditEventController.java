package com.trustdesk.api;

import java.util.List;

import com.trustdesk.api.dto.AuditEventResponse;
import com.trustdesk.service.AuditEventService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tickets/{ticketId}/audit-events")
public class AuditEventController {

    private final AuditEventService auditEventService;

    public AuditEventController(AuditEventService auditEventService) {
        this.auditEventService = auditEventService;
    }

    @GetMapping
    public List<AuditEventResponse> list(@PathVariable String ticketId) {
        return auditEventService.list(ticketId);
    }
}
