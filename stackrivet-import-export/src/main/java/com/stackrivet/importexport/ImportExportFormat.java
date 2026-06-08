package com.stackrivet.importexport;

/**
 * Supported tabular import/export formats.
 */
public enum ImportExportFormat {

    CSV("text/csv", "csv"),
    XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx");

    private final String mimeType;
    private final String extension;

    ImportExportFormat(String mimeType, String extension) {
        this.mimeType = mimeType;
        this.extension = extension;
    }

    public String mimeType() {
        return mimeType;
    }

    public String extension() {
        return extension;
    }

    /** Resolve a format from a file extension (case-insensitive). */
    public static ImportExportFormat fromExtension(String ext) {
        if (ext == null) {
            throw new IllegalArgumentException("extension is required");
        }
        return switch (ext.toLowerCase()) {
            case "csv" -> CSV;
            case "xlsx" -> XLSX;
            default -> throw new IllegalArgumentException("Unsupported import/export format: " + ext);
        };
    }
}
