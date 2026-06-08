package com.stackrivet.system.dept.dto;

import com.stackrivet.common.status.ValidStatus;
import com.stackrivet.common.status.EntityStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DeptCreateRequest(
        @Size(max = 32) String parentId,
        @NotBlank @Size(max = 128) String name,
        @Size(max = 64) @Pattern(regexp = "^[A-Za-z0-9_:.-]*$",
                message = "code may contain letters, digits, _ : . -") String code,
        @Min(0) Integer sortOrder,
        @ValidStatus(allowed = {EntityStatus.ACTIVE, EntityStatus.DISABLED})
        String status
) {}
