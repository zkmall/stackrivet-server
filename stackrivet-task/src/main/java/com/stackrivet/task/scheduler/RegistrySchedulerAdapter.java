package com.stackrivet.task.scheduler;

import com.stackrivet.common.tenant.TenantContext;
import org.springframework.util.StringUtils;

import java.util.Set;

/**
 * Framework-neutral adapter that executes handlers registered in-process.
 * <p>
 * External engines such as SnailJob should adapt into the same contract rather
 * than leaking their callback API into StackRivet business modules.
 */
public class RegistrySchedulerAdapter implements SchedulerAdapter {

    private final ScheduledJobRegistry registry;

    public RegistrySchedulerAdapter(ScheduledJobRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String providerId() {
        return "registry";
    }

    @Override
    public Set<SchedulerCapability> capabilities() {
        return Set.of(
                SchedulerCapability.MANUAL_TRIGGER,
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
