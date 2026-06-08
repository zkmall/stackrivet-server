package com.stackrivet.scheduler.snailjob;

import com.aizuda.snailjob.client.job.core.executor.AbstractJobExecutor;
import com.stackrivet.task.scheduler.ScheduledJobRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.ObjectMapper;

/**
 * Wires the SnailJob adapter only when this optional module is on the classpath AND
 * {@code stackrivet.scheduler.snailjob.enabled=true}. Without the flag the beans are absent,
 * so the default StackRivet runtime is unaffected even if the jar is present.
 */
@AutoConfiguration
@ConditionalOnClass(AbstractJobExecutor.class)
@ConditionalOnProperty(prefix = "stackrivet.scheduler.snailjob", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(SnailJobSchedulerProperties.class)
public class SnailJobSchedulerAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public SnailJobSchedulerAdapter snailJobSchedulerAdapter(ScheduledJobRegistry registry) {
        return new SnailJobSchedulerAdapter(registry);
    }

    @Bean
    @ConditionalOnMissingBean
    public StackRivetSnailJobExecutor stackRivetSnailJobExecutor(SnailJobSchedulerAdapter adapter,
                                                                 ObjectMapper objectMapper) {
        return new StackRivetSnailJobExecutor(adapter, objectMapper);
    }
}
