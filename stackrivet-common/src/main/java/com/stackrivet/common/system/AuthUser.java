package com.stackrivet.common.system;

public record AuthUser(
        String id,
        String username,
        String passwordHash,
        String status,
        boolean deleted
) {
}
