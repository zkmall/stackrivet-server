package com.stackrivet.security.jwt;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Production fail-fast guard for {@link RevokedTokenStore} wiring.
 * <p>
 * Guards against token revocation silently becoming a no-op without Redis:
 * if any {@link JwtProperties#PRODUCTION_PROFILES}
 * profile is active and the configured store is {@link NoopRevokedTokenStore},
 * the application refuses to start. A stolen access token would otherwise
 * remain replayable for the full access-token TTL after {@code /api/v1/auth/logout}
 * is called — that.
 * <p>
 * Wiring the Redis-backed store is not enough on its own: the bean constructs fine
 * even when Redis is unreachable or the password is wrong, and that only surfaces at
 * the first logout. So on a production-class profile this also does a read-only
 * connectivity probe and fails fast if the backend cannot be reached at startup.
 * <p>
 * Dev / test profiles keep the noop fallback for ergonomics (and skip the probe);
 * a one-line WARN makes the choice visible in logs.
 */
@Component
public class RevokedTokenStoreValidator {

    private static final Logger log = LoggerFactory.getLogger(RevokedTokenStoreValidator.class);

    /** Read-only jti used to force a backend round-trip at startup; never written. */
    private static final String STARTUP_PROBE_JTI = "stackrivet-startup-probe";

    private final RevokedTokenStore store;
    private final Environment environment;

    public RevokedTokenStoreValidator(RevokedTokenStore store, Environment environment) {
        this.store = store;
        this.environment = environment;
    }

    @PostConstruct
    public void validate() {
        boolean isProductionProfile = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(JwtProperties.PRODUCTION_PROFILES::contains);
        boolean storeIsNoop = store instanceof NoopRevokedTokenStore;

        if (isProductionProfile && storeIsNoop) {
            throw new IllegalStateException(
                    "RevokedTokenStore is the no-op fallback while a production-class profile is " +
                    "active (active profiles: " + Arrays.toString(environment.getActiveProfiles()) +
                    "). Without Redis-backed revocation, /api/v1/auth/logout does not actually " +
                    "invalidate tokens — they remain replayable until they expire (up to the " +
                    "access-token TTL). Configure STACKRIVET_REDIS_HOST/PORT/PASSWORD and ensure " +
                    "RedisRevokedTokenStore is wired before starting in this profile.");
        }
        if (storeIsNoop) {
            log.warn("RevokedTokenStore = NoopRevokedTokenStore. Acceptable for dev/test only; " +
                    "logout does not invalidate the JWT — set STACKRIVET_REDIS_HOST etc. before " +
                    "any user-facing deployment.");
            return;
        }
        // A real (Redis-backed) store is wired, but the bean wires fine even when Redis is
        // unreachable or the password is wrong — that only surfaces at the first logout, leaving
        // revocation silently broken. On a production-class profile, prove the backend is reachable
        // now and fail fast otherwise.
        if (isProductionProfile) {
            verifyBackendReachable();
        }
        log.info("RevokedTokenStore = {} (production-grade).", store.getClass().getSimpleName());
    }

    /**
     * Forces a read-only round-trip to the store's backend so a misconfigured Redis fails the boot
     * instead of the first logout. {@code isRevoked} has no side effects; any failure is rethrown
     * as a startup fail-fast.
     */
    private void verifyBackendReachable() {
        try {
            store.isRevoked(STARTUP_PROBE_JTI);
        } catch (RuntimeException ex) {
            throw new IllegalStateException(
                    "RevokedTokenStore (" + store.getClass().getSimpleName() + ") is wired but its " +
                    "backend is unreachable at startup (" + ex.getMessage() + "). Token revocation " +
                    "would fail at runtime, leaving /api/v1/auth/logout a silent no-op. Verify " +
                    "STACKRIVET_REDIS_HOST/PORT/PASSWORD and that Redis is reachable from this app.", ex);
        }
    }
}
