package com.stackrivet.task.scheduler;

import java.util.Optional;
import java.util.Set;

/**
 * Registry of framework-neutral scheduled job handlers.
 */
public interface ScheduledJobRegistry {

    void register(ScheduledJobHandler handler);

    Optional<ScheduledJobHandler> find(String handlerName);

    Set<String> handlerNames();
}
