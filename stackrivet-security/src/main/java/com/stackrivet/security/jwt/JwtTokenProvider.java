package com.stackrivet.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Stateless HS256 JWT signer / parser used by {@code AuthController} and
 * {@code JwtAuthFilter}.
 * <p>
 * Claims:
 * <ul>
 *   <li>{@code sub} — user id</li>
 *   <li>{@code uname} — username</li>
 *   <li>{@code authorities} — list of permission strings</li>
 *   <li>{@code tenant_id} — tenant identifier (see multitenancy spec)</li>
 *   <li>{@code dept_id} — the user's department id (access tokens only; data-permission spec)</li>
 *   <li>{@code data_scope} — the widest {@code data_scope} across the user's roles (access tokens only)</li>
 *   <li>{@code typ} — "access" or "refresh"</li>
 *   <li>{@code jti}, {@code iat}, {@code exp}, {@code iss} — standard JWT claims</li>
 * </ul>
 */
@Component
@EnableConfigurationProperties(JwtProperties.class)
public class JwtTokenProvider {

    public static final String CLAIM_USERNAME    = "uname";
    public static final String CLAIM_AUTHORITIES = "authorities";
    public static final String CLAIM_TENANT_ID   = "tenant_id";
    public static final String CLAIM_DEPT_ID     = "dept_id";
    public static final String CLAIM_DATA_SCOPE  = "data_scope";
    public static final String CLAIM_TYPE        = "typ";

    public static final String TYPE_ACCESS  = "access";
    public static final String TYPE_REFRESH = "refresh";

    /**
     * Fallback tenant id used when an issuer omits the claim. M1 ships a single
     * Community tenant; pre-M1 tokens still in flight after this change deploys
     * resolve to this value so an in-flight session is not invalidated.
     */
    public static final String DEFAULT_TENANT = "default";

    private final JwtProperties properties;
    private final SecretKey signingKey;

    public JwtTokenProvider(JwtProperties properties) {
        this.properties = properties;
        byte[] secretBytes = properties.getSecret().getBytes(StandardCharsets.UTF_8);
        this.signingKey = Keys.hmacShaKeyFor(secretBytes);
    }

    public String issueAccessToken(String userId, String username, String tenantId, List<String> authorities) {
        // Backward-compatible overload: callers without a resolved data scope get the
        // fail-closed default (no dept, scope "self"). The data-scope-aware login path
        // uses the 6-arg overload below.
        return issueAccessToken(userId, username, tenantId, null, "self", authorities);
    }

    /**
     * Access token carrying the caller's effective data scope (data-permission spec).
     *
     * @param deptId    the user's department id (nullable)
     * @param dataScope the widest {@code data_scope} across the user's roles
     *                  ({@code self}/{@code dept}/{@code dept_tree}/{@code all})
     */
    public String issueAccessToken(String userId, String username, String tenantId,
                                   String deptId, String dataScope, List<String> authorities) {
        return build(userId, username, tenantId, deptId, dataScope, authorities,
                TYPE_ACCESS, properties.getAccessTokenTtl().toSeconds());
    }

    public String issueRefreshToken(String userId, String username, String tenantId) {
        // Refresh tokens never run queries, so they carry no data-scope claims.
        return build(userId, username, tenantId, null, null, List.of(),
                TYPE_REFRESH, properties.getRefreshTokenTtl().toSeconds());
    }

    private String build(String userId, String username, String tenantId, String deptId, String dataScope,
                         List<String> authorities, String type, long ttlSeconds) {
        Instant now = Instant.now();
        Date issuedAt = Date.from(now);
        Date expiresAt = Date.from(now.plusSeconds(ttlSeconds));
        var builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId)
                .issuer(properties.getIssuer())
                .issuedAt(issuedAt)
                .expiration(expiresAt)
                .claim(CLAIM_USERNAME, username)
                .claim(CLAIM_AUTHORITIES, authorities)
                .claim(CLAIM_TENANT_ID, tenantId == null || tenantId.isBlank() ? DEFAULT_TENANT : tenantId)
                .claim(CLAIM_TYPE, type);
        // Optional data-scope claims — present on access tokens, omitted on refresh.
        if (deptId != null && !deptId.isBlank()) {
            builder.claim(CLAIM_DEPT_ID, deptId);
        }
        if (dataScope != null && !dataScope.isBlank()) {
            builder.claim(CLAIM_DATA_SCOPE, dataScope);
        }
        return builder.signWith(signingKey, Jwts.SIG.HS256).compact();
    }

    /** Parse + validate the token; throws JwtException if invalid/expired. */
    public Claims parse(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(properties.getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getAccessTokenTtlSeconds() {
        return properties.getAccessTokenTtl().toSeconds();
    }
}
