package com.stackrivet.app.dashboard;

import com.stackrivet.common.web.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin dashboard overview — real, tenant-scoped counts + recent generation
 * activity for the first screen (replaces the prior hard-coded mock KPIs).
 */
@Tag(name = "Dashboard")
@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Operation(summary = "Dashboard overview: tenant-scoped counts + recent code generations")
    @GetMapping("/overview")
    @PreAuthorize("isAuthenticated()")
    public R<DashboardOverviewResponse> overview() {
        return R.ok(dashboardService.overview());
    }
}
