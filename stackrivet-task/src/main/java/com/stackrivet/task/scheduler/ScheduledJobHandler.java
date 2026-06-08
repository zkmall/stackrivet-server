package com.stackrivet.task.scheduler;

/**
 * Business job contract owned by StackRivet modules.
 * <p>
 * External frameworks adapt to this interface instead of leaking their
 * annotations or callback models into domain services.
 */
public interface ScheduledJobHandler {

    String handlerName();

    ScheduledJobResult execute(ScheduledJobContext context);
}
