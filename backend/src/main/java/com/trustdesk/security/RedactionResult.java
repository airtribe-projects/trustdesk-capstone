package com.trustdesk.security;

import java.util.List;
import java.util.Map;

public record RedactionResult(
        String redactedText,
        Map<String, String> placeholderMap,
        List<String> redactedTypes) {
}
