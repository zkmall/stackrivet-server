package com.stackrivet.task.instance.dto;

import com.stackrivet.common.web.PageQuery;

public record TaskQueryRequest(
        String keyword,
        String taskType,
        String status,
        String bizKey,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
