package com.stackrivet.task.instance.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.task.instance.dto.TaskQueryRequest;
import com.stackrivet.task.instance.dto.TaskRetryRequest;
import com.stackrivet.task.instance.dto.TaskSubmitRequest;
import com.stackrivet.task.instance.entity.TaskInstanceEntity;

import java.util.Optional;

public interface TaskInstanceService {

    Page<TaskInstanceEntity> page(TaskQueryRequest query);

    TaskInstanceEntity getById(String id);

    TaskInstanceEntity submit(TaskSubmitRequest request);

    TaskInstanceEntity requestCancel(String id);

    TaskInstanceEntity retry(String id, TaskRetryRequest request);

    TaskInstanceEntity requireRunnable(String id);

    TaskInstanceEntity markRunning(String id);

    /**
     * Atomically transition PENDING/RETRYING → RUNNING via a conditional UPDATE.
     * Returns the started instance if THIS call won the transition, or empty if the task
     * was already RUNNING (or a concurrent caller won) — so the caller knows whether to
     * actually launch execution and never double-runs. Throws on a terminal state.
     */
    Optional<TaskInstanceEntity> tryStart(String id);

    TaskInstanceEntity updateProgress(String id, int progress, String resultSummary);

    TaskInstanceEntity markSuccess(String id, String resultAssetId, String resultSummary);

    TaskInstanceEntity markFailed(String id, String errorCode, String errorCategory, String errorMessage);

    int markExpiredTimeouts(int limit);
}
