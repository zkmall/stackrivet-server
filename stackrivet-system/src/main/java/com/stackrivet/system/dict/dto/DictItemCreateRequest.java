package com.stackrivet.system.dict.dto;

import com.stackrivet.common.status.ValidStatus;
import com.stackrivet.common.status.EntityStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DictItemCreateRequest(
        @NotBlank @Size(max = 128) String label,
        @NotBlank @Size(max = 128) String value,
        @Size(max = 32) @Pattern(
                regexp = "^(#[0-9A-Fa-f]{3,8}|primary|success|warning|danger|info)?$",
                message = "color must be a hex literal or a semantic token name"
        ) String color,
        @Min(0) Integer sortOrder,
        @ValidStatus(allowed = {EntityStatus.ACTIVE, EntityStatus.DISABLED})
        String status
) {}
