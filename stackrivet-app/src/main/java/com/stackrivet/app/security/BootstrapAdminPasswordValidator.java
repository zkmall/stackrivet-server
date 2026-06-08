package com.stackrivet.app.security;

import com.stackrivet.security.jwt.JwtProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Production fail-fast guard for the bootstrap admin password.
 * <p>
 * Guards against a shipped default credential: the
 * {@code V20260601_002__seed_admin.sql} migration ships
 * {@code admin / stackrivet2026} so dev is one curl away. If that seed password
 * survives into a production-class profile, the platform is one well-known
 * credential away from full takeover — and there is currently no
 * first-login forced reset to catch it.
 * <p>
 * This validator runs at {@code ApplicationReadyEvent} (so Flyway has
 * applied + the DataSource is healthy), reads the
 * {@code password_hash} for the bootstrap user {@code U000000001}, and:
 * <ul>
 *   <li>throws {@link IllegalStateException} if the profile is in
 *       {@link JwtProperties#PRODUCTION_PROFILES} <em>and</em> the stored hash
 *       still verifies the seed password stackrivet2026 (salt-independent, so a
 *       re-set to the same password is also caught) — refuses to keep serving
 *       traffic until rotated.</li>
 *   <li>logs {@code WARN} on dev/test so the choice is visible.</li>
 * </ul>
 * To rotate: run {@code POST /api/v1/users/U000000001/reset-password} or
 * issue an out-of-band {@code UPDATE sr_sys_user SET password_hash = ...}
 * with a fresh BCrypt hash before redeploying.
 */
@Component
public class BootstrapAdminPasswordValidator {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminPasswordValidator.class);

    /**
     * The documented seed password shipped by V20260601_002. Detection is done with
     * {@code passwordEncoder.matches(SEED_PASSWORD, hash)} rather than comparing against a
     * fixed seed hash: BCrypt is salted, so re-setting the admin back to "stackrivet2026" produces
     * a different hash that an equals-check would miss while the weak credential is still live.
     */
    static final String SEED_PASSWORD = "stackrivet2026";

    static final String BOOTSTRAP_USER_ID = "U000000001";

    private final NamedParameterJdbcTemplate jdbc;
    private final Environment environment;
    private final PasswordEncoder passwordEncoder;

    /**
     * Escape hatch for engineers who deliberately run a production-class
     * profile (e.g. {@code aliyun}) against a dev/staging database with the
     * seed admin still in place. Defaults to {@code false}; set
     * {@code STACKRIVET_SECURITY_ALLOW_SEED_ADMIN=true} only in environments
     * that are not user-facing. Behavior when set:
     * <ul>
     *   <li>Boot is allowed to proceed even with the seed password active.</li>
     *   <li>A {@code WARN} log line records the override on every boot so the
     *       choice stays visible in centralized logging.</li>
     * </ul>
     */
    @Value("${stackrivet.security.allow-seed-admin:false}")
    private boolean allowSeedAdmin;

    public BootstrapAdminPasswordValidator(JdbcTemplate jdbcTemplate, Environment environment,
                                           PasswordEncoder passwordEncoder) {
        this.jdbc = new NamedParameterJdbcTemplate(jdbcTemplate);
        this.environment = environment;
        this.passwordEncoder = passwordEncoder;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void validateAfterStartup() {
        String currentHash;
        try {
            currentHash = jdbc.queryForObject(
                    "SELECT password_hash FROM sr_sys_user WHERE id = :id",
                    new MapSqlParameterSource("id", BOOTSTRAP_USER_ID),
                    String.class);
        } catch (Exception ex) {
            // Bootstrap user not seeded yet (fresh schema before V002) or
            // user has been hard-deleted out of band — nothing to enforce.
            log.debug("Bootstrap admin user {} not present; skipping validation.", BOOTSTRAP_USER_ID);
            return;
        }
        if (currentHash == null) {
            return;
        }

        boolean isProductionProfile = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(JwtProperties.PRODUCTION_PROFILES::contains);
        boolean stillSeed = passwordEncoder.matches(SEED_PASSWORD, currentHash);

        if (isProductionProfile && stillSeed) {
            if (allowSeedAdmin) {
                log.warn("Bootstrap admin (id={}) is using the seed password stackrivet2026 while a " +
                        "production-class profile is active (profiles={}). Allowed only because " +
                        "stackrivet.security.allow-seed-admin=true (STACKRIVET_SECURITY_ALLOW_SEED_ADMIN). " +
                        "This is an escape hatch for dev/staging against a production-shaped " +
                        "config; rotate before any user-facing deployment.",
                        BOOTSTRAP_USER_ID, Arrays.toString(environment.getActiveProfiles()));
                return;
            }
            throw new IllegalStateException(
                    "Bootstrap admin (id=" + BOOTSTRAP_USER_ID + ") still has the seed password " +
                    "'stackrivet2026' while a production-class profile is active (profiles=" +
                    Arrays.toString(environment.getActiveProfiles()) + "). Rotate via " +
                    "`POST /api/v1/users/" + BOOTSTRAP_USER_ID + "/reset-password` or an " +
                    "`UPDATE sr_sys_user SET password_hash = '<new-bcrypt>'` and restart. " +
                    "To override for non-user-facing dev/staging against this config, set " +
                    "STACKRIVET_SECURITY_ALLOW_SEED_ADMIN=true (visible in logs every boot).");
        }
        if (stillSeed) {
            log.warn("Bootstrap admin (id={}) is using the documented seed password stackrivet2026. " +
                    "Acceptable for dev only; reset before any user-facing deployment.",
                    BOOTSTRAP_USER_ID);
        } else {
            log.info("Bootstrap admin password has been rotated (the seed password stackrivet2026 no longer verifies).");
        }
    }
}
