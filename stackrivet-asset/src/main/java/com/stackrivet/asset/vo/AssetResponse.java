package com.stackrivet.asset.vo;

import com.stackrivet.asset.entity.AssetEntity;

import java.time.LocalDateTime;

/**
 * Read VO returned by {@code GET /api/v1/assets/{id}} + the list endpoint.
 * Sanitised: no tenantId, no audit/soft-delete columns, no sha256 (server-internal).
 */
public record AssetResponse(
        String id,
        String ownerId,
        String storageBackend,
        String bucket,
        String objectKey,
        String originalName,
        String mimeType,
        String extension,
        Long sizeBytes,
        String visibility,
        String bizType,
        String refId,
        String status,
        LocalDateTime createdAt
) {
    public static AssetResponse from(AssetEntity e) {
        return new AssetResponse(
                e.getId(), e.getOwnerId(), e.getStorageBackend(), e.getBucket(),
                e.getObjectKey(), e.getOriginalName(), e.getMimeType(), e.getExtension(),
                e.getSizeBytes(), e.getVisibility(), e.getBizType(), e.getRefId(),
                e.getStatus(), e.getCreatedAt());
    }
}
