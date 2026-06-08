package com.stackrivet.task.scheduler;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * Framework-neutral execution context passed to StackRivet scheduled jobs.
 */
public record ScheduledJobContext(
        String jobId,
        String handlerName,
        String tenantId,
        Instant triggeredAt,
        Map<String, String> parameters,
        int shardIndex,
        int shardTotal
) {

    public ScheduledJobContext {
        if (isBlank(jobId)) {
            throw new IllegalArgumentException("jobId must not be blank");
        }
        if (isBlank(handlerName)) {
            throw new IllegalArgumentException("handlerName must not be blank");
        }
        Objects.requireNonNull(triggeredAt, "triggeredAt must not be null");
        parameters = parameters == null ? Map.of() : Map.copyOf(parameters);
        if (shardTotal < 1) {
            throw new IllegalArgumentException("shardTotal must be at least 1");
        }
        if (shardIndex < 0 || shardIndex >= shardTotal) {
            throw new IllegalArgumentException("shardIndex must be in [0, shardTotal)");
        }
    }

    public static ScheduledJobContext standalone(String jobId, String handlerName) {
        return new ScheduledJobContext(jobId, handlerName, null, Instant.now(), Map.of(), 0, 1);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
