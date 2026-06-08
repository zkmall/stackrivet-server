package com.stackrivet.task.instance.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stackrivet.task.instance.entity.TaskInstanceEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface TaskInstanceMapper extends BaseMapper<TaskInstanceEntity> {

    /**
     * System-wide timeout sweep, ONE bounded batch: mark up to {@code batchSize} still-active
     * tasks whose timeoutAt has passed as TIMEOUT, across ALL tenants. The caller loops until a
     * batch comes back short, so a large backlog never becomes one huge transaction holding row
     * locks on the whole table — each call is a short, bounded write. {@code @InterceptorIgnore}
     * bypasses the tenant filter so a background job with no TenantContext sees every tenant's rows.
     * Returns rows-affected.
     *
     * <p>The {@code id IN (SELECT id FROM (SELECT ... LIMIT n) t)} double-nesting is the portable
     * way to LIMIT an UPDATE: MySQL forbids both a bare LIMIT-in-IN subquery and selecting the
     * target table directly in the subquery, and the derived table sidesteps both; PostgreSQL
     * accepts the same shape. No dialect-specific functions.
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE sr_task_instance SET status = 'TIMEOUT', finished_at = #{now}, "
            + "error_code = 'TASK_TIMEOUT', error_category = 'TIMEOUT', "
            + "error_message = 'Task exceeded its timeout' "
            + "WHERE id IN (SELECT id FROM (SELECT id FROM sr_task_instance "
            + "WHERE status IN ('PENDING', 'RUNNING', 'RETRYING') "
            + "AND timeout_at IS NOT NULL AND timeout_at <= #{now} "
            + "LIMIT #{batchSize}) t)")
    int markExpiredBatchAcrossTenants(@Param("now") LocalDateTime now, @Param("batchSize") int batchSize);

    /**
     * Atomically transition a task to RUNNING only if it is still startable
     * (PENDING/RETRYING and not cancel-requested). Returns rows-affected: 1 means this
     * caller won the start, 0 means a concurrent caller already started it (or it left
     * the startable set). The tenant interceptor still scopes this UPDATE to the current
     * tenant. Raw SQL (not a lambda wrapper) so it is one round-trip and unit-testable
     * without the MP lambda cache.
     */
    @Update("UPDATE sr_task_instance SET status = 'RUNNING', started_at = #{now} "
            + "WHERE id = #{id} AND status IN ('PENDING', 'RETRYING') AND cancel_requested = FALSE")
    int startIfStartable(@Param("id") String id, @Param("now") LocalDateTime now);

    /**
     * Atomically transition an ACTIVE task (PENDING/RUNNING/RETRYING) to CANCELLED.
     * Returns rows-affected: 1 means this caller won the cancel, 0 means a concurrent
     * terminal write (success/fail/timeout — or another cancel) already left the active
     * set, so the caller must re-read and decide rather than blindly overwriting. Same
     * conditional-update discipline as {@link #startIfStartable}; the tenant interceptor
     * still scopes the UPDATE to the current tenant. {@code updated_at} is set explicitly
     * because this raw UPDATE bypasses the MyBatis-Plus auto-fill, and PostgreSQL has no
     * native ON UPDATE (the page query orders by updated_at).
     */
    @Update("UPDATE sr_task_instance SET status = 'CANCELLED', cancel_requested = TRUE, "
            + "finished_at = #{now}, updated_at = #{now} "
            + "WHERE id = #{id} AND status IN ('PENDING', 'RUNNING', 'RETRYING')")
    int cancelIfActive(@Param("id") String id, @Param("now") LocalDateTime now);

    /**
     * Atomically transition an ACTIVE task to SUCCESS. Returns rows-affected (1 won / 0 lost
     * the race to a concurrent terminal write — e.g. a cancel or a timeout sweep). The
     * {@code WHERE status IN (...)} guard is what stops "an already-cancelled task also
     * reports success". {@code result_*} use COALESCE so a null argument keeps the existing
     * value (mirroring the prior MyBatis-Plus not-null update strategy).
     */
    @Update("UPDATE sr_task_instance SET status = 'SUCCESS', progress = 100, "
            + "finished_at = #{now}, updated_at = #{now}, "
            + "result_asset_id = COALESCE(#{resultAssetId}, result_asset_id), "
            + "result_summary = COALESCE(#{resultSummary}, result_summary), "
            + "error_code = NULL, error_category = NULL, error_message = NULL "
            + "WHERE id = #{id} AND status IN ('PENDING', 'RUNNING', 'RETRYING')")
    int succeedIfActive(@Param("id") String id, @Param("now") LocalDateTime now,
                        @Param("resultAssetId") String resultAssetId, @Param("resultSummary") String resultSummary);

    /**
     * Atomically transition an ACTIVE task to FAILED. Returns rows-affected (1 won / 0 lost
     * the race). The guard stops a failure from overwriting a task that was concurrently
     * cancelled or already timed out.
     */
    @Update("UPDATE sr_task_instance SET status = 'FAILED', finished_at = #{now}, updated_at = #{now}, "
            + "error_code = #{errorCode}, error_category = #{errorCategory}, error_message = #{errorMessage} "
            + "WHERE id = #{id} AND status IN ('PENDING', 'RUNNING', 'RETRYING')")
    int failIfActive(@Param("id") String id, @Param("now") LocalDateTime now,
                     @Param("errorCode") String errorCode, @Param("errorCategory") String errorCategory,
                     @Param("errorMessage") String errorMessage);

    /**
     * Write progress (and, when non-null, a result summary) ONLY while the task is still
     * active. Returns rows-affected: 0 means the task reached a terminal state between the
     * read and this write, so the stale progress is dropped instead of resurrecting a
     * finished/cancelled task back into the active set.
     */
    @Update("UPDATE sr_task_instance SET progress = #{progress}, updated_at = #{now}, "
            + "result_summary = COALESCE(#{resultSummary}, result_summary) "
            + "WHERE id = #{id} AND status IN ('PENDING', 'RUNNING', 'RETRYING')")
    int updateProgressIfActive(@Param("id") String id, @Param("progress") int progress,
                               @Param("resultSummary") String resultSummary, @Param("now") LocalDateTime now);
}
