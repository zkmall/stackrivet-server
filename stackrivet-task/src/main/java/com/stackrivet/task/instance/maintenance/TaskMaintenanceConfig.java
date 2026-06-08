package com.stackrivet.task.instance.maintenance;

import com.stackrivet.task.instance.mapper.TaskInstanceMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables Spring scheduling and registers the {@link TaskTimeoutSweeper}. Gated by
 * {@code stackrivet.task.timeout-sweep.enabled} (default on) so a deployment that drives
 * the sweep from an external scheduler can turn the in-process one off.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "stackrivet.task.timeout-sweep.enabled", havingValue = "true", matchIfMissing = true)
public class TaskMaintenanceConfig {

    @Bean
    public TaskTimeoutSweeper taskTimeoutSweeper(TaskInstanceMapper mapper) {
        return new TaskTimeoutSweeper(mapper);
    }
}
