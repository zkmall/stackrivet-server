package com.stackrivet.scheduler.snailjob.summary;

/** Aggregate counts for the admin summary header. */
public record SnailJobStatsVo(
        long jobTotal,
        long jobEnabled,
        long execTotal,
        long execSuccess,
        long execFail
) {
}
