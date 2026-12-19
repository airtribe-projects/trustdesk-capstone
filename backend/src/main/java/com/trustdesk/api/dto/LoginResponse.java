package com.trustdesk.api.dto;

public record LoginResponse(String accessToken, String tokenType, String email, String role) {
}
