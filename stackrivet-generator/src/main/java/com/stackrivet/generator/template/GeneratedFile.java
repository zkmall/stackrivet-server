package com.stackrivet.generator.template;

/**
 * One rendered artifact awaiting preview/apply.
 *
 * @param path     target path relative to the generation output root
 * @param fileType backend | frontend | test | migration | manifest | ai_rule
 * @param content  rendered text
 */
public record GeneratedFile(String path, String fileType, String content) {
}
