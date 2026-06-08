package com.stackrivet.scheduler.snailjob;

import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.stackrivet.task.scheduler.ScheduledJobContext;
import com.stackrivet.task.scheduler.ScheduledJobHandler;
import com.stackrivet.task.scheduler.ScheduledJobRegistry;
import com.stackrivet.task.scheduler.ScheduledJobResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("StackRivetSnailJobExecutor")
class StackRivetSnailJobExecutorTest {

    private static final int SUCCESS_STATUS = ExecuteResult.success().getStatus();
    private static final int FAILURE_STATUS = ExecuteResult.failure().getStatus();

    private final ScheduledJobRegistry registry = mock(ScheduledJobRegistry.class);
    private final SnailJobSchedulerAdapter adapter = new SnailJobSchedulerAdapter(registry);
    private final StackRivetSnailJobExecutor executor =
            new StackRivetSnailJobExecutor(adapter, new ObjectMapper());

    private static JobArgs jobArgs(String executorInfo, String jobParams) {
        JobArgs args = new JobArgs();
        args.setExecutorInfo(executorInfo);
        args.setJobParams(jobParams);
        args.setJobBizId("biz-1");
        return args;
    }

    @Test
    @DisplayName("doJobExecute · routes by jobParams.handler, strips reserved keys, passes tenant")
    void routesByHandlerParam() {
        ScheduledJobHandler handler = mock(ScheduledJobHandler.class);
        when(handler.execute(any())).thenReturn(ScheduledJobResult.success("cleaned 15d"));
        when(registry.find("asset-cleanup")).thenReturn(Optional.of(handler));

        ExecuteResult result = executor.doJobExecute(jobArgs(
                StackRivetSnailJobExecutor.EXECUTOR_NAME,
                "{\"handler\":\"asset-cleanup\",\"tenantId\":\"t1\",\"retentionDays\":\"15\"}"));

        ArgumentCaptor<ScheduledJobContext> ctx = ArgumentCaptor.forClass(ScheduledJobContext.class);
        org.mockito.Mockito.verify(handler).execute(ctx.capture());
        assertThat(ctx.getValue().handlerName()).isEqualTo("asset-cleanup");
        assertThat(ctx.getValue().tenantId()).isEqualTo("t1");
        assertThat(ctx.getValue().parameters())
                .containsEntry("retentionDays", "15")
                .doesNotContainKey("handler")
                .doesNotContainKey("tenantId");
        assertThat(result.getStatus()).isEqualTo(SUCCESS_STATUS);
        assertThat(result.getResult()).isEqualTo("cleaned 15d");
    }

    @Test
    @DisplayName("doJobExecute · falls back to executorInfo when no handler param is set")
    void fallsBackToExecutorInfo() {
        ScheduledJobHandler handler = mock(ScheduledJobHandler.class);
        when(handler.execute(any())).thenReturn(ScheduledJobResult.success("ok"));
        when(registry.find("asset-cleanup")).thenReturn(Optional.of(handler));

        ExecuteResult result = executor.doJobExecute(jobArgs("asset-cleanup", null));

        assertThat(result.getStatus()).isEqualTo(SUCCESS_STATUS);
    }

    @Test
    @DisplayName("doJobExecute · no resolvable handler fails without touching the registry")
    void noHandlerResolved() {
        ExecuteResult result = executor.doJobExecute(
                jobArgs(StackRivetSnailJobExecutor.EXECUTOR_NAME, "{}"));

        assertThat(result.getStatus()).isEqualTo(FAILURE_STATUS);
        assertThat(String.valueOf(result.getResult())).contains("No StackRivet handler");
    }

    @Test
    @DisplayName("doJobExecute · unknown handler surfaces the adapter failure")
    void unknownHandler() {
        when(registry.find("ghost")).thenReturn(Optional.empty());

        ExecuteResult result = executor.doJobExecute(
                jobArgs(StackRivetSnailJobExecutor.EXECUTOR_NAME, "{\"handler\":\"ghost\"}"));

        assertThat(result.getStatus()).isEqualTo(FAILURE_STATUS);
        assertThat(String.valueOf(result.getResult())).contains("handler not found");
    }
}
