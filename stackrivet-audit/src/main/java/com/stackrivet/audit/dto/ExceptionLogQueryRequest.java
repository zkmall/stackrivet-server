package com.stackrivet.audit.dto;

import com.stackrivet.common.web.PageQuery;

import java.time.LocalDateTime;

public record ExceptionLogQueryRequest(
        String traceId,
        String exceptionType,
        String path,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
