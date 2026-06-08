package com.stackrivet.task.instance.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record TaskRetryRequest(
        @Size(max = 512) String reason,
        @Min(1) @Max(604800) Integer timeoutSeconds
) {
}
