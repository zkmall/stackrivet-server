package com.stackrivet.system.dict.dto;

import com.stackrivet.common.status.ValidStatus;
import com.stackrivet.common.status.EntityStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update. {@code dictTypeId} is immutable and not part of the body
 * (the parent type is encoded in the URL when creating items, and is not
 * relocatable at update time). {@code value} is immutable as well — moving
 * a value would break any downstream business reference; create a new item
 * and delete the old one instead.
 */
public record DictItemUpdateRequest(
        @Size(max = 128) String label,
        @Size(max = 32) @Pattern(
                regexp = "^(#[0-9A-Fa-f]{3,8}|primary|success|warning|danger|info)?$",
                message = "color must be a hex literal or a semantic token name"
        ) String color,
        @Min(0) Integer sortOrder,
        @ValidStatus(allowed = {EntityStatus.ACTIVE, EntityStatus.DISABLED})
        String status
) {}
