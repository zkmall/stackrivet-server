package com.stackrivet.audit.vo;

import com.stackrivet.audit.entity.LoginLogEntity;

import java.time.LocalDateTime;

public record LoginLogResponse(
        String id,
        String traceId,
        String username,
        String userId,
        String ip,
        String userAgent,
        Boolean success,
        String failureReason,
        LocalDateTime createdAt
) {
    public static LoginLogResponse from(LoginLogEntity e) {
        if (e == null) return null;
        return new LoginLogResponse(
                e.getId(), e.getTraceId(), e.getUsername(), e.getUserId(),
                e.getIp(), e.getUserAgent(), e.getSuccess(), e.getFailureReason(),
                e.getCreatedAt()
        );
    }
}
