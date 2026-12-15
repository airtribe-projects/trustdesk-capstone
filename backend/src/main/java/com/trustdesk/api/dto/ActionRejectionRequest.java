package com.trustdesk.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ActionRejectionRequest(
        @NotBlank @Size(max = 1000) String reason) {
}
