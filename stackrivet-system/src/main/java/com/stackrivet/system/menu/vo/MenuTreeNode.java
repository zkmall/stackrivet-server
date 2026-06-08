package com.stackrivet.system.menu.vo;

import com.stackrivet.system.menu.entity.SysMenuEntity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Recursive view for {@code GET /api/v1/menus/tree}. Mirrors
 * {@code DeptTreeNode} so the FE can reuse el-tree props verbatim.
 */
public final class MenuTreeNode {

    private final String id;
    private final String parentId;
    private final String type;
    private final String title;
    private final String path;
    private final String component;
    private final String permission;
    private final String icon;
    private final Integer sortOrder;
    private final Boolean visible;
    private final String status;
    private final LocalDateTime createdAt;
    private final List<MenuTreeNode> children = new ArrayList<>();

    public MenuTreeNode(SysMenuEntity e) {
        this.id = e.getId();
        this.parentId = e.getParentId();
        this.type = e.getType();
        this.title = e.getTitle();
        this.path = e.getPath();
        this.component = e.getComponent();
        this.permission = e.getPermission();
        this.icon = e.getIcon();
        this.sortOrder = e.getSortOrder();
        this.visible = e.getVisible();
        this.status = e.getStatus();
        this.createdAt = e.getCreatedAt();
    }

    public String getId() { return id; }
    public String getParentId() { return parentId; }
    public String getType() { return type; }
    public String getTitle() { return title; }
    public String getPath() { return path; }
    public String getComponent() { return component; }
    public String getPermission() { return permission; }
    public String getIcon() { return icon; }
    public Integer getSortOrder() { return sortOrder; }
    public Boolean getVisible() { return visible; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<MenuTreeNode> getChildren() { return children; }
}
