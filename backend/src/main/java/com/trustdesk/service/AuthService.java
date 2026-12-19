package com.trustdesk.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.LoginRequest;
import com.trustdesk.api.dto.LoginResponse;
import com.trustdesk.security.JwtService;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final Map<String, DemoAccount> DEMO_ACCOUNTS = Map.of(
            "agent@trustdesk.ai", new DemoAccount("agent123", "AGENT"),
            "supervisor@trustdesk.ai", new DemoAccount("admin123", "SUPERVISOR"));

    private final JwtService jwtService;

    public AuthService(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    public LoginResponse login(LoginRequest request) {
        DemoAccount account = DEMO_ACCOUNTS.get(request.email());
        byte[] providedPassword = request.password().getBytes(StandardCharsets.UTF_8);
        byte[] expectedPassword = (account == null ? "invalid-account" : account.password())
                .getBytes(StandardCharsets.UTF_8);
        boolean validPassword = MessageDigest.isEqual(providedPassword, expectedPassword);
        if (account == null || !validPassword) {
            throw ApiException.unauthorized("Invalid email or password.");
        }

        return new LoginResponse(jwtService.issueToken(request.email(), account.role()),
                "Bearer", request.email(), account.role());
    }

    private record DemoAccount(String password, String role) {
    }
}
