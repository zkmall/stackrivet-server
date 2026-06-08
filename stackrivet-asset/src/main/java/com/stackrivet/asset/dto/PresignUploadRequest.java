package com.stackrivet.asset.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

/**
 * Body of {@code POST /api/v1/assets/presign-upload} (large-file path). The client declares
 * the file it intends to PUT directly to the storage backend; the service validates this against the
 * same {@code UploadPolicy} as the small-file path before minting a presigned URL.
 */
public record PresignUploadRequest(
        @NotBlank String filename,
        @NotBlank String contentType,
        @Positive long sizeBytes,
        String bizType,
        String refId,
        String visibility,
        String bucket
) {
    public String resolvedVisibility() {
        return (visibility == null || visibility.isBlank()) ? "private" : visibility.toLowerCase();
    }

    public String resolvedBucket(String defaultBucket) {
        return (bucket == null || bucket.isBlank()) ? defaultBucket : bucket;
    }
}
