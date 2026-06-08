package com.stackrivet.generator.dto;

import com.stackrivet.common.web.PageQuery;

/** Paged query over imported generator tables. */
public record GenTableQueryRequest(
        String keyword,
        String status,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
