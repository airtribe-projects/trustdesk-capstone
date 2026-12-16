package com.trustdesk.api.dto;

import jakarta.validation.constraints.Size;

public record EvalRunRequest(
        @Size(max = 100) String runLabel) {
}
