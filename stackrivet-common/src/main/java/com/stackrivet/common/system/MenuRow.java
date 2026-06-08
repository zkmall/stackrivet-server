package com.stackrivet.common.system;

public record MenuRow(
        String id,
        String parentId,
        String type,
        String title,
        String path,
        String component,
        String permission,
        String icon,
        int sortOrder,
        boolean visible
) {
}
