/**
 * Optional SnailJob 2.0 scheduler adapter (ADR-0006 M2).
 * <p>
 * This module bridges SnailJob's client callback model onto StackRivet's
 * framework-neutral {@link com.stackrivet.task.scheduler.SchedulerAdapter} /
 * {@link com.stackrivet.task.scheduler.ScheduledJobRegistry} contracts, so business
 * modules keep depending only on StackRivet interfaces and never import SnailJob types.
 * <p>
 * It is NOT wired into the default runtime: {@code stackrivet-app} does not depend on this
 * module, and the auto-configuration only activates when {@code stackrivet.scheduler.snailjob.enabled=true}.
 */
package com.stackrivet.scheduler.snailjob;
