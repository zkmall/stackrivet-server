package com.stackrivet.audit.vo;

import com.stackrivet.audit.entity.OperationLogEntity;

import java.time.LocalDateTime;

public record OperationLogResponse(
        String id,
        String traceId,
        String userId,
        String username,
        String ip,
        String userAgent,
        String method,
        String path,
        String operation,
        String operationType,
        String requestSummary,
        String responseSummary,
        Boolean success,
        String errorMessage,
        Integer durationMs,
        LocalDateTime createdAt
) {
    public static OperationLogResponse from(OperationLogEntity e) {
        if (e == null) return null;
        return new OperationLogResponse(
                e.getId(), e.getTraceId(), e.getUserId(), e.getUsername(),
                e.getIp(), e.getUserAgent(), e.getMethod(), e.getPath(),
                e.getOperation(), e.getOperationType(),
                e.getRequestSummary(), e.getResponseSummary(),
                e.getSuccess(), e.getErrorMessage(),
                e.getDurationMs(), e.getCreatedAt()
        );
    }
}
