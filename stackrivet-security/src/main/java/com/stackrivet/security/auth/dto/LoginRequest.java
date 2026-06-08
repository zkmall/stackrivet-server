package com.stackrivet.security.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Login request body for {@code POST /api/v1/auth/login}.
 * Captcha fields are optional in M1 (captcha is P1, deferred).
 * <p>
 * {@code tenant} is optional: when absent/blank the user is resolved in the
 * {@code default} tenant (single-tenant behavior). When present it scopes the
 * user lookup to that tenant (multitenant login). Constrained to the
 * {@code tenant_id varchar(32)} shape.
 */
public record LoginRequest(
        @NotBlank @Size(min = 3, max = 64)  String username,
        @NotBlank @Size(min = 6, max = 128) String password,
        String captchaId,
        String captchaCode,
        @Size(max = 32) String tenant
) {}
