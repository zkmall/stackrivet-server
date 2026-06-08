package com.stackrivet.task.instance.vo;

import com.stackrivet.task.instance.entity.TaskInstanceEntity;

import java.time.LocalDateTime;

public record TaskInstanceResponse(
        String id,
        String taskType,
        String title,
        String bizKey,
        String idempotencyKey,
        String payload,
        String status,
        Integer progress,
        Integer retryCount,
        Integer maxRetries,
        Boolean cancelRequested,
        LocalDateTime timeoutAt,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        String resultAssetId,
        String resultSummary,
        String errorCode,
        String errorCategory,
        String errorMessage,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String createdBy,
        String updatedBy
) {

    public static TaskInstanceResponse from(TaskInstanceEntity e) {
        if (e == null) return null;
        return new TaskInstanceResponse(
                e.getId(),
                e.getTaskType(),
                e.getTitle(),
                e.getBizKey(),
                e.getIdempotencyKey(),
                e.getPayload(),
                e.getStatus(),
                e.getProgress(),
                e.getRetryCount(),
                e.getMaxRetries(),
                e.getCancelRequested(),
                e.getTimeoutAt(),
                e.getStartedAt(),
                e.getFinishedAt(),
                e.getResultAssetId(),
                e.getResultSummary(),
                e.getErrorCode(),
                e.getErrorCategory(),
                e.getErrorMessage(),
                e.getCreatedAt(),
                e.getUpdatedAt(),
                e.getCreatedBy(),
                e.getUpdatedBy()
        );
    }
}
