package com.stackrivet.system.role.dto;

import com.stackrivet.common.status.ValidStatus;
import com.stackrivet.common.status.EntityStatus;
import com.stackrivet.common.datascope.ValidDataScope;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Code is intentionally immutable post-create (not part of the update payload).
 * <p>{@code menuIds == null} ⇒ leave grants untouched.<br>
 * {@code menuIds.isEmpty()} ⇒ clear all grants for this role.<br>
 * Otherwise replace grants atomically inside the service transaction.
 */
public record RoleUpdateRequest(
        @Size(max = 128) String name,
        @ValidDataScope String dataScope,
        @ValidStatus(allowed = {EntityStatus.ACTIVE, EntityStatus.DISABLED})
        String status,
        // Bounds the IN-lookup + per-row replace of menu grants; 2000 leaves headroom for a
        // grant-all super-admin role on a large generated menu tree while capping amplification.
        @Size(max = 2000) List<String> menuIds
) {}
