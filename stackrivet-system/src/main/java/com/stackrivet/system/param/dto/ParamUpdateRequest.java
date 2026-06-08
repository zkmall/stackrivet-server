package com.stackrivet.system.param.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update. {@code key} is immutable and omitted intentionally — once a
 * parameter is published, downstream consumers may already be wired to its
 * key, so renaming it must go through delete + create.
 */
public record ParamUpdateRequest(
        @Size(max = 4096) String value,
        @Pattern(regexp = "string|number|boolean|json",
                message = "valueType must be string / number / boolean / json")
        String valueType,
        @Pattern(regexp = "system|tenant", message = "scope must be system or tenant")
        String scope,
        Boolean encrypted,
        @Size(max = 255) String remark
) {}
