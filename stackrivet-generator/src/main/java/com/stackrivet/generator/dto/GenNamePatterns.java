package com.stackrivet.generator.dto;

/**
 * Shared allow-list regexes for generator request fields. These values flow into
 * Java identifiers, on-disk directory names and migration paths, so each is
 * constrained to a conservative character set — keeping a malformed class or package
 * name from producing uncompilable output or an unexpected path, alongside the path
 * resolution {@code FileSystemGenerationOutput} already applies when writing files.
 *
 * <p>The optional-field patterns also accept the empty string so a client that sends
 * {@code ""} (rather than omitting the field) still falls through to the derived
 * default in the service layer, preserving the prior {@code @Size}-only behaviour.
 */
public final class GenNamePatterns {

    /** Required SQL identifier: a letter then letters/digits/underscore. */
    public static final String SQL_IDENTIFIER = "^[A-Za-z][A-Za-z0-9_]*$";

    /** SQL identifier prefix, or blank (e.g. {@code biz_}). */
    public static final String SQL_IDENTIFIER_OR_BLANK = "^[A-Za-z0-9_]*$";

    /** Module / feature slug used as a directory + path segment, or blank. */
    public static final String MODULE_NAME = "^([A-Za-z][A-Za-z0-9_-]*)?$";

    /** PascalCase-ish Java class name (letter then letters/digits), or blank. */
    public static final String CLASS_NAME = "^([A-Za-z][A-Za-z0-9]*)?$";

    /** Dotted Java package (each segment a Java identifier), or blank. */
    public static final String JAVA_PACKAGE =
            "^([a-zA-Z_][a-zA-Z0-9_]*(\\.[a-zA-Z_][a-zA-Z0-9_]*)*)?$";

    private GenNamePatterns() {}
}
