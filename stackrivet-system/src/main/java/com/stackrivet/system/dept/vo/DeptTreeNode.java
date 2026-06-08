package com.stackrivet.system.dept.vo;

import com.stackrivet.system.dept.entity.SysDeptEntity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Recursive view for the {@code GET /api/v1/departments/tree} endpoint. The service
 * layer builds the forest in-memory from a single flat SELECT, then groups
 * children under their parent, so the front end can render an entire org tree
 * from one HTTP call.
 */
public final class DeptTreeNode {

    private final String id;
    private final String parentId;
    private final String name;
    private final String code;
    private final Integer sortOrder;
    private final String status;
    private final LocalDateTime createdAt;
    private final List<DeptTreeNode> children = new ArrayList<>();

    public DeptTreeNode(SysDeptEntity e) {
        this.id = e.getId();
        this.parentId = e.getParentId();
        this.name = e.getName();
        this.code = e.getCode();
        this.sortOrder = e.getSortOrder();
        this.status = e.getStatus();
        this.createdAt = e.getCreatedAt();
    }

    public String getId() { return id; }
    public String getParentId() { return parentId; }
    public String getName() { return name; }
    public String getCode() { return code; }
    public Integer getSortOrder() { return sortOrder; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<DeptTreeNode> getChildren() { return children; }
}
