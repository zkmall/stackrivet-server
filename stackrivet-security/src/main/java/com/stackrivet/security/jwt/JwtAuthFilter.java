package com.stackrivet.security.jwt;

import com.stackrivet.common.datascope.DataScope;
import com.stackrivet.common.datascope.DataScopeContext;
import com.stackrivet.common.datascope.DataScopePrincipal;
import com.stackrivet.common.tenant.TenantContext;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/**
 * Reads the bearer JWT (if any) from the configured header, validates it via
 * {@link JwtTokenProvider}, and populates the {@link SecurityContextHolder}
 * with a stateless {@link UsernamePasswordAuthenticationToken}.
 * <p>
 * Failure modes:
 * <ul>
 *   <li>Missing header → no auth set, downstream {@code anyRequest().authenticated()} rejects.</li>
 *   <li>Wrong prefix → no auth set, same outcome.</li>
 *   <li>Bad signature / expired / non-access token → no auth set, logged at DEBUG.</li>
 * </ul>
 * The filter never throws; the deny decision is left to Spring Security's default
 * AuthenticationEntryPoint (401 Unauthorized).
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);

    private final JwtTokenProvider tokenProvider;
    private final JwtProperties properties;
    private final RevokedTokenStore revokedTokenStore;

    public JwtAuthFilter(JwtTokenProvider tokenProvider,
                         JwtProperties properties,
                         RevokedTokenStore revokedTokenStore) {
        this.tokenProvider = tokenProvider;
        this.properties = properties;
        this.revokedTokenStore = revokedTokenStore;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String token = extractBearer(request);
        boolean tenantSet = false;
        boolean dataScopeSet = false;
        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                Claims claims = tokenProvider.parse(token);
                String type = claims.get(JwtTokenProvider.CLAIM_TYPE, String.class);
                if (!JwtTokenProvider.TYPE_ACCESS.equals(type)) {
                    log.debug("Rejecting non-access token (typ={})", type);
                } else if (revokedTokenStore.isRevoked(claims.getId())) {
                    log.debug("Rejecting revoked token jti={}", claims.getId());
                } else {
                    AbstractAuthenticationToken auth = buildAuth(request, claims);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                    // Multitenancy spec §1 Scenario 2: populate TenantContext for the
                    // request lifetime so the MyBatis-Plus TenantLineInnerInterceptor
                    // can read it on every select. Fallback to DEFAULT_TENANT preserves
                    // single-tenant Community behavior and keeps pre-M1 tokens valid.
                    String tenantId = claims.get(JwtTokenProvider.CLAIM_TENANT_ID, String.class);
                    if (tenantId == null || tenantId.isBlank()) {
                        tenantId = JwtTokenProvider.DEFAULT_TENANT;
                    }
                    TenantContext.set(tenantId);
                    tenantSet = true;
                    // data-permission spec: re-hydrate the caller's data scope from the
                    // signed claims for the request lifetime, so the MyBatis-Plus
                    // DataPermissionInterceptor reads it on every controlled query. A token
                    // minted before this change lacks the claim → DataScope.fromCode(null)
                    // fails closed to SELF, never ALL.
                    String userId = claims.getSubject();
                    if (userId != null && !userId.isBlank()) {
                        String deptId = claims.get(JwtTokenProvider.CLAIM_DEPT_ID, String.class);
                        String scopeCode = claims.get(JwtTokenProvider.CLAIM_DATA_SCOPE, String.class);
                        DataScopeContext.set(new DataScopePrincipal(userId, deptId, DataScope.fromCode(scopeCode)));
                        dataScopeSet = true;
                    }
                }
            } catch (JwtException ex) {
                log.debug("Invalid JWT: {}", ex.getMessage());
            }
        }
        try {
            chain.doFilter(request, response);
        } finally {
            // Always clear so the Tomcat worker thread cannot leak the tenant or data
            // scope to the next request. The `*Set` guards avoid touching a slot we never
            // set on this filter pass.
            if (tenantSet) {
                TenantContext.clear();
            }
            if (dataScopeSet) {
                DataScopeContext.clear();
            }
        }
    }

    private String extractBearer(HttpServletRequest request) {
        String header = request.getHeader(properties.getHeaderName());
        String prefix = properties.getHeaderPrefix();
        if (header == null || !header.startsWith(prefix)) {
            return null;
        }
        return header.substring(prefix.length()).trim();
    }

    @SuppressWarnings("unchecked")
    private AbstractAuthenticationToken buildAuth(HttpServletRequest request, Claims claims) {
        String userId = claims.getSubject();
        String username = claims.get(JwtTokenProvider.CLAIM_USERNAME, String.class);
        Object rawAuths = claims.get(JwtTokenProvider.CLAIM_AUTHORITIES);
        List<String> authorityStrings = (rawAuths instanceof List<?> list)
                ? list.stream().filter(Objects::nonNull).map(String::valueOf).toList()
                : List.of();
        List<GrantedAuthority> authorities = authorityStrings.stream()
                .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                .toList();
        UsernamePasswordAuthenticationToken token = new UsernamePasswordAuthenticationToken(
                new JwtPrincipal(userId, username),
                "[PROTECTED]",
                authorities
        );
        token.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        return token;
    }

    /**
     * Lightweight principal carrying the snowflake user id alongside the username.
     * Implements {@link com.stackrivet.common.security.AuthenticatedUserPrincipal}
     * so downstream code (audit, asset) reads the id through the typed contract —
     * the record's {@code userId()} accessor already satisfies the interface.
     */
    public record JwtPrincipal(String userId, String username)
            implements com.stackrivet.common.security.AuthenticatedUserPrincipal {
        @Override public String toString() { return username; }
    }
}
