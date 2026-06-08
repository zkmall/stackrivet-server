package com.stackrivet.scheduler.snailjob.summary;

/** A recent SnailJob execution batch (read-only view of sj_job_task_batch) for the admin summary. */
public record SnailJobExecutionVo(
        Long id,
        Long jobId,
        String jobName,
        String groupName,
        Integer taskBatchStatus,       // SnailJob JobTaskBatchStatusEnum
        String taskBatchStatusLabel,   // WAITING/RUNNING/SUCCESS/FAIL/STOP/CANCEL/UNKNOWN
        Long executionAt               // epoch millis
) {
}
