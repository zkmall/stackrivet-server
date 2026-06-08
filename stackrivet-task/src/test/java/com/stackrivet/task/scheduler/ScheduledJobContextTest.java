package com.stackrivet.task.scheduler;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScheduledJobContextTest {

    @Test
    void copiesParametersDefensively() {
        Map<String, String> parameters = new HashMap<>();
        parameters.put("retentionDays", "30");

        ScheduledJobContext context = new ScheduledJobContext(
                "job-1",
                "asset-cleanup",
                "tenant-1",
                Instant.parse("2026-05-30T00:00:00Z"),
                parameters,
                0,
                1
        );
        parameters.put("retentionDays", "7");

        assertThat(context.parameters()).containsEntry("retentionDays", "30");
    }

    @Test
    void validatesShardRange() {
        assertThatThrownBy(() -> new ScheduledJobContext(
                "job-1",
                "asset-cleanup",
                null,
                Instant.now(),
                Map.of(),
                2,
                2
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("shardIndex");
    }
}
