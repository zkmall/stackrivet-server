package com.stackrivet.scheduler.snailjob;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * StackRivet-side toggle for the SnailJob adapter. SnailJob's own client settings
 * (server host, namespace, group, token) use the {@code snail-job.*} prefix from its starter.
 */
@ConfigurationProperties(prefix = "stackrivet.scheduler.snailjob")
public class SnailJobSchedulerProperties {

    /**
     * When false (default) the adapter beans are not registered, even if this module
     * is on the classpath. Set true in deployments that opt into SnailJob.
     */
    private boolean enabled = false;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
