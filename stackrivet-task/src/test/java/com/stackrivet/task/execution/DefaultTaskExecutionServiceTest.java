package com.stackrivet.task.execution;

import tools.jackson.databind.ObjectMapper;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.task.execution.impl.DefaultTaskExecutionService;
import com.stackrivet.task.instance.TaskErrorCategory;
import com.stackrivet.task.instance.TaskStatus;
import com.stackrivet.task.instance.entity.TaskInstanceEntity;
import com.stackrivet.task.instance.service.TaskInstanceService;
import com.stackrivet.task.scheduler.ScheduledJobContext;
import com.stackrivet.task.scheduler.ScheduledJobResult;
import com.stackrivet.task.scheduler.SchedulerAdapter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.concurrent.RejectedExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("DefaultTaskExecutionService")
class DefaultTaskExecutionServiceTest {

    private final TaskInstanceService taskService = mock(TaskInstanceService.class);
    private final SchedulerAdapter schedulerAdapter = mock(SchedulerAdapter.class);
    private final DefaultTaskExecutionService service = new DefaultTaskExecutionService(
            taskService, schedulerAdapter, new ObjectMapper(), Runnable::run);

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("enqueue · marks running, dispatches handler, and records success")
    void enqueue_success() {
        TaskInstanceEntity row = row("{\"batchSize\":100,\"filters\":{\"region\":\"ap-southeast-1\"}}");
        when(taskService.tryStart("K1")).thenReturn(java.util.Optional.of(row));
        when(schedulerAdapter.execute(eq("report-export"), any()))
                .thenReturn(ScheduledJobResult.success("done"));

        service.enqueue("K1", "tenant-default");

        ArgumentCaptor<ScheduledJobContext> context = ArgumentCaptor.forClass(ScheduledJobContext.class);
        verify(schedulerAdapter).execute(eq("report-export"), context.capture());
        assertThat(context.getValue().tenantId()).isEqualTo("tenant-default");
        assertThat(context.getValue().parameters())
                .containsEntry("batchSize", "100")
                .containsEntry("filters", "{\"region\":\"ap-southeast-1\"}");
        verify(taskService).updateProgress("K1", 10, "Dispatching task handler: report-export");
        verify(taskService).markSuccess("K1", null, "done");
        assertThat(TenantContext.get()).isNull();
    }

    @Test
    @DisplayName("enqueue · handler failure becomes task failure")
    void enqueue_handlerFailure() {
        TaskInstanceEntity row = row("{}");
        when(taskService.tryStart("K1")).thenReturn(java.util.Optional.of(row));
        when(schedulerAdapter.execute(eq("report-export"), any()))
                .thenReturn(ScheduledJobResult.failure("handler failed"));

        service.enqueue("K1", "tenant-default");

        verify(taskService).markFailed("K1", "TASK_HANDLER_FAILED",
                TaskErrorCategory.UNKNOWN.name(), "handler failed");
    }

    @Test
    @DisplayName("enqueue · invalid payload is categorized as validation failure")
    void enqueue_invalidPayload() {
        TaskInstanceEntity row = row("[]");
        when(taskService.tryStart("K1")).thenReturn(java.util.Optional.of(row));

        service.enqueue("K1", "tenant-default");

        verify(taskService).markFailed("K1", "TASK_PAYLOAD_INVALID",
                TaskErrorCategory.VALIDATION.name(), "Task payload must be a JSON object");
    }

    @Test
    @DisplayName("enqueue · executor rejection marks failure under the same tenant")
    void enqueue_executorRejected() {
        TaskInstanceEntity row = row("{}");
        when(taskService.tryStart("K1")).thenReturn(java.util.Optional.of(row));
        when(taskService.markFailed("K1", "TASK_EXECUTOR_REJECTED",
                TaskErrorCategory.UNKNOWN.name(), "pool full")).thenAnswer(invocation -> {
                    assertThat(TenantContext.get()).isEqualTo("tenant-default");
                    return row;
                });
        DefaultTaskExecutionService rejectingService = new DefaultTaskExecutionService(
                taskService,
                schedulerAdapter,
                new ObjectMapper(),
                task -> {
                    throw new RejectedExecutionException("pool full");
                });

        assertThatThrownBy(() -> rejectingService.enqueue("K1", "tenant-default"))
                .isInstanceOf(RejectedExecutionException.class)
                .hasMessage("pool full");

        verify(taskService).markFailed("K1", "TASK_EXECUTOR_REJECTED",
                TaskErrorCategory.UNKNOWN.name(), "pool full");
        assertThat(TenantContext.get()).isNull();
    }

    @Test
    @DisplayName("enqueue · tryStart finds it already RUNNING → no second execution")
    void enqueue_alreadyRunning_noDuplicate() {
        TaskInstanceEntity running = row("{}");
        running.setStatus(TaskStatus.RUNNING.name());
        when(taskService.tryStart("K1")).thenReturn(java.util.Optional.empty());
        when(taskService.getById("K1")).thenReturn(running);

        TaskInstanceEntity result = service.enqueue("K1", "tenant-default");

        assertThat(result).isSameAs(running);
        verify(schedulerAdapter, org.mockito.Mockito.never()).execute(any(), any());
    }

    private static TaskInstanceEntity row(String payload) {
        TaskInstanceEntity row = new TaskInstanceEntity();
        row.setId("K1");
        row.setTenantId("tenant-default");
        row.setTaskType("report-export");
        row.setTitle("Report Export");
        row.setPayload(payload);
        row.setStatus(TaskStatus.PENDING.name());
        row.setProgress(0);
        row.setRetryCount(0);
        row.setMaxRetries(1);
        row.setCancelRequested(false);
        return row;
    }
}
