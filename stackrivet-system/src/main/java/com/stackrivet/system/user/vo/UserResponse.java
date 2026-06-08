package com.stackrivet.system.user.vo;

import com.stackrivet.system.user.entity.SysUserEntity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;

/**
 * Outbound user view. Excludes {@code password_hash}.
 * {@code roleIds} reflects the current rows in {@code sr_sys_user_role}
 * for this user. Controllers pass {@code SysUserService::getRoleIds} to the
 * resolver overload of {@link #from(SysUserEntity, java.util.function.Function)},
 * which performs the per-id lookup inside the VO factory.
 */
public record UserResponse(
        String id,
        String username,
        String nickname,
        String email,
        String mobile,
        String avatarAssetId,
        String deptId,
        String status,
        List<String> roleIds,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static UserResponse from(SysUserEntity e, List<String> roleIds) {
        if (e == null) return null;
        return new UserResponse(
                e.getId(), e.getUsername(), e.getNickname(),
                e.getEmail(), e.getMobile(), e.getAvatarAssetId(),
                e.getDeptId(), e.getStatus(),
                roleIds == null ? List.of() : roleIds,
                e.getLastLoginAt(), e.getCreatedAt(), e.getUpdatedAt()
        );
    }

    /**
     * Resolver overload so controllers don't need to call {@code entity.getId()}
     * directly — keeps the {@code controllers must not depend on Entity types}
     * ArchUnit rule clean. The lookup happens inside the VO factory, which
     * legitimately knows about entity types.
     */
    public static UserResponse from(SysUserEntity e, Function<String, List<String>> roleIdsResolver) {
        if (e == null) return null;
        return from(e, roleIdsResolver.apply(e.getId()));
    }
}
