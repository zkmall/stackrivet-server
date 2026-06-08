package com.stackrivet.system.menu.dto;

import com.stackrivet.common.web.PageQuery;

public record MenuQueryRequest(
        String keyword,
        String type,
        String status,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
