package com.stackrivet.generator.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus entity for {@code sr_gen_file} — every file written by an apply,
 * with the content hash the next preview compares against to detect user edits.
 * Append/replace record (no soft-delete). Tenant-scoped.
 * Field set (capability: code-generator).
 */
@TableName("sr_gen_file")
public class GenFileEntity {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    private String tenantId;
    private String genTableId;
    private String filePath;
    /** backend | frontend | test | migration | manifest | ai_rule. */
    private String fileType;
    private String contentHash;
    private String templateVersion;
    private LocalDateTime lastGeneratedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public String getGenTableId() { return genTableId; }
    public void setGenTableId(String genTableId) { this.genTableId = genTableId; }
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }
    public String getContentHash() { return contentHash; }
    public void setContentHash(String contentHash) { this.contentHash = contentHash; }
    public String getTemplateVersion() { return templateVersion; }
    public void setTemplateVersion(String templateVersion) { this.templateVersion = templateVersion; }
    public LocalDateTime getLastGeneratedAt() { return lastGeneratedAt; }
    public void setLastGeneratedAt(LocalDateTime lastGeneratedAt) { this.lastGeneratedAt = lastGeneratedAt; }
}
