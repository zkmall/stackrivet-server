package com.stackrivet.scheduler.snailjob.summary;

/** A SnailJob job definition row (read-only view of sj_job) for the admin summary. */
public record SnailJobJobVo(
        Long id,
        String jobName,
        String groupName,
        String executorInfo,
        Integer jobStatus,        // 0=closed, 1=open
        Integer triggerType,      // 1=CRON, 2=fixed interval
        String triggerInterval,
        Long nextTriggerAt        // epoch millis
) {
}
