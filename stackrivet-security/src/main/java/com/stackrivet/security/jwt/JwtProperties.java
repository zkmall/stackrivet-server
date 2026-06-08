package com.stackrivet.security.jwt;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Set;

/**
 * Configuration for the StackRivet JWT signer.
 * <p>
 * Bound from {@code stackrivet.security.jwt.*}. All fields can be overridden via
 * environment variables (STACKRIVET_SECURITY_JWT_*).
 * <p>
 * The secret is HMAC-SHA-256 (HS256) and must be at least {@value #MIN_SECRET_BYTES}
 * bytes. Production fail-fast lives in {@link JwtPropertiesValidator}.
 */
@ConfigurationProperties(prefix = "stackrivet.security.jwt")
public class JwtProperties {

    /** Dev-only default. Refused on any {@link #PRODUCTION_PROFILES}. */
    public static final String DEV_DEFAULT_SECRET =
            "stackrivet-dev-secret-change-in-production-only-not-for-prod-use!";

    /** Minimum byte length for HS256 — 256 bits. */
    public static final int MIN_SECRET_BYTES = 32;

    /** Profiles where the dev default secret is forbidden. */
    public static final Set<String> PRODUCTION_PROFILES =
            Set.of("aliyun", "prod", "production", "staging");

    /** HMAC secret (≥32 chars). REPLACE in production. */
    private String secret = DEV_DEFAULT_SECRET;

    /** JWT issuer claim (iss). */
    private String issuer = "stackrivet";

    /** Access-token time-to-live. */
    private Duration accessTokenTtl = Duration.ofHours(2);

    /** Refresh-token time-to-live. */
    private Duration refreshTokenTtl = Duration.ofDays(30);

    /** HTTP header name used to carry the bearer token. */
    private String headerName = "Authorization";

    /** Prefix in front of the token in the header (e.g. "Bearer "). */
    private String headerPrefix = "Bearer ";

    public String getSecret() { return secret; }
    public void setSecret(String secret) { this.secret = secret; }

    public String getIssuer() { return issuer; }
    public void setIssuer(String issuer) { this.issuer = issuer; }

    public Duration getAccessTokenTtl() { return accessTokenTtl; }
    public void setAccessTokenTtl(Duration accessTokenTtl) { this.accessTokenTtl = accessTokenTtl; }

    public Duration getRefreshTokenTtl() { return refreshTokenTtl; }
    public void setRefreshTokenTtl(Duration refreshTokenTtl) { this.refreshTokenTtl = refreshTokenTtl; }

    public String getHeaderName() { return headerName; }
    public void setHeaderName(String headerName) { this.headerName = headerName; }

    public String getHeaderPrefix() { return headerPrefix; }
    public void setHeaderPrefix(String headerPrefix) { this.headerPrefix = headerPrefix; }
}
