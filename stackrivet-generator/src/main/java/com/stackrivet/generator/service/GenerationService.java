package com.stackrivet.generator.service;

import com.stackrivet.common.web.PageR;
import com.stackrivet.generator.vo.GenApplyResultResponse;
import com.stackrivet.generator.vo.GenHistoryResponse;
import com.stackrivet.generator.vo.GenPreviewResponse;

import java.util.List;

/** Generation use-cases: preview, apply (with overwrite protection) and history. */
public interface GenerationService {

    /** Render the full file set and classify each as CREATE/OVERWRITE/SKIP (records a preview history row). */
    List<GenPreviewResponse> preview(String genTableId);

    /** Write all non-skipped files (SKIP only overridden by {@code overwrite}); records files + an apply history row. */
    GenApplyResultResponse apply(String genTableId, boolean overwrite);

    /** Generation history for a table (most recent first). */
    PageR<GenHistoryResponse> history(String genTableId, int page, int pageSize);

    /** Available template ids (1.0 ships {@code single-crud}). */
    List<String> templates();
}
