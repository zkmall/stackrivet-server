package com.stackrivet.system.post.dto;

import com.stackrivet.common.web.PageQuery;

public record PostQueryRequest(
        String keyword,
        String status,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
