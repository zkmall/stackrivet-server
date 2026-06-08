package com.stackrivet.generator.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Per-column generation config update. Matched to an existing
 * {@code sr_gen_column} row by {@link #columnName()}.
 */
public record GenColumnConfigRequest(
        @NotBlank @Size(max = 128) String columnName,
        @Size(max = 128) String fieldLabel,
        Boolean listVisible,
        Boolean formVisible,
        Boolean queryEnabled,
        @Pattern(regexp = "eq|like|between|in", message = "queryType must be eq/like/between/in")
        String queryType,
        @Size(max = 32) String controlType,
        @Size(max = 64) String dictCode,
        @Size(max = 1024) String validationRules,
        Integer sortOrder
) {}
