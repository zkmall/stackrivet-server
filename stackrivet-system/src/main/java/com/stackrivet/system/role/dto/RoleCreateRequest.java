package com.stackrivet.system.role.dto;

import com.stackrivet.common.status.ValidStatus;
import com.stackrivet.common.status.EntityStatus;
import com.stackrivet.common.datascope.ValidDataScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record RoleCreateRequest(
        @NotBlank @Size(max = 64) @Pattern(regexp = "^[A-Za-z0-9_:.-]+$",
                message = "code may contain letters, digits, _ : . -") String code,
        @NotBlank @Size(max = 128) String name,
        @ValidDataScope String dataScope,
        @ValidStatus(allowed = {EntityStatus.ACTIVE, EntityStatus.DISABLED})
        String status,
        // Bounds the IN-lookup + per-row insert of menu grants; 2000 leaves headroom for a
        // grant-all super-admin role on a large generated menu tree while capping amplification.
        @Size(max = 2000) List<String> menuIds
) {}
