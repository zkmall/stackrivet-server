package com.stackrivet.scheduler.snailjob.summary;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Read-only M3 summary against the live SnailJob DB (the snailjob-e2e compose MySQL on :13306,
 * seeded with a job whose executor_info = stackRivetDispatchExecutor). Opt-in via -Dsnailjob.live=true.
 */
@SpringBootTest(classes = SnailJobSummaryIT.Cfg.class, properties = {
        "stackrivet.scheduler.snailjob.summary.enabled=true",
        "stackrivet.scheduler.snailjob.summary.jdbc-url=jdbc:mysql://127.0.0.1:13306/snail_job?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
        "stackrivet.scheduler.snailjob.summary.username=root",
        "stackrivet.scheduler.snailjob.summary.password=root",
        "stackrivet.scheduler.snailjob.summary.namespace=764d604ec6fc45f68cd92514c40e9e1a"
})
@EnabledIfSystemProperty(named = "snailjob.live", matches = "true")
@DisplayName("SnailJob summary (M3) live read")
class SnailJobSummaryIT {

    @SpringBootConfiguration
    @Import(SnailJobSummaryConfiguration.class)
    static class Cfg {
    }

    @Autowired
    SnailJobSummaryService service;

    @Test
    @DisplayName("reads the seeded job + stats from the live SnailJob DB")
    void readsLiveSnailJobData() {
        List<SnailJobJobVo> jobs = service.listJobs(50);
        assertThat(jobs)
                .as("seeded job dispatching via stackRivetDispatchExecutor must be visible")
                .anyMatch(j -> "stackRivetDispatchExecutor".equals(j.executorInfo()));

        SnailJobStatsVo stats = service.stats();
        assertThat(stats.jobTotal()).isGreaterThanOrEqualTo(1);
        assertThat(stats.execSuccess() + stats.execFail()).isLessThanOrEqualTo(stats.execTotal());

        // smoke: recent executions query must not throw (count varies with prior dispatches)
        assertThat(service.recentExecutions(20)).isNotNull();
    }
}
