package com.stackrivet.importexport;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.read.listener.ReadListener;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Parses CSV or XLSX bytes into {@link TabularData}. The first row is treated as the
 * header; data rows are normalised to the header width (short rows padded, long rows truncated)
 * so downstream column access is index-safe.
 *
 * <p>CSV parsing is a self-contained RFC 4180 reader (quoted fields, escaped quotes, embedded
 * commas/newlines) — pure JDK, no library. XLSX uses EasyExcel.
 */
public class TabularImporter {

    /**
     * Hard ceiling on the uploaded byte size, enforced by {@link BoundedInputStream} before the
     * stream is buffered, so neither the CSV ({@code readAllBytes}) nor the XLSX
     * ({@code EasyExcel.doReadSync}) path can be driven into an OutOfMemoryError by a hostile or
     * oversized upload. 20 MiB covers a few hundred thousand tabular rows; promote to a
     * {@code @ConfigurationProperties} if a deployment needs to tune it.
     */
    public static final long MAX_INPUT_BYTES = 20L * 1024 * 1024;

    public TabularData read(InputStream in, ImportExportFormat format) throws IOException {
        InputStream bounded = new BoundedInputStream(in, MAX_INPUT_BYTES);
        return switch (format) {
            case CSV -> fromCsv(bounded);
            case XLSX -> fromXlsx(bounded);
        };
    }

    /**
     * Fails fast once more than {@code limit} bytes have been read, capping memory for every
     * downstream consumer (readAllBytes / EasyExcel) regardless of format.
     */
    private static final class BoundedInputStream extends java.io.FilterInputStream {
        private final long limit;
        private long count;

        BoundedInputStream(InputStream in, long limit) {
            super(in);
            this.limit = limit;
        }

        private void tally(int n) {
            if (n > 0) {
                count += n;
                if (count > limit) {
                    throw new IllegalArgumentException(
                            "import exceeds the maximum allowed size of " + limit + " bytes");
                }
            }
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            tally(b == -1 ? 0 : 1);
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            tally(n);
            return n;
        }
    }

    /** Max rows (incl. header) and columns materialised from one upload. The input-byte cap does
     *  not bound the DEcompressed size of an XLSX (a small zip can expand to millions of cells), so
     *  these row/column ceilings are enforced row-by-row and abort the read before it materialises. */
    public static final int MAX_IMPORT_ROWS = 200_000;
    public static final int MAX_IMPORT_COLUMNS = 1_024;

    private TabularData fromXlsx(InputStream in) {
        // Stream row-by-row through a listener that aborts past the row/column ceiling, instead of
        // doReadSync() which materialises the whole (possibly zip-bomb-expanded) sheet up front.
        BoundedRowCollector collector = new BoundedRowCollector();
        // headRowNumber(0) → every row (incl. the header) comes back as data so we control the split.
        EasyExcel.read(in, collector).headRowNumber(0).sheet().doRead();
        List<Map<Integer, String>> raw = collector.rows;
        if (raw.isEmpty()) {
            throw new IllegalArgumentException("XLSX has no rows");
        }
        List<String> headers = toOrderedRow(raw.get(0));
        List<List<String>> rows = new ArrayList<>(Math.max(0, raw.size() - 1));
        for (int i = 1; i < raw.size(); i++) {
            rows.add(normalize(toOrderedRow(raw.get(i)), headers.size()));
        }
        return new TabularData(headers, rows);
    }

    /** Collects XLSX rows while enforcing the row/column ceilings, aborting the read when exceeded. */
    private static final class BoundedRowCollector implements ReadListener<Map<Integer, String>> {
        private final List<Map<Integer, String>> rows = new ArrayList<>();

