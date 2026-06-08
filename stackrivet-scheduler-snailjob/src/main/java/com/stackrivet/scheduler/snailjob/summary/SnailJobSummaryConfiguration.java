package com.stackrivet.scheduler.snailjob.summary;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * Wires the read-only SnailJob summary (ADR-0006 M3) only when
 * {@code stackrivet.scheduler.snailjob.summary.enabled=true}. Builds a dedicated, non-primary,
 * read-only HikariCP datasource to the SnailJob DB so it never competes with the app datasource.
 */
@AutoConfiguration
@ConditionalOnClass(JdbcTemplate.class)
@ConditionalOnProperty(prefix = "stackrivet.scheduler.snailjob.summary", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(SnailJobSummaryProperties.class)
public class SnailJobSummaryConfiguration {

    // defaultCandidate=false: this read-only DataSource must NOT count as a default autowire
    // candidate, or it makes the app's primary DataSource ambiguous and Spring Boot's
    // @ConditionalOnSingleCandidate(DataSource) auto-configs (e.g. the main JdbcTemplate) back off.
    // It is still injectable below via the explicit @Qualifier.
    @Bean(destroyMethod = "close", defaultCandidate = false)
    public HikariDataSource snailJobSummaryDataSource(SnailJobSummaryProperties props) {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(props.getJdbcUrl());
        cfg.setUsername(props.getUsername());
        cfg.setPassword(props.getPassword());
        cfg.setReadOnly(true);
        cfg.setMaximumPoolSize(2);
        cfg.setMinimumIdle(0);
        cfg.setPoolName("snailjob-summary-ro");
        cfg.setConnectionTimeout(5000);
        return new HikariDataSource(cfg);
    }

    @Bean
    public SnailJobSummaryService snailJobSummaryService(
            @Qualifier("snailJobSummaryDataSource") DataSource dataSource, SnailJobSummaryProperties props) {
        return new SnailJobSummaryService(new JdbcTemplate(dataSource), props.getNamespace());
    }

    @Bean
    public SnailJobSummaryController snailJobSummaryController(SnailJobSummaryService service) {
        return new SnailJobSummaryController(service);
    }
}
