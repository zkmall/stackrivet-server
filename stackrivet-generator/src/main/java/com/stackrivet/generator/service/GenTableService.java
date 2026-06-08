package com.stackrivet.generator.service;

import com.stackrivet.common.web.PageR;
import com.stackrivet.generator.dto.GenTableImportRequest;
import com.stackrivet.generator.dto.GenTableQueryRequest;
import com.stackrivet.generator.dto.GenTableUpdateRequest;
import com.stackrivet.generator.entity.GenColumnEntity;
import com.stackrivet.generator.entity.GenTableEntity;
import com.stackrivet.generator.vo.DatabaseTableResponse;
import com.stackrivet.generator.vo.GenTableResponse;

import java.util.List;

/** Generator config use-cases: import physical tables + maintain field config. */
public interface GenTableService {

    /** Physical tables available to import (excludes framework + already-imported), paged in memory. */
    PageR<DatabaseTableResponse> listDatabaseTables(int page, int pageSize, String keyword);

    /** Import a physical table → sr_gen_table + sr_gen_column (types pre-filled). */
    GenTableResponse importTable(GenTableImportRequest request);

    /** Imported tables (paged, summary — no columns). */
    PageR<GenTableResponse> pageTables(GenTableQueryRequest query);

    /** Imported-table detail with its columns (ordered by sort_order). */
    GenTableResponse getTable(String id);

    /** Update table + per-column config; returns the refreshed detail. */
    GenTableResponse updateTable(String id, GenTableUpdateRequest request);

    /** Raw entity for downstream phases (preview/apply); throws 404 if absent. */
    GenTableEntity requireEntity(String id);

    /** Columns of a table ordered by sort_order. */
    List<GenColumnEntity> columnsOf(String genTableId);
}
