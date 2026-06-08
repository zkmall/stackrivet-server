package com.stackrivet.app.security;

import com.stackrivet.security.jwt.JwtProperties;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Production fail-fast guard for the database connection's TLS posture.
 * <p>
 * The {@code aliyun} profile (and any other {@link JwtProperties#PRODUCTION_PROFILES}
 * deployment) reaches a managed RDS over the network. A JDBC URL that encrypts but
 * does not <em>verify</em> the server certificate — {@code sslMode=PREFERRED/REQUIRED},
 * the legacy {@code verifyServerCertificate=false}, or {@code allowPublicKeyRetrieval=true}
 * — accepts whatever certificate the endpoint presents, so it cannot confirm it is
 * really talking to the database. Mirrors {@link JwtPropertiesValidator} and
 * {@code BootstrapAdminPasswordValidator}: dev/test get a WARN, production-class profiles
 * refuse to start unless the configuration verifies the server certificate.
 * <p>
 * Escape hatch: {@code STACKRIVET_SECURITY_ALLOW_INSECURE_DB_TLS=true}
 * ({@code stackrivet.security.allow-insecure-db-tls}) downgrades the failure to a
 * per-boot WARN, for a production-shaped profile pointed at a dev/staging database.
 */
@Component
public class DatabaseTlsSecurityValidator {

    private static final Logger log = LoggerFactory.getLogger(DatabaseTlsSecurityValidator.class);

    private final Environment environment;

    public DatabaseTlsSecurityValidator(Environment environment) {
        this.environment = environment;
    }

    @PostConstruct
    public void validate() {
        boolean isProductionProfile = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(JwtProperties.PRODUCTION_PROFILES::contains);

        String url = environment.getProperty("spring.datasource.url", "");
        if (url.isBlank()) {
            return; // no JDBC URL to inspect (e.g. a slice test without a datasource)
        }

        List<String> problems = findInsecureTlsSettings(url);

        if (problems.isEmpty()) {
            if (isProductionProfile) {
                log.info("Database TLS configuration verifies the server certificate "
                        + "for the active production-class profile.");
            }
            return;
        }

        String detail = String.join("; ", problems);
        if (!isProductionProfile) {
            log.warn("Database connection does not verify the server certificate ({}). "
                    + "Acceptable for dev/test only; a production-class profile would refuse to start.",
                    detail);
            return;
        }

        boolean allowInsecure = environment.getProperty(
                "stackrivet.security.allow-insecure-db-tls", Boolean.class, false);
        if (allowInsecure) {
            log.warn("Database TLS is not verifying the server certificate ({}) while a "
                    + "production-class profile is active. Allowed only because "
                    + "stackrivet.security.allow-insecure-db-tls=true "
                    + "(STACKRIVET_SECURITY_ALLOW_INSECURE_DB_TLS). Use only against a "
                    + "non-user-facing dev/staging database; this is logged on every boot.",
                    detail);
            return;
        }

        throw new IllegalStateException(
                "Database connection does not verify the server certificate (" + detail + ") while "
                + "a production-class profile is active. Set a verifying TLS mode "
                + "(MySQL: sslMode=VERIFY_CA or VERIFY_IDENTITY via STACKRIVET_DB_SSL_MODE; "
                + "PostgreSQL: sslmode=verify-ca or verify-full) and trust the RDS CA in the "
                + "JVM truststore. To override for a non-user-facing dev/staging database, set "
                + "STACKRIVET_SECURITY_ALLOW_INSECURE_DB_TLS=true (logged on every boot).");
    }

    /**
     * Returns the insecure-TLS markers found in {@code jdbcUrl}, or an empty list when
     * the connection verifies the server certificate. Package-private + static so the
     * rule set is unit-testable without a Spring context.
     */
    static List<String> findInsecureTlsSettings(String jdbcUrl) {
        String lower = jdbcUrl.toLowerCase(Locale.ROOT);
        // Resolve each property to its EFFECTIVE value (last duplicate wins) rather than scanning
        // the raw URL for substrings — otherwise "sslMode=VERIFY_CA&sslMode=DISABLED" would match
        // the verify-ca substring even though DISABLED is the value the driver actually uses.
        Map<String, String> params = parseQueryParams(lower);
        List<String> problems = new ArrayList<>();

        // allowPublicKeyRetrieval fetches the server's key out of band during the
        // caching_sha2_password handshake; once the certificate is verified it is not
        // needed, so its presence means the connection is not fully verified.
        if ("true".equals(params.get("allowpublickeyretrieval"))) {
            problems.add("allowPublicKeyRetrieval=true");
        }
        // Legacy MySQL flags that explicitly disable certificate verification.
        if ("false".equals(params.get("verifyservercertificate")) || "false".equals(params.get("usessl"))) {
            problems.add("certificate verification explicitly disabled");
        }

        if (lower.startsWith("jdbc:mysql:")) {
            String sslMode = params.get("sslmode");
            boolean verifies = "verify_ca".equals(sslMode)
                    || "verify_identity".equals(sslMode)
                    || "true".equals(params.get("verifyservercertificate"));
            if (!verifies) {
                problems.add("MySQL server certificate is not verified "
                        + "(set sslMode=VERIFY_CA or VERIFY_IDENTITY)");
            }
        } else if (lower.startsWith("jdbc:postgresql:")) {
            String sslMode = params.get("sslmode");
            boolean verifies = "verify-ca".equals(sslMode) || "verify-full".equals(sslMode);
            if (!verifies) {
                problems.add("PostgreSQL server certificate is not verified "
                        + "(set sslmode=verify-ca or verify-full)");
            }
        }
        return problems;
    }

    /**
     * Parses the query portion of an (already-lowercased) JDBC URL into effective key→value pairs,
     * where a duplicated key keeps its LAST value — matching how the MySQL and PostgreSQL drivers
     * resolve a repeated connection property. Keys/values are lowercase; only the TLS-relevant ones
     * are read by the caller.
     */
    private static Map<String, String> parseQueryParams(String lowerUrl) {
        int q = lowerUrl.indexOf('?');
        Map<String, String> params = new LinkedHashMap<>();
        if (q < 0 || q == lowerUrl.length() - 1) {
            return params;
        }
        for (String pair : lowerUrl.substring(q + 1).split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String key = eq < 0 ? pair : pair.substring(0, eq);
            String value = eq < 0 ? "" : pair.substring(eq + 1);
            params.put(key, value); // last value wins
        }
        return params;
    }
}
