package com.stackrivet.task.scheduler;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultScheduledJobRegistryTest {

    @Test
    void registersAndFindsHandlerByName() {
        DefaultScheduledJobRegistry registry = new DefaultScheduledJobRegistry();
        ScheduledJobHandler handler = handler("asset-cleanup");

        registry.register(handler);

        assertThat(registry.find("asset-cleanup")).containsSame(handler);
        assertThat(registry.handlerNames()).containsExactly("asset-cleanup");
    }

    @Test
    void rejectsDuplicateHandlerNames() {
        DefaultScheduledJobRegistry registry = new DefaultScheduledJobRegistry();
        registry.register(handler("asset-cleanup"));

        assertThatThrownBy(() -> registry.register(handler("asset-cleanup")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("duplicate scheduled job handler");
    }

    private static ScheduledJobHandler handler(String name) {
        return new ScheduledJobHandler() {
            @Override
            public String handlerName() {
                return name;
            }

            @Override
            public ScheduledJobResult execute(ScheduledJobContext context) {
                return ScheduledJobResult.success("ok");
            }
        };
    }
}
