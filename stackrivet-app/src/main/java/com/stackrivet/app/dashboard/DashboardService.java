package com.stackrivet.app.dashboard;

import com.stackrivet.common.tenant.TenantContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Read-only dashboard aggregation. Lives in {@code stackrivet-app} (the assembly
 * module) and reads counts across module tables via {@link JdbcTemplate}; it does
 * not couple to any module's mapper/service. All queries are tenant-scoped and use
 * dialect-neutral SQL ({@code deleted = false}, and a literal {@code LIMIT 8} that is
 * valid on both MySQL and PostgreSQL).
 */
@Service
public class DashboardService {

    private static final String COUNT_USERS =
            "SELECT COUNT(*) FROM sr_sys_user WHERE tenant_id = ? AND deleted = false";
    private static final String COUNT_GEN_MODULES =
            "SELECT COUNT(*) FROM sr_gen_table WHERE tenant_id = ? AND deleted = false AND status = 'generated'";
    private static final String COUNT_ASSETS =
            "SELECT COUNT(*) FROM sr_asset WHERE tenant_id = ? AND deleted = false";
    private static final String COUNT_TASKS =
            "SELECT COUNT(*) FROM sr_task_instance WHERE tenant_id = ?";
    private static final String RECENT_GEN =
            "SELECT id, class_name, module_name, status, author, updated_at "
                    + "FROM sr_gen_table WHERE tenant_id = ? AND deleted = false "
                    + "ORDER BY updated_at DESC LIMIT 8"; // LIMIT <int> is valid on MySQL + PostgreSQL

    private final JdbcTemplate jdbc;

    public DashboardService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public DashboardOverviewResponse overview() {
        String tenant = TenantContext.required();
        long users = count(COUNT_USERS, tenant);
        long generatedModules = count(COUNT_GEN_MODULES, tenant);
        long assets = count(COUNT_ASSETS, tenant);
        long tasks = count(COUNT_TASKS, tenant);

        List<DashboardOverviewResponse.RecentGeneration> recent = jdbc.query(
                RECENT_GEN,
                (rs, rowNum) -> new DashboardOverviewResponse.RecentGeneration(
                        rs.getString("id"),
                        rs.getString("module_name"),
                        rs.getString("class_name"),
                        rs.getString("status"),
                        rs.getString("author"),
                        toIso(rs.getObject("updated_at", LocalDateTime.class))),
                tenant);
        return new DashboardOverviewResponse(users, generatedModules, assets, tasks, recent);
    }

    private long count(String sql, String tenant) {
        Long n = jdbc.queryForObject(sql, Long.class, tenant);
        return n == null ? 0L : n;
    }

    private static String toIso(LocalDateTime t) {
        return t == null ? null : t.toString();
    }
}
