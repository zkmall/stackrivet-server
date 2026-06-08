package com.stackrivet.generator.controller;

import com.stackrivet.common.web.PageR;
import com.stackrivet.common.web.R;
import com.stackrivet.generator.dto.GenTableImportRequest;
import com.stackrivet.generator.dto.GenTableQueryRequest;
import com.stackrivet.generator.dto.GenTableUpdateRequest;
import com.stackrivet.generator.service.GenTableService;
import com.stackrivet.generator.service.GenerationService;
import com.stackrivet.generator.vo.DatabaseTableResponse;
import com.stackrivet.generator.vo.GenApplyResultResponse;
import com.stackrivet.generator.vo.GenHistoryResponse;
import com.stackrivet.generator.vo.GenPreviewResponse;
import com.stackrivet.generator.vo.GenTableResponse;

import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Code generator config API · {@code /api/v1/generator}.
 * <p>
 * Permission tokens (minimum-privilege):
 * <ul>
 *   <li>{@code generator:table:list}    — list physical / imported tables + detail + history.</li>
 *   <li>{@code generator:table:import}  — import a physical table.</li>
 *   <li>{@code generator:table:config}  — update table + field config.</li>
 *   <li>{@code generator:table:preview} — preview generation (CREATE / OVERWRITE / SKIP).</li>
 *   <li>{@code generator:table:apply}   — apply generation (write files).</li>
 * </ul>
 */
@Tag(name = "Code Generator")
@RestController
@RequestMapping("/api/v1/generator")
public class GeneratorController {

    private final GenTableService genTableService;
    private final GenerationService generationService;

    public GeneratorController(GenTableService genTableService, GenerationService generationService) {
        this.genTableService = genTableService;
        this.generationService = generationService;
    }

    @Operation(summary = "List importable physical database tables (paged)")
    @GetMapping("/database-tables")
    @PreAuthorize("hasAuthority('generator:table:list')")
    public R<PageR<DatabaseTableResponse>> databaseTables(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String keyword) {
        return R.ok(genTableService.listDatabaseTables(page, pageSize, keyword));
    }

    @Operation(summary = "Import a physical table into the generator")
    @PostMapping("/tables/import")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('generator:table:import')")
    public R<GenTableResponse> importTable(@Valid @RequestBody GenTableImportRequest request) {
        return R.ok(genTableService.importTable(request));
    }

    @Operation(summary = "List imported generator tables (paged)")
    @GetMapping("/tables")
    @PreAuthorize("hasAuthority('generator:table:list')")
    public R<PageR<GenTableResponse>> tables(@ModelAttribute GenTableQueryRequest query) {
        return R.ok(genTableService.pageTables(query));
    }

    @Operation(summary = "Get an imported table's config + columns")
    @GetMapping("/tables/{id}")
    @PreAuthorize("hasAuthority('generator:table:list')")
    public R<GenTableResponse> table(@PathVariable String id) {
        return R.ok(genTableService.getTable(id));
    }

    @Operation(summary = "Update a table's generation config + field config")
    @PutMapping("/tables/{id}")
    @PreAuthorize("hasAuthority('generator:table:config')")
    public R<GenTableResponse> updateTable(@PathVariable String id,
                                     @Valid @RequestBody GenTableUpdateRequest request) {
        return R.ok(genTableService.updateTable(id, request));
    }

    @Operation(summary = "Preview generation (each file CREATE / OVERWRITE / SKIP)")
    @PostMapping("/tables/{id}/preview")
    @PreAuthorize("hasAuthority('generator:table:preview')")
    public R<List<GenPreviewResponse>> preview(@PathVariable String id) {
        return R.ok(generationService.preview(id));
    }

    @Operation(summary = "Apply generation (writes files; user-modified files skipped unless overwrite=true)")
    @PostMapping("/tables/{id}/apply")
    @PreAuthorize("hasAuthority('generator:table:apply')")
    public R<GenApplyResultResponse> apply(@PathVariable String id,
                                     @RequestParam(defaultValue = "false") boolean overwrite) {
        return R.ok(generationService.apply(id, overwrite));
    }

    @Operation(summary = "Generation history for a table")
    @GetMapping("/tables/{id}/history")
    @PreAuthorize("hasAuthority('generator:table:list')")
    public R<PageR<GenHistoryResponse>> history(@PathVariable String id,
                                          @RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(generationService.history(id, page, pageSize));
    }

    @Operation(summary = "List available generation templates")
    @GetMapping("/templates")
    @PreAuthorize("hasAuthority('generator:table:list')")
    public R<List<String>> templates() {
        return R.ok(generationService.templates());
    }
}
