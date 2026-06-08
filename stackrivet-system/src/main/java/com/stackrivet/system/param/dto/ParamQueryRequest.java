package com.stackrivet.system.param.dto;

import com.stackrivet.common.web.PageQuery;

public record ParamQueryRequest(
        String keyword,
        String valueType,
        String scope,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
