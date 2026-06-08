package com.stackrivet.scheduler.snailjob.summary;

import com.stackrivet.common.web.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Read-only SnailJob summary for the StackRivet admin (ADR-0006 M3). Only registered when the
 * optional SnailJob module + {@code stackrivet.scheduler.snailjob.summary.enabled=true} are present.
 * Job creation / management stays in the SnailJob console.
 */
@Tag(name = "SnailJob Summary")
@RestController
@RequestMapping("/api/v1/scheduler/snailjob")
public class SnailJobSummaryController {

    private final SnailJobSummaryService service;

    public SnailJobSummaryController(SnailJobSummaryService service) {
        this.service = service;
    }

    @Operation(summary = "List SnailJob job definitions")
    @GetMapping("/jobs")
    @PreAuthorize("hasAuthority('scheduler:snailjob:view')")
    public R<List<SnailJobJobVo>> jobs(@RequestParam(defaultValue = "50") int limit) {
        return R.ok(service.listJobs(limit));
    }

    @Operation(summary = "List recent SnailJob execution batches")
    @GetMapping("/executions")
    @PreAuthorize("hasAuthority('scheduler:snailjob:view')")
    public R<List<SnailJobExecutionVo>> executions(@RequestParam(defaultValue = "50") int limit) {
        return R.ok(service.recentExecutions(limit));
    }

    @Operation(summary = "SnailJob summary stats")
    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('scheduler:snailjob:view')")
    public R<SnailJobStatsVo> stats() {
        return R.ok(service.stats());
    }
}
