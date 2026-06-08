package com.stackrivet.audit.vo;

import com.stackrivet.audit.entity.ExceptionLogEntity;

import java.time.LocalDateTime;

public record ExceptionLogResponse(
        String id,
        String traceId,
        String exceptionType,
        String message,
        String path,
        String userId,
        LocalDateTime createdAt
) {
    public static ExceptionLogResponse from(ExceptionLogEntity e) {
        if (e == null) return null;
        return new ExceptionLogResponse(
                e.getId(), e.getTraceId(), e.getExceptionType(),
                e.getMessage(), e.getPath(), e.getUserId(),
                e.getCreatedAt()
        );
    }
}
