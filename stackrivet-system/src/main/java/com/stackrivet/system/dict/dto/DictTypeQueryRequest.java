package com.stackrivet.system.dict.dto;

import com.stackrivet.common.web.PageQuery;

public record DictTypeQueryRequest(
        String keyword,
        String status,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
