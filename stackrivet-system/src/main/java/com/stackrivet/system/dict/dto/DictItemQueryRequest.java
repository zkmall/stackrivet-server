package com.stackrivet.system.dict.dto;

import com.stackrivet.common.web.PageQuery;
import com.stackrivet.common.web.PageR;

public record DictItemQueryRequest(
        String status,
        Integer page,
        Integer pageSize
) implements PageQuery {
    /**
     * Dict items intentionally default to a larger page (50) than the platform
     * default ({@value PageR#DEFAULT_PAGE_SIZE}): dictionary rows are short and
     * operators usually want a whole type on one screen. Still clamped to the
     * platform max ({@value PageR#MAX_PAGE_SIZE}).
     */
    @Override
    public int normalizedPageSize() {
        int size = (pageSize == null || pageSize < 1) ? 50 : pageSize;
        return Math.min(size, PageR.MAX_PAGE_SIZE);
    }
}
