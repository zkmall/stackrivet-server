package com.stackrivet.system.user.dto;

import com.stackrivet.common.web.PageQuery;

public record UserQueryRequest(
        String keyword,
        String deptId,
        String status,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
