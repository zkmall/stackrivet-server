package com.stackrivet.task.scheduler;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.List;

/**
 * Wires StackRivet's scheduler SPI without choosing a concrete external engine.
 */
@Configuration
public class SchedulerConfiguration {

    @Bean
    public ScheduledJobRegistry scheduledJobRegistry(List<ScheduledJobHandler> handlers) {
        return new DefaultScheduledJobRegistry(handlers);
    }

    /**
     * In-process adapter for the async-task "run now" path. Marked {@code @Primary} so optional
     * external adapters (e.g. stackrivet-scheduler-snailjob registers a second SchedulerAdapter)
     * never make this single-arg injection in DefaultTaskExecutionService ambiguous.
     */
    @Bean
    @Primary
    public SchedulerAdapter schedulerAdapter(ScheduledJobRegistry registry) {
        return new RegistrySchedulerAdapter(registry);
    }
}