        @Override
        public void invoke(Map<Integer, String> row, AnalysisContext context) {
            // EasyExcel only puts POPULATED cells in the map, so row.size() under-counts a
            // sparse row. toOrderedRow() materialises up to the max column INDEX, so the
            // ceiling must be checked against that index — a single cell at column 1_000_000
            // would otherwise pass row.size()==1 and then expand into a million-element list.
            int widthByIndex = row.keySet().stream().mapToInt(Integer::intValue).max().orElse(-1) + 1;
            if (widthByIndex > MAX_IMPORT_COLUMNS) {
                throw new IllegalArgumentException(
                        "XLSX row spans " + widthByIndex + " columns, exceeding the limit of " + MAX_IMPORT_COLUMNS);
            }
            rows.add(row);
            if (rows.size() > MAX_IMPORT_ROWS) {
                throw new IllegalArgumentException(
                        "XLSX exceeds the maximum of " + MAX_IMPORT_ROWS + " rows");
            }
        }

        @Override
        public void doAfterAllAnalysed(AnalysisContext context) {
            // nothing — rows are consumed by the caller after doRead() returns
        }
    }

    private TabularData fromCsv(InputStream in) throws IOException {
        String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        List<List<String>> all = parseCsv(text);
        if (all.isEmpty()) {
            throw new IllegalArgumentException("CSV has no rows");
        }
        List<String> headers = all.get(0);
        List<List<String>> data = new ArrayList<>(all.size() - 1);
        for (int i = 1; i < all.size(); i++) {
            data.add(normalize(all.get(i), headers.size()));
        }
        return new TabularData(headers, data);
    }

    private static List<String> toOrderedRow(Map<Integer, String> cellMap) {
        int max = cellMap.keySet().stream().mapToInt(Integer::intValue).max().orElse(-1);
        List<String> row = new ArrayList<>(max + 1);
        for (int c = 0; c <= max; c++) {
            row.add(cellMap.getOrDefault(c, ""));
        }
        return row;
    }

    private static List<String> normalize(List<String> row, int width) {
        List<String> out = new ArrayList<>(row);
        while (out.size() < width) {
            out.add("");
        }
        return out.size() > width ? out.subList(0, width) : out;
    }

    /** Minimal RFC 4180 parser: handles quoted fields, "" escapes, embedded commas/newlines. */
    static List<List<String>> parseCsv(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        int i = 0;
        int n = text.length();
        while (i < n) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < n && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i += 2;
                    } else {
                        inQuotes = false;
                        i++;
                    }
                } else {
                    field.append(c);
                    i++;
                }
            } else {
                switch (c) {
                    case '"' -> { inQuotes = true; i++; }
                    case ',' -> {
                        cur.add(field.toString());
                        field.setLength(0);
                        // Cap columns mid-row so a single line of a million commas aborts
                        // here instead of materialising a million-element list (the byte cap
                        // bounds raw size but not the row/column shape the XLSX path enforces).
                        if (cur.size() >= MAX_IMPORT_COLUMNS) {
                            throw new IllegalArgumentException(
                                    "CSV row exceeds the column limit of " + MAX_IMPORT_COLUMNS);
                        }
                        i++;
                    }
                    case '\r' -> i++; // swallow; the \n closes the row
                    case '\n' -> {
                        cur.add(field.toString());
                        field.setLength(0);
                        rows.add(cur);
                        if (rows.size() > MAX_IMPORT_ROWS) {
                            throw new IllegalArgumentException(
                                    "CSV exceeds the maximum of " + MAX_IMPORT_ROWS + " rows");
                        }
                        cur = new ArrayList<>();
                        i++;
                    }
                    default -> { field.append(c); i++; }
                }
            }
        }
        if (field.length() > 0 || !cur.isEmpty()) { // trailing field/row with no final newline
            cur.add(field.toString());
            rows.add(cur);
            if (rows.size() > MAX_IMPORT_ROWS) {
                throw new IllegalArgumentException(
                        "CSV exceeds the maximum of " + MAX_IMPORT_ROWS + " rows");
            }
        }
        return rows;
    }
}
