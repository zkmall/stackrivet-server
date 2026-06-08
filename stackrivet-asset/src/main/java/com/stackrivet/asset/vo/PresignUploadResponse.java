package com.stackrivet.asset.vo;

import java.util.Map;

/**
 * Returned by {@code POST /api/v1/assets/presign-upload}. The client PUTs the file bytes to
 * {@code uploadUrl}, echoing every header in {@code requiredHeaders} (the presigned signature
 * covers them — currently {@code Content-Type}), then calls
 * {@code POST /api/v1/assets/{id}/complete} (using the returned {@code assetId}).
 */
public record PresignUploadResponse(
        String assetId,
        String uploadUrl,
        Map<String, String> requiredHeaders,
        long expiresInSeconds
) {}
