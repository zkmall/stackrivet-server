package com.stackrivet.generator.vo;

/**
 * One file's preview classification before write.
 *
 * @param path     target path
 * @param fileType backend | frontend | test | manifest | ai_rule | migration
 * @param status   CREATE (new) | OVERWRITE (last-generated, safe) | SKIP (user-modified)
 */
public record GenPreviewResponse(String path, String fileType, String status) {
    public static final String CREATE = "CREATE";
    public static final String OVERWRITE = "OVERWRITE";
    public static final String SKIP = "SKIP";
}
