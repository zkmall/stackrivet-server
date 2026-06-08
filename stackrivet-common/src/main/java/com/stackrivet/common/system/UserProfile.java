package com.stackrivet.common.system;

public record UserProfile(
        String id,
        String username,
        String nickname,
        String email,
        String avatarAssetId
) {
}
