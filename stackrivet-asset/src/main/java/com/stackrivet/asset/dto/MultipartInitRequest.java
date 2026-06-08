package com.stackrivet.asset.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

/**
 * Body of {@code POST /api/v1/assets/multipart} (client-driven multipart). {@code partCount}
 * is how many presigned part URLs the client wants; the client uploads each part directly, then
 * completes with the collected ETags.
 */
public record MultipartInitRequest(
        @NotBlank String filename,
        @NotBlank String contentType,
        @Positive long sizeBytes,
        // 10_000 is the S3/OSS multipart hard limit; capping here stops a huge partCount from
        // pre-sizing a giant list and looping that many presign calls.
        @Min(1) @Max(10_000) int partCount,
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
