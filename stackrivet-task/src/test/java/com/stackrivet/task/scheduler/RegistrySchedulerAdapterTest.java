package com.stackrivet.task.scheduler;

import com.stackrivet.common.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RegistrySchedulerAdapter · handler dispatch and tenant boundary")
class RegistrySchedulerAdapterTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("execute · sets context tenant while handler runs and restores previous tenant")
    void execute_setsAndRestoresTenant() {
        AtomicReference<String> observedTenant = new AtomicReference<>();
        ScheduledJobHandler handler = new ScheduledJobHandler() {
            @Override
            public String handlerName() {
                return "asset-cleanup";
            }

            @Override
            public ScheduledJobResult execute(ScheduledJobContext context) {
                observedTenant.set(TenantContext.required());
                return ScheduledJobResult.success("ok");
            }
        };
        RegistrySchedulerAdapter adapter = new RegistrySchedulerAdapter(new DefaultScheduledJobRegistry(java.util.List.of(handler)));
        TenantContext.set("tenant-before");

        ScheduledJobResult result = adapter.execute("asset-cleanup", context("tenant-job"));

        assertThat(result.success()).isTrue();
        assertThat(observedTenant).hasValue("tenant-job");
        assertThat(TenantContext.get()).isEqualTo("tenant-before");
    }

    @Test
    @DisplayName("execute · clears context tenant after run when no previous tenant existed")
    void execute_clearsTenantWhenNoPreviousTenant() {
        AtomicReference<String> observedTenant = new AtomicReference<>();
        ScheduledJobHandler handler = new ScheduledJobHandler() {
            @Override
            public String handlerName() {
                return "webhook-retry";
            }

            @Override
            public ScheduledJobResult execute(ScheduledJobContext context) {
                observedTenant.set(TenantContext.required());
                return ScheduledJobResult.success("ok");
            }
        };
        RegistrySchedulerAdapter adapter = new RegistrySchedulerAdapter(new DefaultScheduledJobRegistry(java.util.List.of(handler)));

        ScheduledJobResult result = adapter.execute("webhook-retry", context("tenant-job"));

        assertThat(result.success()).isTrue();
        assertThat(observedTenant).hasValue("tenant-job");
        assertThat(TenantContext.get()).isNull();
    }

    @Test
    @DisplayName("execute · missing handler returns failure instead of throwing")
    void execute_missingHandlerReturnsFailure() {
        RegistrySchedulerAdapter adapter = new RegistrySchedulerAdapter(new DefaultScheduledJobRegistry());

        ScheduledJobResult result = adapter.execute("missing", context("tenant-job"));

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("not found");
    }

    @Test
    @DisplayName("execute · handler exception becomes failure result")
    void execute_handlerExceptionReturnsFailure() {
        ScheduledJobHandler handler = new ScheduledJobHandler() {
            @Override
            public String handlerName() {
                return "broken";
            }

            @Override
            public ScheduledJobResult execute(ScheduledJobContext context) {
                throw new IllegalStateException("boom");
            }
        };
        RegistrySchedulerAdapter adapter = new RegistrySchedulerAdapter(new DefaultScheduledJobRegistry(java.util.List.of(handler)));

        ScheduledJobResult result = adapter.execute("broken", context("tenant-job"));

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("IllegalStateException").contains("boom");
        assertThat(TenantContext.get()).isNull();
    }

    private static ScheduledJobContext context(String tenantId) {
        return new ScheduledJobContext(
                "job-1",
                "asset-cleanup",
                tenantId,
                Instant.parse("2026-05-30T00:00:00Z"),
                Map.of(),
                0,
                1
        );
    }
}
