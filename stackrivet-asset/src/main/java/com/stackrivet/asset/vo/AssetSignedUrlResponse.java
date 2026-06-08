package com.stackrivet.asset.vo;

/**
 * Returned by {@code GET /api/v1/assets/{id}/download}. Carries a freshly-minted
 * signed URL the client follows in a second request. The HTTP response itself
 * stays inside the unified {@code R<T>} envelope so traceId / error codes are
 * consistent with every other endpoint.
 */
public record AssetSignedUrlResponse(
        String downloadUrl,
        long expiresInSeconds
) {}
