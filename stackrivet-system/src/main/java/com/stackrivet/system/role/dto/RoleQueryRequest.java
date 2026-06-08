package com.stackrivet.system.role.dto;

import com.stackrivet.common.web.PageQuery;

public record RoleQueryRequest(
        String keyword,
        String status,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
