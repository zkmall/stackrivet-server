package com.stackrivet.importexport;

import java.util.List;

/**
 * Framework-neutral tabular payload for import/export: a header row plus data rows of
 * string cells. Business modules map their DTOs to/from this; {@link TabularExporter} /
 * {@link TabularImporter} handle the file format. Keeping cells as strings keeps the core free
 * of type-coercion policy — each module validates/parses its own columns.
 */
public record TabularData(List<String> headers, List<List<String>> rows) {

    public TabularData {
        if (headers == null || headers.isEmpty()) {
            throw new IllegalArgumentException("headers must be non-empty");
        }
        headers = List.copyOf(headers);
        rows = rows == null ? List.of() : rows.stream().map(List::copyOf).toList();
    }

    public int columnCount() {
        return headers.size();
    }

    public int rowCount() {
        return rows.size();
    }
}
