package com.stackrivet.system.dict.dto;

import com.stackrivet.common.status.ValidStatus;
import com.stackrivet.common.status.EntityStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DictTypeCreateRequest(
        @NotBlank @Size(max = 64) @Pattern(regexp = "^[A-Za-z0-9_:-]+$",
                message = "code must match ^[A-Za-z0-9_:-]+$") String code,
        @NotBlank @Size(max = 128) String name,
        @ValidStatus(allowed = {EntityStatus.ACTIVE, EntityStatus.DISABLED})
        String status,
        @Size(max = 255) String remark
) {}
