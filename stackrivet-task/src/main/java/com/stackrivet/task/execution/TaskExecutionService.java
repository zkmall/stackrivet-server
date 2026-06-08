package com.stackrivet.task.execution;

import com.stackrivet.task.instance.entity.TaskInstanceEntity;

/**
 * Executes accepted task instances through the scheduler SPI.
 */
public interface TaskExecutionService {

    /**
     * Queue a task for asynchronous local execution under the supplied tenant.
     *
     * @return the task row after it has been synchronously marked RUNNING
     */
    TaskInstanceEntity enqueue(String taskId, String tenantId);
}
