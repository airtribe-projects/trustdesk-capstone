package com.trustdesk.api.dto;

public record KbSearchResult(String docId, String title, String content, double score) {
}
