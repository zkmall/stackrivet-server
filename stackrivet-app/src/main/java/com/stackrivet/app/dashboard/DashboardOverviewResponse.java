package com.stackrivet.app.dashboard;

import java.util.List;

/**
 * Real, tenant-scoped counts + recent code-generation activity for the admin
 * dashboard's first screen (replaces the previously hard-coded mock KPIs).
 */
public record DashboardOverviewResponse(
        long users,
        long generatedModules,
        long assets,
        long tasks,
        List<RecentGeneration> recentGenerations
) {
    public record RecentGeneration(
            String id,
            String module,
            String className,
            String status,
            String author,
            String updatedAt
    ) {}
}
