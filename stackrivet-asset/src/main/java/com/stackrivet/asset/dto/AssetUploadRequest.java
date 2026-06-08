package com.stackrivet.asset.dto;

/**
 * Optional multipart form fields accompanying the file part on
 * {@code POST /api/v1/assets/upload}. All fields are optional — the
 * service derives sensible defaults from the file itself when omitted.
 */
public record AssetUploadRequest(
        String bizType,
        String refId,
        String visibility,
        String bucket
) {
    /** {@code private} (default) makes the download path go through the access policy. */
    public String resolvedVisibility() {
        return (visibility == null || visibility.isBlank()) ? "private" : visibility.toLowerCase();
    }

    /**
     * The target bucket: the request's {@code bucket} when supplied, else the
     * caller-provided {@code defaultBucket} (from {@code stackrivet.asset.default-bucket}).
     * The service validates the result against {@code AssetProperties.effectiveAllowedBuckets()}.
     */
    public String resolvedBucket(String defaultBucket) {
        return (bucket == null || bucket.isBlank()) ? defaultBucket : bucket;
    }
}
