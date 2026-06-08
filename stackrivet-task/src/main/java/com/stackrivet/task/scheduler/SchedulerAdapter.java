package com.stackrivet.task.scheduler;

import java.util.Set;

/**
 * Boundary implemented by optional scheduler integrations.
 */
public interface SchedulerAdapter {

    String providerId();

    Set<SchedulerCapability> capabilities();

    ScheduledJobResult execute(String handlerName, ScheduledJobContext context);
}
