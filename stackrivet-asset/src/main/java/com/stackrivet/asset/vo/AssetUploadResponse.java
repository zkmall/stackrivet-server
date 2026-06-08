package com.stackrivet.asset.vo;

/**
 * Returned by {@code POST /api/v1/assets/upload} (201 Created).
 * {@code downloadUrl} is a signed URL valid for {@code expiresInSeconds} seconds.
 */
public record AssetUploadResponse(
        String assetId,
        String downloadUrl,
        long expiresInSeconds
) {}
