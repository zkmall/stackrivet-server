package com.stackrivet.scheduler.snailjob;

import com.stackrivet.task.scheduler.DefaultScheduledJobRegistry;
import com.stackrivet.task.scheduler.ScheduledJobContext;
import com.stackrivet.task.scheduler.ScheduledJobHandler;
import com.stackrivet.task.scheduler.ScheduledJobRegistry;
import com.stackrivet.task.scheduler.ScheduledJobResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Live end-to-end test against a real SnailJob 2.0 server (Docker image opensnail/snail-job:2.0.0,
 * run on host JDK 21). Boots a real SnailJob client (full auto-configuration, DB autoconfig excluded
 * since the client only needs gRPC to the server) with our adapter + an "it-echo" handler. A
 * pre-seeded fixed-interval job (executor=stackRivetDispatchExecutor, args {"handler":"it-echo"}) is
 * auto-dispatched by the server and must reach our handler through the bridge.
 * <p>
 * Opt-in only (skipped unless {@code -Dsnailjob.live=true}); a normal {@code mvn test} runs just the
 * unit tests. Verified green 2026-06-02: server logged
 * {@code Task executed successfully [...]"result":"it-echo ran with {msg=live}"} and sj_job_task
 * recorded task_status=3 (SUCCESS).
 * <p>
 * Reproduce:
 * <pre>
 * # 1. SnailJob DB + server (image bundles JDK 17 but app.jar is Java 21, so run the jar on JDK 21)
 * docker exec -i &lt;mysql&gt; mysql -uroot -p&lt;pw&gt; &lt; doc/sql/snail_job_mysql.sql   # vsj2.0.0 DDL
 * docker create --name sj opensnail/snail-job:2.0.0 &amp;&amp; docker cp sj:/snailjob/server/app.jar /tmp/sj.jar
 * JAVA_HOME=&lt;jdk21&gt; java -jar /tmp/sj.jar --server.port=18080 \
 *   --spring.datasource.url='jdbc:mysql://127.0.0.1:3306/snail_job?...' --spring.datasource.username=root ...
 * # 2. Seed a group (stackrivet_test_group, local-only token) + a fixed-interval job whose
 * #    executor_info=stackRivetDispatchExecutor and args_str={"handler":"it-echo","msg":"live"}.
 * # 3. mvn -pl stackrivet-scheduler-snailjob test -Dtest=SnailJobLiveIT -Dsnailjob.live=true \
 * #        -Dsurefire.failIfNoSpecifiedTests=false
 * </pre>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, classes = SnailJobLiveIT.Cfg.class,
        properties = {
                "stackrivet.scheduler.snailjob.enabled=true",
                "snail-job.enabled=true",
                // Address the client registers for the server's callback channel: 127.0.0.1 when
                // the server runs on the host; host.docker.internal when it runs in snailjob-e2e
                // compose (-Dsnailjob.client.host=host.docker.internal). See snailjob-e2e/README.md.
                "snail-job.host=${snailjob.client.host:127.0.0.1}",
                "snail-job.namespace=764d604ec6fc45f68cd92514c40e9e1a",
                "snail-job.group=stackrivet_test_group",
                "snail-job.token=${snailjob.token:snailjob-local-test-token}",
                "snail-job.server.host=127.0.0.1",
                "snail-job.server.port=17888"
        })
@EnabledIfSystemProperty(named = "snailjob.live", matches = "true")
@DisplayName("SnailJob live e2e")
class SnailJobLiveIT {

    static final CountDownLatch LATCH = new CountDownLatch(1);
    static final CountDownLatch FAIL_LATCH = new CountDownLatch(1);
    static final java.util.concurrent.atomic.AtomicInteger failInvocations =
            new java.util.concurrent.atomic.AtomicInteger();
    static volatile String received;

    @SpringBootConfiguration
    @EnableAutoConfiguration(excludeName = {
            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration"
    })
    static class Cfg {

        @Bean
        ScheduledJobRegistry scheduledJobRegistry(List<ScheduledJobHandler> handlers) {
            return new DefaultScheduledJobRegistry(handlers);
        }

        @Bean
        ScheduledJobHandler itEchoHandler() {
            return new ScheduledJobHandler() {
                @Override
                public String handlerName() {
                    return "it-echo";
                }

                @Override
                public ScheduledJobResult execute(ScheduledJobContext context) {
                    received = context.parameters().toString();
                    LATCH.countDown();
                    return ScheduledJobResult.success("it-echo ran with " + received);
                }
            };
        }

        @Bean
        ScheduledJobHandler itFailHandler() {
            return new ScheduledJobHandler() {
                @Override
                public String handlerName() {
                    return "it-fail";
                }

                @Override
                public ScheduledJobResult execute(ScheduledJobContext context) {
                    failInvocations.incrementAndGet();
                    FAIL_LATCH.countDown();
                    return ScheduledJobResult.failure("it-fail intentional failure");
                }
            };
        }
    }

    @Test
    @DisplayName("server dispatches success + failure jobs to StackRivet handlers via the adapter")
    void serverDispatchesToStackRivetHandler() throws Exception {
        boolean success = LATCH.await(60, TimeUnit.SECONDS);
        assertThat(success)
                .as("SnailJob server should dispatch stackRivetDispatchExecutor → it-echo within 60s")
                .isTrue();
        assertThat(received).contains("msg");

        boolean failed = FAIL_LATCH.await(60, TimeUnit.SECONDS);
        assertThat(failed)
                .as("failure path: it-fail handler dispatched + returns failure through the adapter")
                .isTrue();
        // SnailJob retries the failed task (max_retry_times=2): >=1 proves the failure path,
        // >1 means retries reach our bridge.
        assertThat(failInvocations.get()).isGreaterThanOrEqualTo(1);
    }
}
