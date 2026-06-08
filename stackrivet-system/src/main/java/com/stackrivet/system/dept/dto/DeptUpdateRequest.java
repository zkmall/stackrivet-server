package com.stackrivet.system.dept.dto;

import com.stackrivet.common.status.ValidStatus;
import com.stackrivet.common.status.EntityStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update. Setting {@code parentId} re-parents this dept; setting it to
 * an explicit empty string is interpreted as "move to root" (parent_id = null).
 * Code can be edited to repair seed-data typos.
 */
public record DeptUpdateRequest(
        @Size(max = 32) String parentId,
        @Size(max = 128) String name,
        @Size(max = 64) @Pattern(regexp = "^[A-Za-z0-9_:.-]*$",
                message = "code may contain letters, digits, _ : . -") String code,
        @Min(0) Integer sortOrder,
        @ValidStatus(allowed = {EntityStatus.ACTIVE, EntityStatus.DISABLED})
        String status
) {}
