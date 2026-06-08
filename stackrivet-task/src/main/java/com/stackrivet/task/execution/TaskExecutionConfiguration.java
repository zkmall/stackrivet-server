package com.stackrivet.task.execution;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Local task execution pool. External engines can still dispatch through the
 * same {@link TaskExecutionService} contract when enabled.
 */
@Configuration
public class TaskExecutionConfiguration {

    @Bean(name = "stackRivetTaskExecutor")
    public ThreadPoolTaskExecutor stackRivetTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("sr-task-");
        executor.setAwaitTerminationSeconds(20);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        return executor;
    }
}
