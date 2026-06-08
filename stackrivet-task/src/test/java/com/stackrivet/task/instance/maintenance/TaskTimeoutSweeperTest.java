package com.stackrivet.task.instance.maintenance;

import com.stackrivet.task.instance.mapper.TaskInstanceMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("TaskTimeoutSweeper")
class TaskTimeoutSweeperTest {

    private final TaskInstanceMapper mapper = mock(TaskInstanceMapper.class);
    private final TaskTimeoutSweeper sweeper = new TaskTimeoutSweeper(mapper);

    @Test
    @DisplayName("sweep · a single short batch drains the backlog in one round")
    void sweep_singleBatch() {
        when(mapper.markExpiredBatchAcrossTenants(any(), eq(TaskTimeoutSweeper.BATCH_SIZE))).thenReturn(3);
        sweeper.sweep();
        verify(mapper, times(1)).markExpiredBatchAcrossTenants(any(), eq(TaskTimeoutSweeper.BATCH_SIZE));
    }

    @Test
    @DisplayName("sweep · keeps batching while a batch comes back full, stops when it comes back short")
    void sweep_drainsMultipleBatches() {
        // full batch (more remain) → full batch → short batch (drained): 3 rounds
        when(mapper.markExpiredBatchAcrossTenants(any(), eq(TaskTimeoutSweeper.BATCH_SIZE)))
                .thenReturn(TaskTimeoutSweeper.BATCH_SIZE, TaskTimeoutSweeper.BATCH_SIZE, 17);
        sweeper.sweep();
        verify(mapper, times(3)).markExpiredBatchAcrossTenants(any(), eq(TaskTimeoutSweeper.BATCH_SIZE));
    }

    @Test
    @DisplayName("sweep · a permanently full backlog stops at the per-tick cap (no infinite loop)")
    void sweep_respectsPerTickCap() {
        when(mapper.markExpiredBatchAcrossTenants(any(), eq(TaskTimeoutSweeper.BATCH_SIZE)))
                .thenReturn(TaskTimeoutSweeper.BATCH_SIZE); // always full
        sweeper.sweep();
        verify(mapper, times(TaskTimeoutSweeper.MAX_BATCHES_PER_TICK))
                .markExpiredBatchAcrossTenants(any(), eq(TaskTimeoutSweeper.BATCH_SIZE));
    }

    @Test
    @DisplayName("sweep · a mapper failure is swallowed (never crashes the scheduler thread)")
    void sweep_swallowsFailure() {
        when(mapper.markExpiredBatchAcrossTenants(any(), eq(TaskTimeoutSweeper.BATCH_SIZE)))
                .thenThrow(new RuntimeException("db down"));
        assertThatCode(sweeper::sweep).doesNotThrowAnyException();
    }
}
