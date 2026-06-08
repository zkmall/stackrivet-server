package com.stackrivet.task.instance.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TaskSubmitRequest(
        @NotBlank @Size(max = 64) String taskType,
        @Size(max = 128) String title,
        @Size(max = 128) String bizKey,
        @Size(max = 128) String idempotencyKey,
        @Size(max = 8192) String payload,
        @Min(0) @Max(20) Integer maxRetries,
        @Min(1) @Max(604800) Integer timeoutSeconds
) {
}
