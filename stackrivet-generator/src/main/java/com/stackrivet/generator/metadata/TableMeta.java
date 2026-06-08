package com.stackrivet.generator.metadata;

import java.util.List;

/**
 * Physical table metadata read from {@code DatabaseMetaData}.
 *
 * @param name    physical table name
 * @param comment table comment when the vendor exposes one, else null
 * @param columns columns in driver order (empty for the list view, populated by {@code readTable})
 */
public record TableMeta(
        String name,
        String comment,
        List<ColumnMeta> columns) {
}
