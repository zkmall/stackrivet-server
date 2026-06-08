package com.stackrivet.audit.support;

import com.stackrivet.common.security.AuthenticatedUserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression guard for the audit {@code user_id=NULL} bug fixed by the
 * {@code fix-principal-id-resolution} change.
 *
 * <p>The audit module depends only on {@code stackrivet-common} (not on
 * {@code stackrivet-security} — that boundary is enforced by ArchUnit), so this
 * test models the JWT principal with a local stub implementing the same
 * {@link AuthenticatedUserPrincipal} contract the real {@code JwtPrincipal} does,
 * exercising the exact resolution branch production takes. The end-to-end path
 * through the real {@code JwtPrincipal} + {@code OperationLogAspect} is covered
 * by {@code AuditUserIdResolutionTest} in {@code stackrivet-app}.
 */
@DisplayName("PrincipalIdResolver · single typed-contract path, no reflection")
class PrincipalIdResolverTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    /** Mirrors security.JwtAuthFilter.JwtPrincipal — record implementing the contract. */
    record StubJwtPrincipal(String userId, String username) implements AuthenticatedUserPrincipal {
        @Override public String toString() { return username; }   // the toString trap that broke getName()
    }

    /** A principal that does NOT implement the contract — the original JwtPrincipal-record shape. */
    record PrincipalWithoutContract(String userId) {}

    @Test
    @DisplayName("AuthenticatedUserPrincipal → returns userId() (the fix · was NULL before)")
    void typed_contract_resolves() {
        var auth = new UsernamePasswordAuthenticationToken(
                new StubJwtPrincipal("U000000001", "admin"), "x",
                AuthorityUtils.createAuthorityList("asset:asset:list"));
        SecurityContextHolder.getContext().setAuthentication(auth);
        assertThat(PrincipalIdResolver.userId(auth)).isEqualTo("U000000001");
    }

    @Test
    @DisplayName("toString()=username does NOT leak into the id (regression for the getName() bug)")
    void tostring_username_does_not_become_id() {
        var auth = new UsernamePasswordAuthenticationToken(
                new StubJwtPrincipal("U000000001", "admin"), "x",
                AuthorityUtils.createAuthorityList("asset:asset:list"));
        assertThat(PrincipalIdResolver.userId(auth)).isNotEqualTo("admin");
    }

    @Test
    @DisplayName("principal not implementing the contract → null (the OLD JwtPrincipal-record shape)")
    void no_contract_returns_null() {
        var auth = new UsernamePasswordAuthenticationToken(
                new PrincipalWithoutContract("U000000001"), "x", AuthorityUtils.NO_AUTHORITIES);
        // This is exactly what the real JwtPrincipal looked like before it
        // implemented the interface: a record whose accessor is userId(), not
        // getId(). With no typed contract there is no resolvable id, so audit
        // logged user_id=NULL — the very bug this change closes. The fix is that
        // JwtPrincipal now implements the contract, so it no longer lands here.
        assertThat(PrincipalIdResolver.userId(auth)).isNull();
    }

    @Test
    @DisplayName("anonymous String principal → null")
    void anonymous_returns_null() {
        var auth = new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        assertThat(PrincipalIdResolver.userId(auth)).isNull();
    }

    @Test
    @DisplayName("null authentication → null")
    void null_auth_returns_null() {
        assertThat(PrincipalIdResolver.userId(null)).isNull();
    }
}
