package com.stackrivet.task.instance;

import java.util.Locale;

/**
 * High-level task failure buckets used for filtering and support triage.
 */
public enum TaskErrorCategory {

    VALIDATION,
    PERMISSION,
    IO,
    REMOTE,
    TIMEOUT,
    UNKNOWN;

    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return UNKNOWN.name();
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException ex) {
            return UNKNOWN.name();
        }
    }
}
