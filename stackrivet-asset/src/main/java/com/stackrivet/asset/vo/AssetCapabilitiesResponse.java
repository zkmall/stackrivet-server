package com.stackrivet.asset.vo;

/**
 * Active-storage capabilities the admin-ui queries before an upload so it can
 * pick the right path (transit / presigned-direct / multipart) instead of
 * blindly hitting an endpoint the configured backend does not support.
 *
 * <p>The Local adapter (dev default) only implements the small-file transit
 * upload; presigned direct + multipart are S3-/OSS-only per the PRD §1.5
 * version boundary, so both flags are {@code false} when {@code storageBackend}
 * is {@code local}. {@code maxFileSize} is the single size cap UploadPolicy
 * enforces across every path ({@code stackrivet.asset.max-file-size}).
 *
 * @param storageBackend          active backend — {@code local | s3 | aliyun_oss}
 * @param maxFileSize             max accepted file size in bytes (all paths)
 * @param supportsPresignedUpload large-file single-PUT direct upload available
 * @param supportsMultipartUpload chunked direct upload available
 */
public record AssetCapabilitiesResponse(
        String storageBackend,
        long maxFileSize,
        boolean supportsPresignedUpload,
        boolean supportsMultipartUpload
) {}
