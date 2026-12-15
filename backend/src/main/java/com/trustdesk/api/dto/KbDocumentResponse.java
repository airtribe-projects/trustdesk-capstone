package com.trustdesk.api.dto;

import java.time.OffsetDateTime;

import com.fasterxml.jackson.databind.JsonNode;

public record KbDocumentResponse(
        String docId,
        String title,
        String content,
        String sourcePath,
        JsonNode metadata,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
