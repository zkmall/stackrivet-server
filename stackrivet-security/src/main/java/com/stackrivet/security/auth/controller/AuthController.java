package com.stackrivet.security.auth.controller;

import com.stackrivet.common.web.R;
import com.stackrivet.security.auth.AuthService;
import com.stackrivet.security.auth.dto.LoginRequest;
import com.stackrivet.security.auth.dto.LoginResponse;
import com.stackrivet.security.auth.dto.MeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authentication endpoints.
 * Public allowlist for /auth/login + /auth/logout; current-user /me sits behind default-deny.
 */
@Tag(name = "Auth")
@RestController
@RequestMapping("/api/v1")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Username/password login")
    @PostMapping("/auth/login")
    public R<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return R.ok(authService.login(request));
    }

    @Operation(summary = "Logout: revoke the current access token (jti added to the revocation list)")
    @PostMapping("/auth/logout")
    public R<Void> logout(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            authService.logout(header.substring("Bearer ".length()).trim());
        }
        return R.ok();
    }

    @Operation(summary = "Current authenticated user + permissions + menu tree")
    @GetMapping("/me")
    public R<MeResponse> me() {
        return R.ok(authService.me());
    }
}
