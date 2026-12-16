package com.trustdesk.security;

import com.trustdesk.api.dto.KbSearchResult;

public record SanitizedKbDocument(KbSearchResult document, String xml, boolean quarantined) {
}
