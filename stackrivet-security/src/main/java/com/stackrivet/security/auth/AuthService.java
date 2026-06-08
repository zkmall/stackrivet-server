package com.stackrivet.security.auth;

import com.stackrivet.security.auth.dto.LoginRequest;
import com.stackrivet.security.auth.dto.LoginResponse;
import com.stackrivet.security.auth.dto.MeResponse;

/**
 * Authentication facade exposing login, me, and logout. Logout revokes the
 * supplied access token via the configured {@code RevokedTokenStore}.
 */
public interface AuthService {

    /**
     * Authenticate username + password and issue an access token.
     *
     * @throws org.springframework.security.authentication.BadCredentialsException on bad creds
     * @throws org.springframework.security.authentication.DisabledException        on disabled/locked user
     */
    LoginResponse login(LoginRequest request);

    /**
     * Snapshot of the currently authenticated user.
     * Caller must already be authenticated (Spring Security enforces).
     */
    MeResponse me();

    /**
     * Revoke the supplied access token so subsequent requests bearing it fail.
     * Idempotent — silently ignores malformed / already-expired tokens.
     */
    void logout(String accessToken);
}
