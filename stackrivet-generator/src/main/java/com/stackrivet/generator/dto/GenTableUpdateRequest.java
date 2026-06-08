package com.stackrivet.generator.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Update an imported table's generation config + its per-column config
 * Null table-level fields are left unchanged.
 *
 * <p>Name fields are allow-listed ({@link GenNamePatterns}) because they become
 * Java identifiers, directory names and migration paths downstream.
 */
public record GenTableUpdateRequest(
        @Size(max = 128)
        @Pattern(regexp = GenNamePatterns.CLASS_NAME, message = "className must be a Java class name (letters and digits)")
        String className,
        @Size(max = 64)
        @Pattern(regexp = GenNamePatterns.MODULE_NAME, message = "moduleName must be a simple name (letters, digits, '-', '_')")
        String moduleName,
        @Size(max = 64)
        @Pattern(regexp = GenNamePatterns.MODULE_NAME, message = "featureName must be a simple name (letters, digits, '-', '_')")
        String featureName,
        @Size(max = 256)
        @Pattern(regexp = GenNamePatterns.JAVA_PACKAGE, message = "packageName must be a valid Java package")
        String packageName,
        @Size(max = 64) String author,
        @Pattern(regexp = "draft|generated|disabled", message = "status must be draft/generated/disabled")
        String status,
        @Valid List<GenColumnConfigRequest> columns
) {}
