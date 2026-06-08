package com.stackrivet.asset.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Body of {@code POST /api/v1/assets/{id}/multipart/complete}. The client returns the {@code uploadId}
 * it received from init and the ETag of every uploaded part (from each part PUT's response).
 */
public record MultipartCompleteRequest(
        @NotBlank String uploadId,
        // 10_000 mirrors the S3/OSS part ceiling enforced at init (MultipartInitRequest.partCount).
        @NotEmpty @Size(max = 10_000) @Valid List<Part> parts
) {
    public record Part(
            @Min(1) int partNumber,
            @NotBlank String etag
    ) {}
}
