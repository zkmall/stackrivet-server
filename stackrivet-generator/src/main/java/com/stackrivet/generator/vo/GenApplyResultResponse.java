package com.stackrivet.generator.vo;

import java.util.List;

/** Result of an apply run. */
public record GenApplyResultResponse(
        int applied,
        int skipped,
        List<GenPreviewResponse> files) {
}
