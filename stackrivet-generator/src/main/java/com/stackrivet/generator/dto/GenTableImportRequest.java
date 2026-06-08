package com.stackrivet.generator.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Import a physical table into the generator. Optional overrides
 * derive sensible defaults from the table name when omitted.
 *
 * <p>The string fields flow into Java identifiers, on-disk directory names and
 * migration paths, so each is constrained to a safe allow-list (see {@link GenNamePatterns}).
 *
 * @param tableName   physical DB table to import (required)
 * @param stripPrefix optional table prefix to strip before class-name derivation (e.g. {@code biz_})
 * @param moduleName  optional target module name (default: derived)
 * @param packageName optional target Java package (default: derived)
 * @param author      optional author for generated file headers
 * @param overwrite   re-import an already-imported table, replacing its config
 */
public record GenTableImportRequest(
        @NotBlank @Size(max = 128)
        @Pattern(regexp = GenNamePatterns.SQL_IDENTIFIER, message = "tableName must be a SQL identifier (letters, digits, underscore)")
        String tableName,
        @Size(max = 32)
        @Pattern(regexp = GenNamePatterns.SQL_IDENTIFIER_OR_BLANK, message = "stripPrefix must be a SQL identifier prefix")
        String stripPrefix,
        @Size(max = 64)
        @Pattern(regexp = GenNamePatterns.MODULE_NAME, message = "moduleName must be a simple name (letters, digits, '-', '_')")
        String moduleName,
        @Size(max = 256)
        @Pattern(regexp = GenNamePatterns.JAVA_PACKAGE, message = "packageName must be a valid Java package")
        String packageName,
        @Size(max = 64) String author,
        Boolean overwrite
) {
    public boolean overwriteOrFalse() {
        return overwrite != null && overwrite;
    }
}
