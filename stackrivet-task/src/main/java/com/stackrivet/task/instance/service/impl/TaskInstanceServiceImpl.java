package com.stackrivet.task.instance.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.exception.ErrorCode;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.task.instance.TaskErrorCategory;
import com.stackrivet.task.instance.TaskStatus;
import com.stackrivet.task.instance.dto.TaskQueryRequest;
import com.stackrivet.task.instance.dto.TaskRetryRequest;
import com.stackrivet.task.instance.dto.TaskSubmitRequest;
import com.stackrivet.task.instance.entity.TaskInstanceEntity;
import com.stackrivet.task.instance.mapper.TaskInstanceMapper;
import com.stackrivet.task.instance.service.TaskInstanceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class TaskInstanceServiceImpl implements TaskInstanceService {

    private static final int DEFAULT_MAX_RETRIES = 0;
    private static final int MAX_TIMEOUT_BATCH = 500;

    private final TaskInstanceMapper mapper;
    private final IdGenerator idGenerator;

    public TaskInstanceServiceImpl(TaskInstanceMapper mapper, IdGenerator idGenerator) {
        this.mapper = mapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public Page<TaskInstanceEntity> page(TaskQueryRequest q) {
        Page<TaskInstanceEntity> page = new Page<>(q.normalizedPage(), q.normalizedPageSize());
        LambdaQueryWrapper<TaskInstanceEntity> w = Wrappers.lambdaQuery();
        if (StringUtils.hasText(q.keyword())) {
            w.and(x -> x.like(TaskInstanceEntity::getTitle, q.keyword())
                    .or().like(TaskInstanceEntity::getTaskType, q.keyword())
                    .or().like(TaskInstanceEntity::getBizKey, q.keyword())
                    .or().like(TaskInstanceEntity::getIdempotencyKey, q.keyword()));
        }
        if (StringUtils.hasText(q.taskType())) {
            w.eq(TaskInstanceEntity::getTaskType, q.taskType());
        }
        if (StringUtils.hasText(q.status())) {
            w.eq(TaskInstanceEntity::getStatus, TaskStatus.parse(q.status()).name());
        }
        if (StringUtils.hasText(q.bizKey())) {
            w.eq(TaskInstanceEntity::getBizKey, q.bizKey());
        }
        w.orderByDesc(TaskInstanceEntity::getUpdatedAt);
        return mapper.selectPage(page, w);
    }

    @Override
    public TaskInstanceEntity getById(String id) {
        TaskInstanceEntity e = mapper.selectById(id);
        if (e == null) {
            throw new BusinessException(ErrorCode.TASK_INSTANCE_NOT_FOUND_404, id);
        }
        return e;
    }

    @Override
    @Transactional
    public TaskInstanceEntity submit(TaskSubmitRequest request) {
        String idempotencyKey = normalizeBlank(request.idempotencyKey());
        if (idempotencyKey != null) {
            TaskInstanceEntity existing = mapper.selectOne(Wrappers.<TaskInstanceEntity>lambdaQuery()
                    .eq(TaskInstanceEntity::getIdempotencyKey, idempotencyKey));
            if (existing != null) {
                return existing;
            }
        }

        TaskInstanceEntity e = new TaskInstanceEntity();
        e.setId(idGenerator.newId("K"));
        e.setTenantId(TenantContext.required());
        e.setTaskType(request.taskType());
        e.setTitle(StringUtils.hasText(request.title()) ? request.title() : request.taskType());
        e.setBizKey(normalizeBlank(request.bizKey()));
        e.setIdempotencyKey(idempotencyKey);
        e.setPayload(normalizeBlank(request.payload()));
        e.setStatus(TaskStatus.PENDING.name());
        e.setProgress(0);
        e.setRetryCount(0);
        e.setMaxRetries(request.maxRetries() == null ? DEFAULT_MAX_RETRIES : request.maxRetries());
        e.setCancelRequested(false);
        if (request.timeoutSeconds() != null) {
            e.setTimeoutAt(LocalDateTime.now().plusSeconds(request.timeoutSeconds()));
        }
        mapper.insert(e);
        return e;
    }

    @Override
    @Transactional
    public TaskInstanceEntity requestCancel(String id) {
        TaskInstanceEntity e = getById(id);
        TaskStatus status = statusOf(e);
        if (status == TaskStatus.CANCELLED) {
            return e;
        }
        if (!status.canCancel()) {
            throw invalidTransition(id, status, "CANCELLED");
        }
        LocalDateTime now = LocalDateTime.now();
        // Conditional UPDATE: only a still-active row transitions to CANCELLED, so a cancel
        // can never overwrite a task that concurrently reached a terminal state.
        if (mapper.cancelIfActive(id, now) == 0) {
            TaskInstanceEntity latest = getById(id);
            if (statusOf(latest) == TaskStatus.CANCELLED) {
                return latest; // a concurrent cancel won — idempotent
            }
            throw invalidTransition(id, statusOf(latest), "CANCELLED"); // already finished otherwise
        }
        e.setCancelRequested(true);
        e.setStatus(TaskStatus.CANCELLED.name());
        e.setFinishedAt(now);
        return e;
    }

    @Override
    @Transactional
    public TaskInstanceEntity retry(String id, TaskRetryRequest request) {
        TaskInstanceEntity e = getById(id);
        TaskStatus status = statusOf(e);
        if (!status.canRetry()) {
            throw invalidTransition(id, status, "RETRYING");
        }
        int retryCount = e.getRetryCount() == null ? 0 : e.getRetryCount();
        int maxRetries = e.getMaxRetries() == null ? 0 : e.getMaxRetries();
        if (retryCount >= maxRetries) {
            throw new BusinessException(ErrorCode.TASK_RETRY_LIMIT_409, id, retryCount, maxRetries);
        }
        e.setRetryCount(retryCount + 1);
        e.setStatus(TaskStatus.RETRYING.name());
        e.setProgress(0);
        e.setCancelRequested(false);
        e.setStartedAt(null);
        e.setFinishedAt(null);
        if (request != null && request.timeoutSeconds() != null) {
            e.setTimeoutAt(LocalDateTime.now().plusSeconds(request.timeoutSeconds()));
        }
        e.setErrorCode(null);
        e.setErrorCategory(null);
        e.setErrorMessage(null);
        String reason = normalizeBlank(request == null ? null : request.reason());
        if (reason != null) {
            e.setResultSummary("Retry requested: " + reason);
        }
        mapper.updateById(e);
        return e;
    }

    @Override
    public TaskInstanceEntity requireRunnable(String id) {
        TaskInstanceEntity e = getById(id);
        TaskStatus status = statusOf(e);
        if (!status.canStart()) {
            throw invalidTransition(id, status, "RUNNING");
        }
        if (Boolean.TRUE.equals(e.getCancelRequested())) {
            throw invalidTransition(id, status, "RUNNING(cancel requested)");
        }
        return e;
    }

    @Override
    @Transactional
    public TaskInstanceEntity markRunning(String id) {
        TaskInstanceEntity e = getById(id);
        TaskStatus status = statusOf(e);
        if (status == TaskStatus.RUNNING) {
            return e;
        }
        if (!status.canStart()) {
            throw invalidTransition(id, status, "RUNNING");
        }
        if (Boolean.TRUE.equals(e.getCancelRequested())) {
            throw invalidTransition(id, status, "RUNNING(cancel requested)");
        }
        e.setStatus(TaskStatus.RUNNING.name());
        e.setStartedAt(LocalDateTime.now());
        mapper.updateById(e);
        return e;
    }

    @Override
    @Transactional
    public Optional<TaskInstanceEntity> tryStart(String id) {
        TaskInstanceEntity e = getById(id);
        TaskStatus status = statusOf(e);
        if (status == TaskStatus.RUNNING) {
            return Optional.empty(); // already running — idempotent, caller must not re-execute
        }
        if (status != TaskStatus.PENDING && status != TaskStatus.RETRYING) {
            throw invalidTransition(id, status, "RUNNING"); // terminal state — cannot start
        }
        if (Boolean.TRUE.equals(e.getCancelRequested())) {
            throw invalidTransition(id, status, "RUNNING(cancel requested)");
        }
        // Conditional UPDATE (raw SQL): only a row still in a startable state is
        // transitioned, so two concurrent enqueues can never both win — exactly one
        // gets startIfStartable == 1.
        LocalDateTime now = LocalDateTime.now();
        int updated = mapper.startIfStartable(id, now);
        if (updated == 0) {
            return Optional.empty(); // a concurrent starter won the transition — do not double-execute
        }
        e.setStatus(TaskStatus.RUNNING.name());
        e.setStartedAt(now);
        return Optional.of(e);
    }

    @Override
    @Transactional
    public TaskInstanceEntity updateProgress(String id, int progress, String resultSummary) {
        if (progress < 0 || progress > 100) {
            throw new BusinessException(ErrorCode.TASK_PROGRESS_INVALID_400);
        }
        TaskInstanceEntity e = getById(id);
        TaskStatus status = statusOf(e);
        if (!status.isActive()) {
            throw invalidTransition(id, status, "progress update");
        }
        String summary = normalizeBlank(resultSummary);
        // Conditional UPDATE guarded on the active set: if the task reached a terminal state
        // between the read and the write, drop the stale progress. A plain updateById would
        // rewrite the whole row and resurrect a finished/cancelled task back into RUNNING.
        if (mapper.updateProgressIfActive(id, progress, summary, LocalDateTime.now()) == 0) {
            throw invalidTransition(id, statusOf(getById(id)), "progress update");
        }
        e.setProgress(progress);
        if (summary != null) {
            e.setResultSummary(summary);
        }
        return e;
    }

    @Override
    @Transactional
    public TaskInstanceEntity markSuccess(String id, String resultAssetId, String resultSummary) {
        TaskInstanceEntity e = getById(id);
        TaskStatus status = statusOf(e);
        if (!status.isActive()) {
            throw invalidTransition(id, status, "SUCCESS");
        }
        LocalDateTime now = LocalDateTime.now();
        String assetId = normalizeBlank(resultAssetId);
        String summary = normalizeBlank(resultSummary);
        // Conditional UPDATE guarded on the active set: a success that lost the race to a
        // concurrent cancel/timeout/fail must not overwrite that terminal state.
        if (mapper.succeedIfActive(id, now, assetId, summary) == 0) {
            throw invalidTransition(id, statusOf(getById(id)), "SUCCESS");
        }
        e.setStatus(TaskStatus.SUCCESS.name());
        e.setProgress(100);
        e.setFinishedAt(now);
        if (assetId != null) {
            e.setResultAssetId(assetId);
        }
        if (summary != null) {
            e.setResultSummary(summary);
        }
        e.setErrorCode(null);
        e.setErrorCategory(null);
        e.setErrorMessage(null);
        return e;
    }

    @Override
    @Transactional
    public TaskInstanceEntity markFailed(String id, String errorCode, String errorCategory, String errorMessage) {
        TaskInstanceEntity e = getById(id);
        TaskStatus status = statusOf(e);
        if (!status.isActive()) {
            throw invalidTransition(id, status, "FAILED");
        }
        LocalDateTime now = LocalDateTime.now();
        String code = StringUtils.hasText(errorCode) ? errorCode : "TASK_EXECUTION_FAILED";
        String category = TaskErrorCategory.normalize(errorCategory);
        String message = normalizeBlank(errorMessage);
        // Conditional UPDATE guarded on the active set: a failure must not overwrite a task
        // that was concurrently cancelled or already timed out.
        if (mapper.failIfActive(id, now, code, category, message) == 0) {
            throw invalidTransition(id, statusOf(getById(id)), "FAILED");
        }
        e.setStatus(TaskStatus.FAILED.name());
        e.setFinishedAt(now);
        e.setErrorCode(code);
        e.setErrorCategory(category);
        e.setErrorMessage(message);
        return e;
    }

    @Override
    @Transactional
    public int markExpiredTimeouts(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, MAX_TIMEOUT_BATCH));
        Page<TaskInstanceEntity> page = new Page<>(1, safeLimit);
        LambdaQueryWrapper<TaskInstanceEntity> w = Wrappers.<TaskInstanceEntity>lambdaQuery()
                .in(TaskInstanceEntity::getStatus,
                        TaskStatus.PENDING.name(), TaskStatus.RUNNING.name(), TaskStatus.RETRYING.name())
                .isNotNull(TaskInstanceEntity::getTimeoutAt)
                .le(TaskInstanceEntity::getTimeoutAt, LocalDateTime.now())
                .orderByAsc(TaskInstanceEntity::getTimeoutAt);
        List<TaskInstanceEntity> expired = mapper.selectPage(page, w).getRecords();
        for (TaskInstanceEntity e : expired) {
            e.setStatus(TaskStatus.TIMEOUT.name());
            e.setFinishedAt(LocalDateTime.now());
            e.setErrorCode("TASK_TIMEOUT");
            e.setErrorCategory(TaskErrorCategory.TIMEOUT.name());
            e.setErrorMessage("Task exceeded timeoutAt: " + e.getTimeoutAt());
            mapper.updateById(e);
        }
        return expired.size();
    }

    private static TaskStatus statusOf(TaskInstanceEntity e) {
        return TaskStatus.parse(e.getStatus());
    }

    private static BusinessException invalidTransition(String id, TaskStatus from, String to) {
        return new BusinessException(ErrorCode.TASK_STATUS_TRANSITION_409, id, from, to);
    }

    private static String normalizeBlank(String value) {
        return StringUtils.hasText(value) ? value : null;
    }
}
