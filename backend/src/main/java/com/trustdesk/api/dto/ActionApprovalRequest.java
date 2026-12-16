package com.trustdesk.api.dto;

import jakarta.validation.constraints.Size;

public record ActionApprovalRequest(
        @Size(max = 1000) String reviewNote) {
}
