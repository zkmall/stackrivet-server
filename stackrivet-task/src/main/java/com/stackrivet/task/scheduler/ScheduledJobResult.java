package com.stackrivet.task.scheduler;

import java.util.Map;

/**
 * Framework-neutral scheduled job result.
 */
public record ScheduledJobResult(
        boolean success,
        String message,
        Map<String, String> attributes
) {

    public ScheduledJobResult {
        message = message == null ? "" : message;
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
    }

    public static ScheduledJobResult success(String message) {
        return new ScheduledJobResult(true, message, Map.of());
    }

    public static ScheduledJobResult failure(String message) {
        return new ScheduledJobResult(false, message, Map.of());
    }
}
