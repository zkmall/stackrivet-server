package com.stackrivet.system.menu.dto;

import com.stackrivet.common.status.ValidStatus;
import com.stackrivet.common.status.EntityStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MenuCreateRequest(
        @Size(max = 32) String parentId,
        @NotBlank @Pattern(regexp = "dir|menu|button|api",
                message = "type must be dir / menu / button / api") String type,
        @NotBlank @Size(max = 128) String title,
        @Size(max = 255) String path,
        @Size(max = 255) String component,
        @Size(max = 128) @Pattern(regexp = "^[A-Za-z0-9_:.-]*$",
                message = "permission may contain letters, digits, _ : . -") String permission,
        @Size(max = 64) String icon,
        @Min(0) Integer sortOrder,
        Boolean visible,
        @ValidStatus(allowed = {EntityStatus.ACTIVE, EntityStatus.DISABLED}) String status
) {}
