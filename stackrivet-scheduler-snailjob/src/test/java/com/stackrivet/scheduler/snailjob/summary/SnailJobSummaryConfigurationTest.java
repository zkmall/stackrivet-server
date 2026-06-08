package com.stackrivet.scheduler.snailjob.summary;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression test for the summary datasource. Enabling the summary adds a second DataSource; if it
 * counts as a default autowire candidate it makes the app's primary DataSource ambiguous, so
 * Spring Boot's {@code @ConditionalOnSingleCandidate(DataSource)} auto-configs (the main
 * JdbcTemplate, used by e.g. DashboardService) silently back off and the app fails to start.
 * {@code defaultCandidate=false} on the summary datasource prevents that — verified here so the
 * regression (which the isolated SnailJobSummaryIT did not catch) cannot recur.
 */
@DisplayName("SnailJobSummaryConfiguration · datasource coexistence")
class SnailJobSummaryConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    DataSourceAutoConfiguration.class, JdbcTemplateAutoConfiguration.class))
            .withUserConfiguration(SnailJobSummaryConfiguration.class)
            .withPropertyValues(
                    // primary (app) datasource — embedded H2
                    "spring.datasource.url=jdbc:h2:mem:sr-main;DB_CLOSE_DELAY=-1",
                    "spring.datasource.username=sa",
                    // summary datasource (HikariCP connects lazily, so a never-reached URL is fine here)
                    "stackrivet.scheduler.snailjob.summary.enabled=true",
                    "stackrivet.scheduler.snailjob.summary.jdbc-url=jdbc:h2:mem:sr-snailjob;DB_CLOSE_DELAY=-1",
                    "stackrivet.scheduler.snailjob.summary.username=sa",
                    "stackrivet.scheduler.snailjob.summary.password=");

    @Test
    @DisplayName("the summary datasource never makes the primary JdbcTemplate ambiguous")
    void summaryDatasourceDoesNotBreakPrimaryJdbcTemplate() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            // The bug made this back off (no candidate). Exactly one JdbcTemplate bean = the app's.
            assertThat(context).hasSingleBean(JdbcTemplate.class);
            assertThat(context).hasBean("snailJobSummaryService");
            assertThat(context).hasBean("snailJobSummaryDataSource");
        });
    }
}
