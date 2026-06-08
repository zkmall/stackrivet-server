package com.stackrivet.task.execution.impl;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.task.execution.TaskExecutionService;
import com.stackrivet.task.instance.TaskErrorCategory;
import com.stackrivet.task.instance.entity.TaskInstanceEntity;
import com.stackrivet.task.instance.service.TaskInstanceService;
import com.stackrivet.task.scheduler.ScheduledJobContext;
import com.stackrivet.task.scheduler.ScheduledJobResult;
import com.stackrivet.task.scheduler.SchedulerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Optional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Runs task instances through the in-process scheduler adapter.
 */
@Service
public class DefaultTaskExecutionService implements TaskExecutionService {

    private static final Logger log = LoggerFactory.getLogger(DefaultTaskExecutionService.class);

    private final TaskInstanceService taskService;
    private final SchedulerAdapter schedulerAdapter;
    private final ObjectMapper objectMapper;
    private final TaskExecutor taskExecutor;

    public DefaultTaskExecutionService(TaskInstanceService taskService,
                                       SchedulerAdapter schedulerAdapter,
                                       ObjectMapper objectMapper,
                                       @Qualifier("stackRivetTaskExecutor") TaskExecutor taskExecutor) {
        this.taskService = taskService;
        this.schedulerAdapter = schedulerAdapter;
        this.objectMapper = objectMapper;
        this.taskExecutor = taskExecutor;
    }

    @Override
    public TaskInstanceEntity enqueue(String taskId, String tenantId) {
        if (!StringUtils.hasText(taskId)) {
            throw new IllegalArgumentException("taskId must not be blank");
        }
        if (!StringUtils.hasText(tenantId)) {
            throw new IllegalArgumentException("tenantId must not be blank");
        }
        // Dedup: atomically try to transition PENDING/RETRYING -> RUNNING. If empty, the task
        // was already RUNNING (or a concurrent run won the start), so we return its current
        // state WITHOUT launching a second execution — race-free, since the conditional UPDATE
        // in tryStart lets exactly one caller win.
        Optional<TaskInstanceEntity> started = tryStartUnderTenant(taskId, tenantId);
        if (started.isEmpty()) {
            return getUnderTenant(taskId, tenantId);
        }
        TaskInstanceEntity running = started.get();
        try {
            taskExecutor.execute(() -> execute(running, tenantId));
        } catch (RuntimeException ex) {
            markFailedSafelyUnderTenant(taskId, tenantId, "TASK_EXECUTOR_REJECTED",
                    TaskErrorCategory.UNKNOWN.name(), ex.getMessage());
            throw ex;
        }
        return running;
    }

    private Optional<TaskInstanceEntity> tryStartUnderTenant(String taskId, String tenantId) {
        String previousTenantId = TenantContext.get();
        TenantContext.set(tenantId);
        try {
            return taskService.tryStart(taskId);
        } finally {
            restoreTenant(previousTenantId);
        }
    }

    private TaskInstanceEntity getUnderTenant(String taskId, String tenantId) {
        String previousTenantId = TenantContext.get();
        TenantContext.set(tenantId);
        try {
            return taskService.getById(taskId);
        } finally {
            restoreTenant(previousTenantId);
        }
    }

    private void execute(TaskInstanceEntity task, String tenantId) {
        String previousTenantId = TenantContext.get();
        TenantContext.set(tenantId);
        String taskId = task.getId();
        try {
            Map<String, String> parameters = parsePayload(task.getPayload());
            taskService.updateProgress(taskId, 10, "Dispatching task handler: " + task.getTaskType());

            ScheduledJobContext context = new ScheduledJobContext(
                    task.getId(), task.getTaskType(), task.getTenantId(), Instant.now(), parameters, 0, 1);
            ScheduledJobResult result = schedulerAdapter.execute(task.getTaskType(), context);
            if (result.success()) {
                taskService.markSuccess(taskId, result.attributes().get("resultAssetId"), successSummary(result));
            } else {
                taskService.markFailed(taskId, "TASK_HANDLER_FAILED",
                        TaskErrorCategory.UNKNOWN.name(), result.message());
            }
        } catch (PayloadException ex) {
            markFailedSafely(taskId, "TASK_PAYLOAD_INVALID",
                    TaskErrorCategory.VALIDATION.name(), ex.getMessage());
        } catch (RuntimeException ex) {
            markFailedSafely(taskId, "TASK_EXECUTION_ERROR",
                    TaskErrorCategory.UNKNOWN.name(), ex.getMessage());
        } finally {
            restoreTenant(previousTenantId);
        }
    }

    private Map<String, String> parsePayload(String payload) {
        if (!StringUtils.hasText(payload)) {
            return Map.of();
        }
        try {
            JsonNode root = objectMapper.readTree(payload);
            if (!root.isObject()) {
                throw new PayloadException("Task payload must be a JSON object");
            }
            Map<String, String> parameters = new LinkedHashMap<>();
            root.properties().forEach(field -> {
                JsonNode value = field.getValue();
                if (value == null || value.isNull()) {
                    return;
                }
                parameters.put(field.getKey(), value.isValueNode()
                        ? value.asText()
                        : writeJson(value));
            });
            return parameters;
        } catch (JacksonException ex) {
            throw new PayloadException("Task payload must be valid JSON", ex);
        }
    }

    private String writeJson(JsonNode value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new PayloadException("Task payload contains an unsupported JSON value", ex);
        }
    }

    private static String successSummary(ScheduledJobResult result) {
        return StringUtils.hasText(result.message()) ? result.message() : "Task finished";
    }

    private void markFailedSafely(String taskId, String errorCode, String errorCategory, String message) {
        try {
            taskService.markFailed(taskId, errorCode, errorCategory, message);
        } catch (RuntimeException failure) {
            log.warn("Could not mark task {} as failed after execution error", taskId, failure);
        }
    }

    private void markFailedSafelyUnderTenant(String taskId,
                                             String tenantId,
                                             String errorCode,
                                             String errorCategory,
                                             String message) {
        String previousTenantId = TenantContext.get();
        TenantContext.set(tenantId);
        try {
            markFailedSafely(taskId, errorCode, errorCategory, message);
        } finally {
            restoreTenant(previousTenantId);
        }
    }

    private static void restoreTenant(String previousTenantId) {
        if (StringUtils.hasText(previousTenantId)) {
            TenantContext.set(previousTenantId);
        } else {
            TenantContext.clear();
        }
    }

    private static final class PayloadException extends RuntimeException {

        private PayloadException(String message) {
            super(message);
        }

        private PayloadException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
