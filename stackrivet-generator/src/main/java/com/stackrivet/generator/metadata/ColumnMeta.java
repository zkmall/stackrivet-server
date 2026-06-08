package com.stackrivet.generator.metadata;

/**
 * Physical column metadata read from {@code DatabaseMetaData}.
 *
 * @param name       physical column name (snake_case)
 * @param dbType     vendor type token, with the {@code tinyint(1)} boolean idiom preserved
 * @param size       column size / precision as reported by the driver
 * @param nullable   whether the column accepts NULL
 * @param primaryKey whether the column participates in the primary key
 * @param comment    column comment when the vendor exposes one, else null
 */
public record ColumnMeta(
        String name,
        String dbType,
        int size,
        boolean nullable,
        boolean primaryKey,
        String comment) {
}
