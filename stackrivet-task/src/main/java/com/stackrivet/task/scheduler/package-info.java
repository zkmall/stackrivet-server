/**
 * Framework-neutral scheduled task contracts.
 * <p>
 * StackRivet keeps these contracts free of scheduler framework dependencies.
 * Optional adapters may bridge PowerJob, SnailJob, ElasticJob, or customer-owned
 * external schedulers without leaking their APIs into business modules.
 */
package com.stackrivet.task.scheduler;
