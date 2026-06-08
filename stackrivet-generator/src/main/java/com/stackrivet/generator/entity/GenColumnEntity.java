package com.stackrivet.generator.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus entity for {@code sr_gen_column} — per-field generation config
 * for an imported table. Tenant-scoped; no soft-delete (column config rows are
 * hard-deleted with their parent {@code sr_gen_table}).
 * Field set (capability: code-generator).
 */
@TableName("sr_gen_column")
public class GenColumnEntity {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    private String tenantId;
    private String genTableId;
    private String columnName;
    private String columnType;
    private String javaType;
    private String tsType;
    private String fieldName;
    private String fieldLabel;
    private Boolean primaryKey;
    private Boolean nullable;
    private Boolean listVisible;
    private Boolean formVisible;
    private Boolean queryEnabled;
    /** eq | like | between | in. */
    private String queryType;
    /** input | textarea | number | switch | date | datetime | select | asset. */
    private String controlType;
    private String dictCode;
    /** Validation rules as a JSON string. */
    private String validationRules;
    private Integer sortOrder;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @TableField(fill = FieldFill.INSERT)
    private String createdBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updatedBy;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public String getGenTableId() { return genTableId; }
    public void setGenTableId(String genTableId) { this.genTableId = genTableId; }
    public String getColumnName() { return columnName; }
    public void setColumnName(String columnName) { this.columnName = columnName; }
    public String getColumnType() { return columnType; }
    public void setColumnType(String columnType) { this.columnType = columnType; }
    public String getJavaType() { return javaType; }
    public void setJavaType(String javaType) { this.javaType = javaType; }
    public String getTsType() { return tsType; }
    public void setTsType(String tsType) { this.tsType = tsType; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getFieldLabel() { return fieldLabel; }
    public void setFieldLabel(String fieldLabel) { this.fieldLabel = fieldLabel; }
    public Boolean getPrimaryKey() { return primaryKey; }
    public void setPrimaryKey(Boolean primaryKey) { this.primaryKey = primaryKey; }
    public Boolean getNullable() { return nullable; }
    public void setNullable(Boolean nullable) { this.nullable = nullable; }
    public Boolean getListVisible() { return listVisible; }
    public void setListVisible(Boolean listVisible) { this.listVisible = listVisible; }
    public Boolean getFormVisible() { return formVisible; }
    public void setFormVisible(Boolean formVisible) { this.formVisible = formVisible; }
    public Boolean getQueryEnabled() { return queryEnabled; }
    public void setQueryEnabled(Boolean queryEnabled) { this.queryEnabled = queryEnabled; }
    public String getQueryType() { return queryType; }
    public void setQueryType(String queryType) { this.queryType = queryType; }
    public String getControlType() { return controlType; }
    public void setControlType(String controlType) { this.controlType = controlType; }
    public String getDictCode() { return dictCode; }
    public void setDictCode(String dictCode) { this.dictCode = dictCode; }
    public String getValidationRules() { return validationRules; }
    public void setValidationRules(String validationRules) { this.validationRules = validationRules; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
}
