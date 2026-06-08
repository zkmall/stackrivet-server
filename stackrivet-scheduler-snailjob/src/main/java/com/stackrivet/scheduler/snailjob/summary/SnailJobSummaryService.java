package com.stackrivet.scheduler.snailjob.summary;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

/**
 * Read-only queries against the SnailJob server DB for the admin summary (ADR-0006 M3).
 * Couples to SnailJob's schema by design (the chosen "direct DB read" approach); never writes.
 */
public class SnailJobSummaryService {

    // SnailJob JobTaskBatchStatusEnum.
    private static final Map<Integer, String> BATCH_STATUS = Map.of(
            1, "WAITING", 2, "RUNNING", 3, "SUCCESS", 4, "FAIL", 5, "STOP", 6, "CANCEL");
    private static final int STATUS_SUCCESS = 3;
    private static final int STATUS_FAIL = 4;

    private final JdbcTemplate jdbc;
    private final String namespace;

    public SnailJobSummaryService(JdbcTemplate jdbc, String namespace) {
        this.jdbc = jdbc;
        this.namespace = namespace;
    }

    public List<SnailJobJobVo> listJobs(int limit) {
        return jdbc.query(
                """
                SELECT id, job_name, group_name, executor_info, job_status,
                       trigger_type, trigger_interval, next_trigger_at
                FROM sj_job
                WHERE deleted = 0 AND namespace_id = ?
                ORDER BY id DESC
                LIMIT ?
                """,
                (rs, i) -> new SnailJobJobVo(
                        rs.getLong("id"),
                        rs.getString("job_name"),
                        rs.getString("group_name"),
                        rs.getString("executor_info"),
                        (Integer) rs.getObject("job_status"),
                        (Integer) rs.getObject("trigger_type"),
                        rs.getString("trigger_interval"),
                        (Long) rs.getObject("next_trigger_at")),
                namespace, clampLimit(limit));
    }

    public List<SnailJobExecutionVo> recentExecutions(int limit) {
        return jdbc.query(
                """
                SELECT b.id, b.job_id, j.job_name, b.group_name, b.task_batch_status, b.execution_at
                FROM sj_job_task_batch b
                LEFT JOIN sj_job j ON j.id = b.job_id
                WHERE b.namespace_id = ?
                ORDER BY b.id DESC
                LIMIT ?
                """,
                (rs, i) -> {
                    Integer status = (Integer) rs.getObject("task_batch_status");
                    return new SnailJobExecutionVo(
                            rs.getLong("id"),
                            rs.getLong("job_id"),
                            rs.getString("job_name"),
                            rs.getString("group_name"),
                            status,
                            BATCH_STATUS.getOrDefault(status, "UNKNOWN"),
                            (Long) rs.getObject("execution_at"));
                },
                namespace, clampLimit(limit));
    }

    public SnailJobStatsVo stats() {
        long jobTotal = count("SELECT COUNT(*) FROM sj_job WHERE deleted = 0 AND namespace_id = ?", namespace);
        long jobEnabled = count(
                "SELECT COUNT(*) FROM sj_job WHERE deleted = 0 AND job_status = 1 AND namespace_id = ?", namespace);
        long execTotal = count("SELECT COUNT(*) FROM sj_job_task_batch WHERE namespace_id = ?", namespace);
        long execSuccess = count(
                "SELECT COUNT(*) FROM sj_job_task_batch WHERE namespace_id = ? AND task_batch_status = ?",
                namespace, STATUS_SUCCESS);
        long execFail = count(
                "SELECT COUNT(*) FROM sj_job_task_batch WHERE namespace_id = ? AND task_batch_status = ?",
                namespace, STATUS_FAIL);
        return new SnailJobStatsVo(jobTotal, jobEnabled, execTotal, execSuccess, execFail);
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0L : n;
    }

    private static int clampLimit(int limit) {
        if (limit < 1) {
            return 1;
        }
        return Math.min(limit, 200);
    }
}
