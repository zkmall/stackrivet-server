package com.stackrivet.demo.task;

import com.stackrivet.task.scheduler.ScheduledJobContext;
import com.stackrivet.task.scheduler.ScheduledJobHandler;
import com.stackrivet.task.scheduler.ScheduledJobResult;
import org.springframework.stereotype.Component;

/**
 * Demo handler for retention cleanup jobs. Real editions can swap this body for
 * the Asset Service cleanup use case without changing scheduler integration.
 */
@Component
public class AssetCleanupScheduledJobHandler implements ScheduledJobHandler {

    @Override
    public String handlerName() {
        return "asset-cleanup";
    }

    @Override
    public ScheduledJobResult execute(ScheduledJobContext context) {
        String retentionDays = context.parameters().getOrDefault("retentionDays", "30");
        return ScheduledJobResult.success("Asset cleanup scanned objects older than " + retentionDays + " days");
    }
}
