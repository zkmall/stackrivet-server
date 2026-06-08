package com.stackrivet.security.auth.dto;

/**
 * Slim user descriptor returned alongside login + /me responses.
 * Sensitive fields (password_hash, etc.) never appear here.
 */
public record UserInfo(
        String id,
        String username,
        String nickname,
        String email,
        String avatarAssetId
) {}
