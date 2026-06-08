package com.stackrivet.task.instance.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stackrivet.common.exception.BusinessException;
import com.stackrivet.common.id.IdGenerator;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.task.instance.TaskErrorCategory;
import com.stackrivet.task.instance.TaskStatus;
import com.stackrivet.task.instance.dto.TaskRetryRequest;
import com.stackrivet.task.instance.dto.TaskSubmitRequest;
import com.stackrivet.task.instance.entity.TaskInstanceEntity;
import com.stackrivet.task.instance.mapper.TaskInstanceMapper;
import com.stackrivet.task.instance.service.impl.TaskInstanceServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("TaskInstanceServiceImpl · state machine")
class TaskInstanceServiceImplTest {

    private TaskInstanceMapper mapper;
    private IdGenerator idGenerator;
    private TaskInstanceServiceImpl service;

    @BeforeEach
    void setUp() {
        mapper = mock(TaskInstanceMapper.class);
        idGenerator = mock(IdGenerator.class);
        service = new TaskInstanceServiceImpl(mapper, idGenerator);
        TenantContext.set("tenant-default");
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("submit · inserts pending row with tenant, defaults, timeout, and K-prefix id")
    void submit_insertsPendingRow() {
        when(idGenerator.newId("K")).thenReturn("K1");

        service.submit(new TaskSubmitRequest(
                "report-export", null, "order-1", null, "{\"id\":1}", 2, 60));

        ArgumentCaptor<TaskInstanceEntity> captor = ArgumentCaptor.forClass(TaskInstanceEntity.class);
        verify(mapper).insert(captor.capture());
        TaskInstanceEntity inserted = captor.getValue();
        assertThat(inserted.getId()).isEqualTo("K1");
        assertThat(inserted.getTenantId()).isEqualTo("tenant-default");
        assertThat(inserted.getTaskType()).isEqualTo("report-export");
        assertThat(inserted.getTitle()).isEqualTo("report-export");
        assertThat(inserted.getBizKey()).isEqualTo("order-1");
        assertThat(inserted.getPayload()).isEqualTo("{\"id\":1}");
        assertThat(inserted.getStatus()).isEqualTo(TaskStatus.PENDING.name());
        assertThat(inserted.getProgress()).isZero();
        assertThat(inserted.getRetryCount()).isZero();
        assertThat(inserted.getMaxRetries()).isEqualTo(2);
        assertThat(inserted.getCancelRequested()).isFalse();
        assertThat(inserted.getTimeoutAt()).isAfter(LocalDateTime.now().plusSeconds(30));
    }

    @Test
    @DisplayName("submit · idempotency key returns existing row instead of inserting")
    void submit_idempotencyReturnsExisting() {
        TaskInstanceEntity existing = row("K1", TaskStatus.PENDING);
        when(mapper.selectOne(any())).thenReturn(existing);

        TaskInstanceEntity result = service.submit(new TaskSubmitRequest(
                "report-export", "Report", null, "idem-1", null, null, null));

        assertThat(result).isSameAs(existing);
        verify(mapper, never()).insert(any(TaskInstanceEntity.class));
    }

    @Test
    @DisplayName("cancel · running task becomes cancelled (conditional update) and records finish time")
    void cancel_runningTask() {
        TaskInstanceEntity row = row("K1", TaskStatus.RUNNING);
        when(mapper.selectById("K1")).thenReturn(row);
        when(mapper.cancelIfActive(eq("K1"), any())).thenReturn(1); // won the conditional cancel

        service.requestCancel("K1");

        assertThat(row.getCancelRequested()).isTrue();
        assertThat(row.getStatus()).isEqualTo(TaskStatus.CANCELLED.name());
        assertThat(row.getFinishedAt()).isNotNull();
        verify(mapper).cancelIfActive(eq("K1"), any());
        verify(mapper, never()).updateById(any(TaskInstanceEntity.class));
    }

    @Test
    @DisplayName("cancel · lost the race to a concurrent SUCCESS → 409, success is not overwritten")
    void cancel_lostRaceToTerminal() {
        TaskInstanceEntity running = row("K1", TaskStatus.RUNNING);
        TaskInstanceEntity succeeded = row("K1", TaskStatus.SUCCESS);
        when(mapper.selectById("K1")).thenReturn(running, succeeded);
        when(mapper.cancelIfActive(eq("K1"), any())).thenReturn(0); // a concurrent terminal write already won

        assertThatThrownBy(() -> service.requestCancel("K1"))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("TASK_STATUS_TRANSITION_409");
    }

    @Test
    @DisplayName("cancel · concurrent cancel won the race → idempotent CANCELLED, no throw")
    void cancel_lostRaceToAnotherCancel() {
        TaskInstanceEntity running = row("K1", TaskStatus.RUNNING);
        TaskInstanceEntity cancelled = row("K1", TaskStatus.CANCELLED);
        when(mapper.selectById("K1")).thenReturn(running, cancelled);
        when(mapper.cancelIfActive(eq("K1"), any())).thenReturn(0);

        TaskInstanceEntity result = service.requestCancel("K1");

        assertThat(result.getStatus()).isEqualTo(TaskStatus.CANCELLED.name());
    }

    @Test
    @DisplayName("success · active task → SUCCESS via conditional update, no full-row updateById")
    void markSuccess_activeTask() {
        TaskInstanceEntity row = row("K1", TaskStatus.RUNNING);
        when(mapper.selectById("K1")).thenReturn(row);
        when(mapper.succeedIfActive(eq("K1"), any(), any(), any())).thenReturn(1);

        TaskInstanceEntity result = service.markSuccess("K1", "A1", "done");

        assertThat(result.getStatus()).isEqualTo(TaskStatus.SUCCESS.name());
        assertThat(result.getProgress()).isEqualTo(100);
        assertThat(result.getResultAssetId()).isEqualTo("A1");
        assertThat(result.getResultSummary()).isEqualTo("done");
        verify(mapper, never()).updateById(any(TaskInstanceEntity.class));
    }

    @Test
    @DisplayName("success · lost the race to a concurrent cancel → 409, cancel stands")
    void markSuccess_lostRaceToCancel() {
        TaskInstanceEntity running = row("K1", TaskStatus.RUNNING);
        TaskInstanceEntity cancelled = row("K1", TaskStatus.CANCELLED);
        when(mapper.selectById("K1")).thenReturn(running, cancelled);
        when(mapper.succeedIfActive(eq("K1"), any(), any(), any())).thenReturn(0);

        assertThatThrownBy(() -> service.markSuccess("K1", null, "done"))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("TASK_STATUS_TRANSITION_409");
    }

    @Test
    @DisplayName("failed · lost the race to a concurrent timeout → 409, timeout stands")
    void markFailed_lostRaceToTimeout() {
        TaskInstanceEntity running = row("K1", TaskStatus.RUNNING);
        TaskInstanceEntity timedOut = row("K1", TaskStatus.TIMEOUT);
        when(mapper.selectById("K1")).thenReturn(running, timedOut);
        when(mapper.failIfActive(eq("K1"), any(), any(), any(), any())).thenReturn(0);

        assertThatThrownBy(() -> service.markFailed("K1", "X", "UNKNOWN", "boom"))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("TASK_STATUS_TRANSITION_409");
    }

    @Test
    @DisplayName("progress · lost the race (task finished first) → 409, no resurrection")
    void updateProgress_lostRaceToTerminal() {
        TaskInstanceEntity running = row("K1", TaskStatus.RUNNING);
        TaskInstanceEntity cancelled = row("K1", TaskStatus.CANCELLED);
        when(mapper.selectById("K1")).thenReturn(running, cancelled);
        when(mapper.updateProgressIfActive(eq("K1"), eq(50), any(), any())).thenReturn(0);

        assertThatThrownBy(() -> service.updateProgress("K1", 50, "half"))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("TASK_STATUS_TRANSITION_409");
        verify(mapper, never()).updateById(any(TaskInstanceEntity.class));
    }

    @Test
    @DisplayName("tryStart · PENDING + conditional update wins → present, RUNNING")
    void tryStart_pendingWins() {
        TaskInstanceEntity row = row("K1", TaskStatus.PENDING);
        row.setCancelRequested(false);
        when(mapper.selectById("K1")).thenReturn(row);
        when(mapper.startIfStartable(eq("K1"), any())).thenReturn(1); // conditional update affected 1 row

        var started = service.tryStart("K1");

        assertThat(started).isPresent();
        assertThat(started.get().getStatus()).isEqualTo(TaskStatus.RUNNING.name());
    }

    @Test
    @DisplayName("tryStart · already RUNNING → empty, no conditional update")
    void tryStart_alreadyRunning() {
        TaskInstanceEntity row = row("K1", TaskStatus.RUNNING);
        when(mapper.selectById("K1")).thenReturn(row);

        assertThat(service.tryStart("K1")).isEmpty();
        verify(mapper, never()).startIfStartable(any(), any());
    }

    @Test
    @DisplayName("tryStart · lost the race (conditional update affected 0 rows) → empty")
    void tryStart_lostRace() {
        TaskInstanceEntity row = row("K1", TaskStatus.PENDING);
        row.setCancelRequested(false);
        when(mapper.selectById("K1")).thenReturn(row);
        when(mapper.startIfStartable(eq("K1"), any())).thenReturn(0); // a concurrent starter already won

        assertThat(service.tryStart("K1")).isEmpty();
    }

    @Test
    @DisplayName("retry · failed task increments count, clears error, and records reason")
    void retry_failedTask() {
        TaskInstanceEntity row = row("K1", TaskStatus.FAILED);
        row.setRetryCount(0);
        row.setMaxRetries(2);
        row.setErrorCode("REMOTE_500");
        row.setErrorCategory(TaskErrorCategory.REMOTE.name());
        row.setErrorMessage("upstream failed");
        when(mapper.selectById("K1")).thenReturn(row);

        service.retry("K1", new TaskRetryRequest("operator requested", 120));

        assertThat(row.getRetryCount()).isEqualTo(1);
        assertThat(row.getStatus()).isEqualTo(TaskStatus.RETRYING.name());
        assertThat(row.getProgress()).isZero();
        assertThat(row.getCancelRequested()).isFalse();
        assertThat(row.getStartedAt()).isNull();
        assertThat(row.getFinishedAt()).isNull();
        assertThat(row.getErrorCode()).isNull();
        assertThat(row.getErrorCategory()).isNull();
        assertThat(row.getErrorMessage()).isNull();
        assertThat(row.getResultSummary()).isEqualTo("Retry requested: operator requested");
        assertThat(row.getTimeoutAt()).isAfter(LocalDateTime.now().plusSeconds(60));
        verify(mapper).updateById(row);
    }

    @Test
    @DisplayName("retry · over maxRetries throws 409 and does not update")
    void retry_limitReachedThrows() {
        TaskInstanceEntity row = row("K1", TaskStatus.TIMEOUT);
        row.setRetryCount(2);
        row.setMaxRetries(2);
        when(mapper.selectById("K1")).thenReturn(row);

        assertThatThrownBy(() -> service.retry("K1", null))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("TASK_RETRY_LIMIT_409");
        verify(mapper, never()).updateById(any(TaskInstanceEntity.class));
    }

    @Test
    @DisplayName("requireRunnable · terminal task is rejected before enqueue")
    void requireRunnable_terminalTaskThrows() {
        TaskInstanceEntity row = row("K1", TaskStatus.SUCCESS);
        when(mapper.selectById("K1")).thenReturn(row);

        assertThatThrownBy(() -> service.requireRunnable("K1"))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("TASK_STATUS_TRANSITION_409");
    }

    @Test
    @DisplayName("progress · value outside 0..100 is rejected before touching mapper")
    void progress_invalidRangeThrows() {
        assertThatThrownBy(() -> service.updateProgress("K1", 101, "too far"))
                .isInstanceOf(BusinessException.class)
                .extracting("code").isEqualTo("TASK_PROGRESS_INVALID_400");
        verify(mapper, never()).selectById("K1");
    }

    @Test
    @DisplayName("timeout sweep · marks active expired rows as TIMEOUT")
    void markExpiredTimeouts_updatesRows() {
        TaskInstanceEntity row = row("K1", TaskStatus.RUNNING);
        row.setTimeoutAt(LocalDateTime.now().minusSeconds(1));
        Page<TaskInstanceEntity> page = new Page<>(1, 1);
        page.setRecords(List.of(row));
        when(mapper.selectPage(any(), any())).thenReturn(page);

        int count = service.markExpiredTimeouts(10);

        assertThat(count).isEqualTo(1);
        assertThat(row.getStatus()).isEqualTo(TaskStatus.TIMEOUT.name());
        assertThat(row.getErrorCode()).isEqualTo("TASK_TIMEOUT");
        assertThat(row.getErrorCategory()).isEqualTo(TaskErrorCategory.TIMEOUT.name());
        verify(mapper).updateById(row);
    }

    private static TaskInstanceEntity row(String id, TaskStatus status) {
        TaskInstanceEntity row = new TaskInstanceEntity();
        row.setId(id);
        row.setTenantId("tenant-default");
        row.setTaskType("report-export");
        row.setTitle("Report Export");
        row.setStatus(status.name());
        row.setProgress(status == TaskStatus.SUCCESS ? 100 : 0);
        row.setRetryCount(0);
        row.setMaxRetries(0);
        row.setCancelRequested(false);
        return row;
    }
}
