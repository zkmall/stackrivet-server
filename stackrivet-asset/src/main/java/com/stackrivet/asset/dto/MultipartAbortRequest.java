package com.stackrivet.asset.dto;

import jakarta.validation.constraints.NotBlank;

/** Body of {@code POST /api/v1/assets/{id}/multipart/abort}. */
public record MultipartAbortRequest(
        @NotBlank String uploadId
) {}
