package com.stackrivet.importexport;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The load-bearing contract: data exported to a format must import back identically.
 * Uses the nasty cells (comma, double-quote, embedded newline) that break naive CSV handling.
 */
@DisplayName("TabularExporter ↔ TabularImporter · round-trip")
class TabularRoundTripTest {

    private final TabularExporter exporter = new TabularExporter();
    private final TabularImporter importer = new TabularImporter();

    private TabularData sample() {
        return new TabularData(
                List.of("id", "name", "note"),
                List.of(
                        List.of("1", "Alice", "plain"),
                        List.of("2", "Bob, Jr.", "two\nlines"),     // comma + newline
                        List.of("3", "O\"Brien", "with \"quotes\"") // double-quotes
                ));
    }

    @Test
    @DisplayName("CSV round-trips RFC-4180 edge cases (comma, quote, newline)")
    void csv_round_trip() throws Exception {
        byte[] bytes = exporter.export(sample(), ImportExportFormat.CSV);
        TabularData back = importer.read(new ByteArrayInputStream(bytes), ImportExportFormat.CSV);
        assertThat(back.headers()).containsExactly("id", "name", "note");
        assertThat(back.rows()).isEqualTo(sample().rows());
    }

    @Test
    @DisplayName("XLSX round-trips the same data via EasyExcel")
    void xlsx_round_trip() throws Exception {
        byte[] bytes = exporter.export(sample(), ImportExportFormat.XLSX);
        TabularData back = importer.read(new ByteArrayInputStream(bytes), ImportExportFormat.XLSX);
        assertThat(back.headers()).containsExactly("id", "name", "note");
        assertThat(back.rows()).isEqualTo(sample().rows());
    }

    @Test
    @DisplayName("format resolves from file extension (case-insensitive)")
    void format_from_extension() {
        assertThat(ImportExportFormat.fromExtension("CSV")).isEqualTo(ImportExportFormat.CSV);
        assertThat(ImportExportFormat.fromExtension("xlsx")).isEqualTo(ImportExportFormat.XLSX);
    }

    @Test
    @DisplayName("export · too many columns is rejected before serialization")
    void export_tooManyColumns_rejected() {
        int cols = TabularExporter.MAX_OUTPUT_COLUMNS + 1;
        List<String> wideHeader = Collections.nCopies(cols, "c");
        TabularData data = new TabularData(wideHeader, List.of(Collections.nCopies(cols, "x")));
        assertThatThrownBy(() -> exporter.export(data, ImportExportFormat.CSV))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("columns");
    }

    @Test
    @DisplayName("export · an over-long cell is rejected")
    void export_fatCell_rejected() {
        TabularData data = new TabularData(
                List.of("payload"),
                List.of(List.of("x".repeat(TabularExporter.MAX_CELL_CHARS + 1))));
        assertThatThrownBy(() -> exporter.export(data, ImportExportFormat.XLSX))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cell");
    }

    @Test
    @DisplayName("CSV import · a single row past the column ceiling aborts during parse")
    void csv_tooManyColumns_aborts() {
        // narrow file, one ultra-wide row: byte cap would not catch it, the column cap must
        String oneWideRow = String.join(",", Collections.nCopies(TabularImporter.MAX_IMPORT_COLUMNS + 1, "x"));
        assertThatThrownBy(() -> TabularImporter.parseCsv(oneWideRow))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("column");
    }

    @Test
    @DisplayName("CSV import · a row count past the ceiling aborts during parse")
    void csv_tooManyRows_aborts() {
        String manyRows = "x\n".repeat(TabularImporter.MAX_IMPORT_ROWS + 1);
        assertThatThrownBy(() -> TabularImporter.parseCsv(manyRows))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rows");
    }

    @Test
    @DisplayName("export · a row wider than the header is rejected (header width is not the ceiling)")
    void export_wideRowNarrowHeader_rejected() {
        int wide = TabularExporter.MAX_OUTPUT_COLUMNS + 1;
        TabularData data = new TabularData(
                List.of("only-one-header"),
                List.of(Collections.nCopies(wide, "x")));
        assertThatThrownBy(() -> exporter.export(data, ImportExportFormat.CSV))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("row");
    }

    @Test
    @DisplayName("export · an over-long HEADER cell is rejected (headers go through the writer too)")
    void export_fatHeader_rejected() {
        TabularData data = new TabularData(
                List.of("h".repeat(TabularExporter.MAX_CELL_CHARS + 1)),
                List.of(List.of("ok")));
        assertThatThrownBy(() -> exporter.export(data, ImportExportFormat.XLSX))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("header cell");
    }

    @Test
    @DisplayName("CSV formula-injection cells are neutralized with a leading quote (OWASP)")
    void csv_formula_injection_neutralized() {
        TabularData data = new TabularData(
                List.of("payload"),
                List.of(
                        List.of("=cmd|'/c calc'!A1"),
                        List.of("+1+1"),
                        List.of("-2+3"),
                        List.of("@SUM(A1)"),
                        List.of("safe value")));
        String csv = new String(exporter.export(data, ImportExportFormat.CSV),
                java.nio.charset.StandardCharsets.UTF_8);
        // each formula-trigger cell is prefixed with ' so a spreadsheet treats it as text
        assertThat(csv).contains("'=cmd").contains("'+1+1").contains("'-2+3").contains("'@SUM(A1)");
        // a benign cell is untouched (no spurious quote)
        assertThat(csv).contains("safe value").doesNotContain("'safe value");
    }
}
