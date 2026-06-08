package com.stackrivet.generator.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus entity for {@code sr_gen_history} — one row per preview/apply/rollback
 * run. Append-only (no update / soft-delete). Tenant-scoped.
 * Field set (capability: code-generator).
 */
@TableName("sr_gen_history")
public class GenHistoryEntity {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    private String tenantId;
    private String genTableId;
    /** preview | apply | rollback. */
    private String action;
    private String operatorId;
    private Integer fileCount;
    private LocalDateTime createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public String getGenTableId() { return genTableId; }
    public void setGenTableId(String genTableId) { this.genTableId = genTableId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public Integer getFileCount() { return fileCount; }
    public void setFileCount(Integer fileCount) { this.fileCount = fileCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
