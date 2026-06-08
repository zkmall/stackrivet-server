package com.stackrivet.audit.support;

import com.stackrivet.common.security.AuthenticatedUserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Decouples the audit module from any specific principal implementation shipped
 * by {@code stackrivet-security} (or future drop-in replacements) via the typed
 * {@link AuthenticatedUserPrincipal} contract, which lives in the
 * dependency-graph leaf {@code stackrivet-common} so audit can depend on it
 * without importing a business module.
 *
 * <p>Resolution has a single path: if the authentication principal implements
 * {@link AuthenticatedUserPrincipal}, its {@code userId()} is the id; any other
 * principal (the anonymous {@code String}, or a type that does not implement the
 * contract) has no real user id. This is deliberately <em>not</em> reflective —
 * a principal that must be auditable has to implement the contract, so the id is
 * resolvable at compile time instead of by an accessor-name guess (the
 * accessor-name guess is exactly what produced the original bug).
 *
 * <p>History: before {@link AuthenticatedUserPrincipal} existed, this resolver
 * used reflection ({@code getMethod("getId")}) as its only strategy. That
 * silently returned {@code null} for the JWT principal record (whose accessor is
 * {@code userId()}, not {@code getId()}), so every JWT-authenticated operation
 * logged {@code user_id=NULL}, breaking audit traceability; that is now fixed.
 */
public final class PrincipalIdResolver {

    private PrincipalIdResolver() {}

    public static Authentication currentAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    /**
     * @return the authenticated principal's id when accessible, otherwise null
     */
    public static String userId(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth.getPrincipal() == null) return null;
        Object principal = auth.getPrincipal();
        // The typed contract is the single resolution path. It covers JwtPrincipal
        // (post-login requests) and SrUserDetails (the login authentication itself).
        // Anything else — the anonymous "anonymousUser" String, or any principal
        // that does not implement the contract — has no real user id by definition.
        if (principal instanceof AuthenticatedUserPrincipal p) {
            return p.userId();
        }
        return null;
    }

    /**
     * @return {@code auth.getName()} when available, otherwise null
     */
    public static String username(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) return null;
        String name = auth.getName();
        // Spring inserts "anonymousUser" for unauthenticated requests when the
        // anonymous filter is in the chain.
        return "anonymousUser".equals(name) ? null : name;
    }
}
