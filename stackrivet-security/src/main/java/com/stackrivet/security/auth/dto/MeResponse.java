package com.stackrivet.security.auth.dto;

import java.util.List;

/**
 * Response for {@code GET /api/v1/me}.
 * Identical shape to {@link LoginResponse} minus the token + ttl.
 */
public record MeResponse(
        UserInfo user,
        List<String> permissions,
        List<MenuNode> menus
) {}
