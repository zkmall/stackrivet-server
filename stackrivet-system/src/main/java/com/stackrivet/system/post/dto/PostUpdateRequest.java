package com.stackrivet.system.post.dto;

import com.stackrivet.common.status.ValidStatus;
import com.stackrivet.common.status.EntityStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** Partial update. {@code code} is immutable. */
public record PostUpdateRequest(
        @Size(max = 128) String name,
        @Min(0) Integer sortOrder,
        @ValidStatus(allowed = {EntityStatus.ACTIVE, EntityStatus.DISABLED})
        String status
) {}
