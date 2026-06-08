package com.stackrivet.audit.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus entity for {@code sr_audit_exception_log}.
 * Append-only writes from {@code AuditExceptionSpi} called by the app's {@code GlobalExceptionHandler}.
 */
@TableName("sr_audit_exception_log")
public class ExceptionLogEntity {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    private String traceId;
    private String exceptionType;
    private String message;
    private String stackDigest;
    private String path;
    private String userId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getStackDigest() { return stackDigest; }
    public void setStackDigest(String stackDigest) { this.stackDigest = stackDigest; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
