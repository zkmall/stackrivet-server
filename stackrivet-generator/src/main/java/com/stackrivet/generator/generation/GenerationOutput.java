package com.stackrivet.generator.generation;

import java.util.Optional;

/**
 * Abstraction over the generation output workspace so preview/apply can be unit
 * tested without touching the filesystem. The default impl writes under a
 * configured root.
 */
public interface GenerationOutput {

    /** @return sha256 of the file currently on disk at {@code relPath}, or empty if it does not exist. */
    Optional<String> currentHash(String relPath);

    /** Write {@code content} to {@code relPath} (creating parent dirs). */
    void write(String relPath, String content);
}
