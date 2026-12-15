package com.trustdesk.api.dto;

import java.util.UUID;

public record ActionRejectionResponse(
        UUID actionId,
        String status,
        String rejectionReason,
        String reviewedBy,
        String traceId) {
}
