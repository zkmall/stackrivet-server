package com.stackrivet.importexport;

import com.alibaba.excel.EasyExcel;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Serializes {@link TabularData} to CSV or XLSX bytes. Synchronous + in-memory; an
 * async wrapper that streams large exports to the Asset Service via the task module is a
 * separate concern (it composes this class, does not replace it).
 *
 * <p>CSV is RFC 4180 (pure JDK, no library); XLSX uses EasyExcel.
 */
public class TabularExporter {

    /**
     * Upper bound on rows materialised into a single in-memory export buffer; beyond this the
     * caller must page or stream via an async task (see class Javadoc). Guards an unbounded
     * query from feeding an OutOfMemoryError.
     */
    public static final int MAX_OUTPUT_ROWS = 100_000;

    /** Max columns in a single export — rows × columns is the real memory driver, not rows alone. */
    public static final int MAX_OUTPUT_COLUMNS = 1_024;

    /** Max characters in a single cell, so one giant value cannot blow up the buffer on its own. */
    public static final int MAX_CELL_CHARS = 32_768;

    public byte[] export(TabularData data, ImportExportFormat format) {
        if (data.rowCount() > MAX_OUTPUT_ROWS) {
            throw new IllegalArgumentException(
                    "export of " + data.rowCount() + " rows exceeds the synchronous limit of "
                            + MAX_OUTPUT_ROWS + " rows; use a paged or async export");
        }
        if (data.columnCount() > MAX_OUTPUT_COLUMNS) {
            throw new IllegalArgumentException(
                    "export of " + data.columnCount() + " columns exceeds the limit of " + MAX_OUTPUT_COLUMNS);
        }
        // The header row is serialized by the same writers as the data, so an over-long header
        // cell must be rejected too — the data-row guard below never sees the header.
        for (String header : data.headers()) {
            if (header != null && header.length() > MAX_CELL_CHARS) {
                throw new IllegalArgumentException(
                        "export header cell of " + header.length() + " chars exceeds the limit of " + MAX_CELL_CHARS);
            }
        }
        // rows × columns bounds the cell count; a too-wide cell is rejected so the total
        // serialized size stays proportional to a sane row/column budget (zip-bomb / fat-cell guard).
        // The header width is not the whole story — the writers iterate each row's own width, so a
        // row wider than the header would otherwise slip past the column ceiling above.
        for (List<String> row : data.rows()) {
            if (row.size() > MAX_OUTPUT_COLUMNS) {
                throw new IllegalArgumentException(
                        "export row of " + row.size() + " columns exceeds the limit of " + MAX_OUTPUT_COLUMNS);
            }
            for (String cell : row) {
                if (cell != null && cell.length() > MAX_CELL_CHARS) {
                    throw new IllegalArgumentException(
                            "export cell of " + cell.length() + " chars exceeds the limit of " + MAX_CELL_CHARS);
                }
            }
        }
        return switch (format) {
            case CSV -> toCsv(data);
            case XLSX -> toXlsx(data);
        };
    }

    private byte[] toXlsx(TabularData data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<List<String>> heads = data.headers().stream().map(List::of).toList();
        List<List<Object>> rows = data.rows().stream()
                .map(r -> r.stream().map(c -> (Object) c).toList())
                .toList();
        EasyExcel.write(out).head(heads).sheet("Sheet1").doWrite(rows);
        return out.toByteArray();
    }

    private byte[] toCsv(TabularData data) {
        StringBuilder sb = new StringBuilder();
        writeCsvRow(sb, data.headers());
        for (List<String> row : data.rows()) {
            writeCsvRow(sb, row);
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void writeCsvRow(StringBuilder sb, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(csvEscape(cells.get(i)));
        }
        sb.append("\r\n"); // RFC 4180 line terminator
    }

    private static String csvEscape(String v) {
        if (v == null) {
            return "";
        }
        // OWASP CSV-injection (formula injection): a cell starting with a formula
        // trigger (= + - @ and the tab/CR control chars) is prefixed with a single
        // quote so spreadsheet apps render it as text instead of executing a formula.
        String value = v;
        if (!value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0) {
            value = "'" + value;
        }
        boolean needsQuote = value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
        return needsQuote ? '"' + value.replace("\"", "\"\"") + '"' : value;
    }
}
