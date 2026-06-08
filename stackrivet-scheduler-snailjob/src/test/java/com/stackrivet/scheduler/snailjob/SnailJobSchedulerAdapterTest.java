package com.stackrivet.scheduler.snailjob;

import com.stackrivet.task.scheduler.ScheduledJobContext;
import com.stackrivet.task.scheduler.ScheduledJobHandler;
import com.stackrivet.task.scheduler.ScheduledJobRegistry;
import com.stackrivet.task.scheduler.ScheduledJobResult;
import com.stackrivet.task.scheduler.SchedulerCapability;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("SnailJobSchedulerAdapter")
class SnailJobSchedulerAdapterTest {

    private final ScheduledJobRegistry registry = mock(ScheduledJobRegistry.class);
    private final SnailJobSchedulerAdapter adapter = new SnailJobSchedulerAdapter(registry);

    private static ScheduledJobContext context() {
        return ScheduledJobContext.standalone("job-1", "asset-cleanup");
    }

    @Test
    @DisplayName("identity · provider id is snailjob and advertises cron + manual trigger")
    void identity() {
        assertThat(adapter.providerId()).isEqualTo("snailjob");
        assertThat(adapter.capabilities())
                .contains(SchedulerCapability.CRON, SchedulerCapability.MANUAL_TRIGGER,
                        SchedulerCapability.RETRY, SchedulerCapability.MULTI_TENANT);
    }

    @Test
    @DisplayName("execute · delegates to the registered handler")
    void execute_delegatesToHandler() {
        ScheduledJobHandler handler = mock(ScheduledJobHandler.class);
        when(handler.execute(any())).thenReturn(ScheduledJobResult.success("cleaned"));
        when(registry.find("asset-cleanup")).thenReturn(Optional.of(handler));

        ScheduledJobResult result = adapter.execute("asset-cleanup", context());

        assertThat(result.success()).isTrue();
        assertThat(result.message()).isEqualTo("cleaned");
    }

    @Test
    @DisplayName("execute · unknown handler fails clearly")
    void execute_unknownHandler() {
        when(registry.find("ghost")).thenReturn(Optional.empty());

        ScheduledJobResult result = adapter.execute("ghost", context());

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("handler not found").contains("ghost");
    }

    @Test
    @DisplayName("execute · null context fails instead of throwing")
    void execute_nullContext() {
        ScheduledJobResult result = adapter.execute("asset-cleanup", null);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("must not be null");
    }

    @Test
    @DisplayName("execute · handler runtime exception is captured as a failure")
    void execute_handlerThrows() {
        ScheduledJobHandler handler = mock(ScheduledJobHandler.class);
        when(handler.execute(any())).thenThrow(new IllegalStateException("boom"));
        when(registry.find("asset-cleanup")).thenReturn(Optional.of(handler));

        ScheduledJobResult result = adapter.execute("asset-cleanup", context());

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("IllegalStateException").contains("boom");
    }
}
