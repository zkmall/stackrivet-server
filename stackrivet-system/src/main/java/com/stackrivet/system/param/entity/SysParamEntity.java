package com.stackrivet.system.param.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus entity for {@code sr_sys_param}.
 * <p>
 * The parameter key is stored in the
 * {@code param_key} column (renamed from the reserved word {@code key} in
 * migration {@code V20260601_016} so a single un-quoted mapping is dialect-safe
 * on both MySQL and PostgreSQL). The Java field stays {@code key} and the API
 * contract is unchanged.
 * <p>
 * The {@code encrypted} flag is stored as a {@link Boolean}. At-rest
 * encryption of the {@code value} column is a non-goal in v1; the flag only
 * drives VO-layer redaction (see {@code SysParamResponse}). When a real
 * key-management facility lands in {@code stackrivet-security}, the encrypt /
 * decrypt round-trip slots in at the service boundary.
 */
@TableName("sr_sys_param")
public class SysParamEntity {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    private String tenantId;

    /**
     * Parameter key. The field is named {@code paramKey} (not {@code key}) so MyBatis-Plus
     * maps it to the non-reserved {@code param_key} column by default convention and never
     * emits a reserved-word identifier (a {@code @TableField("key")} forced MP to generate
     * {@code ... AS key ...}, which is a syntax error on MySQL and PostgreSQL). The VO/DTO
     * keep the JSON field name {@code key}, so the API contract is unchanged.
     */
    private String paramKey;

    private String value;
    private String valueType;
    private String scope;
    private Boolean encrypted;
    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public String getParamKey() { return paramKey; }
    public void setParamKey(String paramKey) { this.paramKey = paramKey; }
    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
    public String getValueType() { return valueType; }
    public void setValueType(String valueType) { this.valueType = valueType; }
    public String getScope() { return scope; }
    public void setScope(String scope) { this.scope = scope; }
    public Boolean getEncrypted() { return encrypted; }
    public void setEncrypted(Boolean encrypted) { this.encrypted = encrypted; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
