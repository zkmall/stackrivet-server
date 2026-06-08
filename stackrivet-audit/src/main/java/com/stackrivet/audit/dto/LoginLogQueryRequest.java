package com.stackrivet.audit.dto;

import com.stackrivet.common.web.PageQuery;

import java.time.LocalDateTime;

public record LoginLogQueryRequest(
        String username,
        Boolean success,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
