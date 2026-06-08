package com.stackrivet.scheduler.snailjob.summary;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Read-only connection to the SnailJob server's own database, used to render the StackRivet
 * admin "scheduled jobs" summary (ADR-0006 M3). Separate from the application datasource and
 * opt-in: the summary beans only exist when {@code enabled=true} and a jdbcUrl is set.
 */
@ConfigurationProperties(prefix = "stackrivet.scheduler.snailjob.summary")
public class SnailJobSummaryProperties {

    /** Register the read-only summary datasource + endpoints. Default off. */
    private boolean enabled = false;

    /** JDBC URL of the SnailJob server DB (the snail_job schema). */
    private String jdbcUrl;

    private String username;

    private String password;

    /** SnailJob namespace whose jobs/executions are summarized (default = SnailJob's built-in). */
    private String namespace = "764d604ec6fc45f68cd92514c40e9e1a";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getJdbcUrl() {
        return jdbcUrl;
    }

    public void setJdbcUrl(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getNamespace() {
        return namespace;
    }

    public void setNamespace(String namespace) {
        this.namespace = namespace;
    }
}
