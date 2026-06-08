package com.stackrivet.asset.vo;

import java.util.List;

/**
 * Returned by {@code POST /api/v1/assets/multipart}. The client PUTs each part's bytes to its
 * presigned {@code url}, collects the ETag from each response, then calls
 * {@code /assets/{assetId}/multipart/complete} with {@code uploadId} + the part ETags.
 */
public record MultipartInitResponse(
        String assetId,
        String uploadId,
        List<PartUrl> parts,
        long expiresInSeconds
) {
    /** A presigned PUT URL for one part. */
    public record PartUrl(int partNumber, String url) {}
}
