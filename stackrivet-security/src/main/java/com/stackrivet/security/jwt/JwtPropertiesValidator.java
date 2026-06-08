package com.stackrivet.security.jwt;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Production fail-fast validator for {@link JwtProperties}.
 * <p>
 * In production the JWT secret must be injected externally, and a default secret must
 * fail-fast at startup. When any {@link JwtProperties#PRODUCTION_PROFILES}
 * profile is active, the application refuses to start unless a real secret
 * (≥{@link JwtProperties#MIN_SECRET_BYTES} bytes and not equal to the dev
 * default) has been injected, typically via {@code STACKRIVET_SECURITY_JWT_SECRET}.
 * Dev / test profiles get a one-time WARN.
 */
@Component
public class JwtPropertiesValidator {

    private static final Logger log = LoggerFactory.getLogger(JwtPropertiesValidator.class);

    private final JwtProperties properties;
    private final Environment environment;

    public JwtPropertiesValidator(JwtProperties properties, Environment environment) {
        this.properties = properties;
        this.environment = environment;
    }

    @PostConstruct
    public void validate() {
        String secret = properties.getSecret();
        boolean isProductionProfile = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(JwtProperties.PRODUCTION_PROFILES::contains);

        if (isProductionProfile) {
            if (secret == null || JwtProperties.DEV_DEFAULT_SECRET.equals(secret)) {
                throw new IllegalStateException(
                        "stackrivet.security.jwt.secret is unset or equals the dev default while " +
                        "an active production-class profile is in use. Set " +
                        "STACKRIVET_SECURITY_JWT_SECRET (≥" + JwtProperties.MIN_SECRET_BYTES +
                        " bytes) in the environment before starting the application.");
            }
            int bytes = secret.getBytes(StandardCharsets.UTF_8).length;
            if (bytes < JwtProperties.MIN_SECRET_BYTES) {
                throw new IllegalStateException(
                        "stackrivet.security.jwt.secret is too short for HS256: got " + bytes +
                        " bytes, need ≥" + JwtProperties.MIN_SECRET_BYTES + ".");
            }
            log.info("JWT secret accepted ({} bytes) for production-class profile.", bytes);
        } else if (JwtProperties.DEV_DEFAULT_SECRET.equals(secret)) {
            log.warn("Using the documented dev-only JWT secret. Override with " +
                    "STACKRIVET_SECURITY_JWT_SECRET before deploying anywhere user-facing.");
        }
    }
}
