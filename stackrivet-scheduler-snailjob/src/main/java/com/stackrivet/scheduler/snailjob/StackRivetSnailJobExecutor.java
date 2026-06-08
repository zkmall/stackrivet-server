package com.stackrivet.scheduler.snailjob;

import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.client.job.core.executor.AbstractJobExecutor;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.stackrivet.task.scheduler.ScheduledJobContext;
import com.stackrivet.task.scheduler.ScheduledJobResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Single SnailJob executor that dispatches every StackRivet scheduled job. Register one SnailJob
 * job per business handler with executor name {@value #EXECUTOR_NAME} and a JSON {@code jobParams}
 * payload, e.g. {@code {"handler":"asset-cleanup","tenantId":"default","retentionDays":"30"}}.
 * <p>
 * Routing: the StackRivet handler name comes from the {@code handler} param (falling back to the
 * SnailJob {@code executorInfo}); {@code tenantId} is reserved; all other params become the
 * {@link ScheduledJobContext} parameters. The result text is surfaced back to SnailJob.
 */
@JobExecutor(name = StackRivetSnailJobExecutor.EXECUTOR_NAME)
public class StackRivetSnailJobExecutor extends AbstractJobExecutor {

    public static final String EXECUTOR_NAME = "stackRivetDispatchExecutor";
    static final String HANDLER_KEY = "handler";
    static final String TENANT_KEY = "tenantId";

    private static final Logger log = LoggerFactory.getLogger(StackRivetSnailJobExecutor.class);

    private final SnailJobSchedulerAdapter adapter;
    private final ObjectMapper objectMapper;

    public StackRivetSnailJobExecutor(SnailJobSchedulerAdapter adapter, ObjectMapper objectMapper) {
        this.adapter = adapter;
        this.objectMapper = objectMapper;
    }

    @Override
    protected ExecuteResult doJobExecute(JobArgs jobArgs) {
        Map<String, String> params = parseParams(jobArgs.getJobParams());
        String handlerName = resolveHandlerName(params, jobArgs.getExecutorInfo());
        if (!StringUtils.hasText(handlerName)) {
            return ExecuteResult.failure(
                    "No StackRivet handler resolved: set jobParams.handler or a non-dispatch executorInfo");
        }

        String tenantId = params.get(TENANT_KEY);
        Map<String, String> handlerParams = new LinkedHashMap<>(params);
        handlerParams.remove(HANDLER_KEY);
        handlerParams.remove(TENANT_KEY);

        ScheduledJobContext context = new ScheduledJobContext(
                resolveJobId(jobArgs, handlerName),
                handlerName,
                StringUtils.hasText(tenantId) ? tenantId : null,
                Instant.now(),
                handlerParams,
                0,
                1);

        ScheduledJobResult result = adapter.execute(handlerName, context);
        return result.success()
                ? ExecuteResult.success(result.message())
                : ExecuteResult.failure(result.message());
    }

    private static String resolveHandlerName(Map<String, String> params, String executorInfo) {
        String fromParams = params.get(HANDLER_KEY);
        if (StringUtils.hasText(fromParams)) {
            return fromParams;
        }
        if (StringUtils.hasText(executorInfo) && !EXECUTOR_NAME.equals(executorInfo)) {
            return executorInfo;
        }
        return null;
    }

    private static String resolveJobId(JobArgs jobArgs, String handlerName) {
        if (StringUtils.hasText(jobArgs.getJobBizId())) {
            return jobArgs.getJobBizId();
        }
        if (jobArgs.getTaskBatchId() != null) {
            return "snailjob-batch-" + jobArgs.getTaskBatchId();
        }
        if (jobArgs.getJobId() != null) {
            return "snailjob-job-" + jobArgs.getJobId();
        }
        return "snailjob-" + handlerName;
    }

    /**
     * SnailJob {@code jobParams} is a free-form string. We only interpret it as a flat JSON object;
     * anything else yields no params (the handler is then resolved from {@code executorInfo}).
     */
    private Map<String, String> parseParams(Object jobParams) {
        if (jobParams == null) {
            return Map.of();
        }
        String text = jobParams instanceof String s ? s : jobParams.toString();
        if (!StringUtils.hasText(text)) {
            return Map.of();
        }
        try {
            JsonNode root = objectMapper.readTree(text);
            if (!root.isObject()) {
                return Map.of();
            }
            Map<String, String> parameters = new LinkedHashMap<>();
            root.properties().forEach(field -> {
                JsonNode value = field.getValue();
                if (value == null || value.isNull()) {
                    return;
                }
                parameters.put(field.getKey(), value.isValueNode() ? value.asText() : value.toString());
            });
            return parameters;
        } catch (JacksonException ex) {
            log.warn("SnailJob jobParams is not a JSON object, ignoring for routing: {}", ex.getMessage());
            return Map.of();
        }
    }
}
