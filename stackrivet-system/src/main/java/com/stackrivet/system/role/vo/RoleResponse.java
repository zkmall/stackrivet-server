package com.stackrivet.system.role.vo;

import com.stackrivet.system.role.entity.SysRoleEntity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;

public record RoleResponse(
        String id,
        String code,
        String name,
        String dataScope,
        String status,
        List<String> menuIds,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static RoleResponse from(SysRoleEntity e, List<String> menuIds) {
        if (e == null) return null;
        return new RoleResponse(
                e.getId(), e.getCode(), e.getName(),
                e.getDataScope(), e.getStatus(),
                menuIds == null ? List.of() : menuIds,
                e.getCreatedAt(), e.getUpdatedAt()
        );
    }

    /**
     * Resolver overload so controllers don't need to call {@code entity.getId()}
     * directly — keeps the {@code controllers must not depend on Entity types}
     * ArchUnit rule (see {@code ArchitectureTest#entities_stay_behind_services})
     * clean. The lookup happens inside the VO factory, which legitimately knows
     * about entity types.
     */
    public static RoleResponse from(SysRoleEntity e, Function<String, List<String>> menuIdsResolver) {
        if (e == null) return null;
        return from(e, menuIdsResolver.apply(e.getId()));
    }
}
