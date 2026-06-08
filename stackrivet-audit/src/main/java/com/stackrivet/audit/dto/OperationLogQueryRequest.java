package com.stackrivet.audit.dto;

import com.stackrivet.common.web.PageQuery;

import java.time.LocalDateTime;

public record OperationLogQueryRequest(
        String keyword,
        String userId,
        String operationType,
        Boolean success,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
