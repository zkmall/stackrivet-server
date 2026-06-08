package com.stackrivet.system.param.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ParamCreateRequest(
        @NotBlank @Size(max = 128) @Pattern(regexp = "^[A-Za-z0-9_.:-]+$",
                message = "key must match ^[A-Za-z0-9_.:-]+$") String key,
        @NotBlank @Size(max = 4096) String value,
        @Pattern(regexp = "string|number|boolean|json",
                message = "valueType must be string / number / boolean / json")
        String valueType,
        @Pattern(regexp = "system|tenant", message = "scope must be system or tenant")
        String scope,
        Boolean encrypted,
        @Size(max = 255) String remark
) {}
