package com.stackrivet.demo.task;

import com.stackrivet.task.scheduler.ScheduledJobContext;
import com.stackrivet.task.scheduler.ScheduledJobHandler;
import com.stackrivet.task.scheduler.ScheduledJobResult;
import org.springframework.stereotype.Component;

/**
 * Demo handler for expiring generated import/export files.
 */
@Component
public class ExportExpireScheduledJobHandler implements ScheduledJobHandler {

    @Override
    public String handlerName() {
        return "export-expire";
    }

    @Override
    public ScheduledJobResult execute(ScheduledJobContext context) {
        String ttlHours = context.parameters().getOrDefault("ttlHours", "24");
        return ScheduledJobResult.success("Export artifacts older than " + ttlHours + " hours were checked");
    }
}
