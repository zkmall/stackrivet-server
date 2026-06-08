package com.stackrivet.task.scheduler;

/**
 * Capabilities exposed by a scheduler adapter.
 */
public enum SchedulerCapability {

    CRON,
    MANUAL_TRIGGER,
    PAUSE_RESUME,
    CLUSTER_SINGLETON,
    SHARDING,
    RETRY,
    ALERTING,
    AUDIT_LOG,
    DAG,
    MAP_REDUCE,
    SECOND_LEVEL,
    MULTI_TENANT
}
