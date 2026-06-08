package com.stackrivet.system.dict.dto;

import com.stackrivet.common.status.ValidStatus;
import com.stackrivet.common.status.EntityStatus;
import jakarta.validation.constraints.Size;

/**
 * Partial update. {@code code} is immutable (omitted intentionally). Any
 * non-null field is persisted; null fields are left untouched.
 */
public record DictTypeUpdateRequest(
        @Size(max = 128) String name,
        @ValidStatus(allowed = {EntityStatus.ACTIVE, EntityStatus.DISABLED})
        String status,
        @Size(max = 255) String remark
) {}
