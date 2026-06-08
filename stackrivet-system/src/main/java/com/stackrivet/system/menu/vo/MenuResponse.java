package com.stackrivet.system.menu.vo;

import com.stackrivet.system.menu.entity.SysMenuEntity;

import java.time.LocalDateTime;

public record MenuResponse(
        String id,
        String parentId,
        String type,
        String title,
        String path,
        String component,
        String permission,
        String icon,
        Integer sortOrder,
        Boolean visible,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static MenuResponse from(SysMenuEntity e) {
        if (e == null) return null;
        return new MenuResponse(
                e.getId(), e.getParentId(), e.getType(), e.getTitle(),
                e.getPath(), e.getComponent(), e.getPermission(), e.getIcon(),
                e.getSortOrder(), e.getVisible(), e.getStatus(),
                e.getCreatedAt(), e.getUpdatedAt()
        );
    }
}
