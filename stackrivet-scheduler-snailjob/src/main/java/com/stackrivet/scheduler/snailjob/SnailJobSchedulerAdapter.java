package com.stackrivet.scheduler.snailjob;

import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.task.scheduler.ScheduledJobContext;
import com.stackrivet.task.scheduler.ScheduledJobHandler;
import com.stackrivet.task.scheduler.ScheduledJobRegistry;
import com.stackrivet.task.scheduler.ScheduledJobResult;
import com.stackrivet.task.scheduler.SchedulerAdapter;
import com.stackrivet.task.scheduler.SchedulerCapability;
import org.springframework.util.StringUtils;

import java.util.Set;

/**
 * {@link SchedulerAdapter} backed by SnailJob 2.0. It resolves the business handler from the
 * framework-neutral {@link ScheduledJobRegistry} and runs it under the context tenant, mirroring
 * the in-process {@code RegistrySchedulerAdapter}. SnailJob-specific types stay in
 * {@link StackRivetSnailJobExecutor}; this class is framework-neutral on its public surface.
 */
public class SnailJobSchedulerAdapter implements SchedulerAdapter {

    public static final String PROVIDER_ID = "snailjob";

    private final ScheduledJobRegistry registry;

    public SnailJobSchedulerAdapter(ScheduledJobRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String providerId() {
        return PROVIDER_ID;
    }

    @Override
    public Set<SchedulerCapability> capabilities() {
        return Set.of(
                SchedulerCapability.CRON,
                SchedulerCapability.MANUAL_TRIGGER,
                SchedulerCapability.PAUSE_RESUME,
                SchedulerCapability.CLUSTER_SINGLETON,
                SchedulerCapability.SHARDING,
                SchedulerCapability.RETRY,
                SchedulerCapability.ALERTING,
                SchedulerCapability.AUDIT_LOG,
                SchedulerCapability.DAG,
                SchedulerCapability.MAP_REDUCE,
                SchedulerCapability.SECOND_LEVEL,
                SchedulerCapability.MULTI_TENANT
        );
    }

    @Override
    public ScheduledJobResult execute(String handlerName, ScheduledJobContext context) {
        if (context == null) {
            return ScheduledJobResult.failure("Scheduled job context must not be null");
        }
        return registry.find(handlerName)
                .map(handler -> executeWithTenant(handler, context))
                .orElseGet(() -> ScheduledJobResult.failure("Scheduled job handler not found: " + handlerName));
    }

    private ScheduledJobResult executeWithTenant(ScheduledJobHandler handler, ScheduledJobContext context) {
        String previousTenantId = TenantContext.get();
        boolean changedTenant = StringUtils.hasText(context.tenantId());
        if (changedTenant) {
            TenantContext.set(context.tenantId());
        }
        try {
            return handler.execute(context);
        } catch (RuntimeException ex) {
            return ScheduledJobResult.failure(ex.getClass().getSimpleName() + ": " + ex.getMessage());
        } finally {
            restoreTenant(previousTenantId, changedTenant);
        }
    }

    private static void restoreTenant(String previousTenantId, boolean changedTenant) {
        if (!changedTenant) {
            return;
        }
        if (StringUtils.hasText(previousTenantId)) {
            TenantContext.set(previousTenantId);
        } else {
            TenantContext.clear();
        }
    }
}
