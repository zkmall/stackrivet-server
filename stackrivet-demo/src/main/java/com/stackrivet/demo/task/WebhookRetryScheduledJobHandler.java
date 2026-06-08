package com.stackrivet.demo.task;

import com.stackrivet.task.scheduler.ScheduledJobContext;
import com.stackrivet.task.scheduler.ScheduledJobHandler;
import com.stackrivet.task.scheduler.ScheduledJobResult;
import org.springframework.stereotype.Component;

/**
 * Demo handler for retrying outbound webhook deliveries.
 */
@Component
public class WebhookRetryScheduledJobHandler implements ScheduledJobHandler {

    @Override
    public String handlerName() {
        return "webhook-retry";
    }

    @Override
    public ScheduledJobResult execute(ScheduledJobContext context) {
        if ("true".equalsIgnoreCase(context.parameters().get("simulateFailure"))) {
            return ScheduledJobResult.failure("Simulated webhook retry failure");
        }
        String batchSize = context.parameters().getOrDefault("batchSize", "100");
        return ScheduledJobResult.success("Webhook retry batch checked up to " + batchSize + " deliveries");
    }
}
