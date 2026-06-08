package com.stackrivet.security.jwt;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Round-trip contract for the data-scope JWT claims (data-permission spec). Proves the
 * mint side: the 6-arg access token carries {@code dept_id} + {@code data_scope}, the
 * legacy 4-arg overload fails closed to {@code self}, and a null dept omits the claim.
 * The signed claims are then re-hydrated into {@code DataScopeContext} by {@code JwtAuthFilter}
 * exactly as the sibling {@code tenant_id} claim is (same filter, proven by AuthFlowIT /
 * CrossTenantIsolationIT).
 */
@DisplayName("JwtTokenProvider · data-scope claims round-trip")
class JwtTokenProviderDataScopeTest {

    private final JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties());

    @Test
    @DisplayName("the 6-arg access token carries dept_id + data_scope")
    void access_token_carries_scope_claims() {
        String token = provider.issueAccessToken(
                "U1", "alice", "default", "D1", "dept_tree", List.of("system:user:list"));
        Claims claims = provider.parse(token);
        assertThat(claims.getSubject()).isEqualTo("U1");
        assertThat(claims.get(JwtTokenProvider.CLAIM_DEPT_ID, String.class)).isEqualTo("D1");
        assertThat(claims.get(JwtTokenProvider.CLAIM_DATA_SCOPE, String.class)).isEqualTo("dept_tree");
    }

    @Test
    @DisplayName("the legacy 4-arg overload fails closed to scope 'self', no dept")
    void legacy_overload_defaults_self() {
        String token = provider.issueAccessToken("U1", "alice", "default", List.of());
        Claims claims = provider.parse(token);
        assertThat(claims.get(JwtTokenProvider.CLAIM_DATA_SCOPE, String.class)).isEqualTo("self");
        assertThat(claims.get(JwtTokenProvider.CLAIM_DEPT_ID, String.class)).isNull();
    }

    @Test
    @DisplayName("a null dept omits the dept_id claim (a user with no department)")
    void null_dept_omits_claim() {
        String token = provider.issueAccessToken("U1", "alice", "default", null, "all", List.of());
        Claims claims = provider.parse(token);
        assertThat(claims.get(JwtTokenProvider.CLAIM_DEPT_ID, String.class)).isNull();
        assertThat(claims.get(JwtTokenProvider.CLAIM_DATA_SCOPE, String.class)).isEqualTo("all");
    }
}
