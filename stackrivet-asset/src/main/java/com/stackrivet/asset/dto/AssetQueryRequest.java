package com.stackrivet.asset.dto;

import com.stackrivet.common.web.PageQuery;

/**
 * Pagination + filter parameters for {@code GET /api/v1/assets}.
 * Page cap (200) comes from {@link PageQuery} /.
 */
public record AssetQueryRequest(
        String bizType,
        String refId,
        String mimeType,
        Integer page,
        Integer pageSize
) implements PageQuery {
}
