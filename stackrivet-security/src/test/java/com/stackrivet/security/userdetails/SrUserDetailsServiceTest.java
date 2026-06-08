package com.stackrivet.security.userdetails;

import com.stackrivet.common.system.AuthUser;
import com.stackrivet.common.system.SystemUserDirectory;
import com.stackrivet.common.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the multitenant login lookup (fix-multitenant-login):
 * SrUserDetailsService must scope the user query to the tenant on TenantContext,
 * defaulting to "default" when none is set.
 */
@ExtendWith(MockitoExtension.class)
class SrUserDetailsServiceTest {

    @Mock
    SystemUserDirectory users;

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    private void stubUser() {
        AuthUser row = new AuthUser(
                "U000000001", "alice", "$2a$10$abcdefghijklmnopqrstuv", "active", false);
        lenient().when(users.findAuthUser("alice", "qa")).thenReturn(Optional.of(row));
        lenient().when(users.findAuthUser("alice", "default")).thenReturn(Optional.of(row));
        lenient().when(users.findPermissions("U000000001"))
                .thenReturn(List.of("system:user:list"));
    }

    @Test
    @DisplayName("explicit tenant on TenantContext scopes the user lookup")
    void resolves_within_explicit_tenant() {
        stubUser();
        TenantContext.set("qa");

        UserDetails details = new SrUserDetailsService(users).loadUserByUsername("alice");

        assertThat(details.getUsername()).isEqualTo("alice");
        // the lookup bound tenant 'qa' (not the literal 'default')
        verify(users).findAuthUser("alice", "qa");
    }

    @Test
    @DisplayName("no TenantContext → falls back to the default tenant (single-tenant behavior)")
    void falls_back_to_default_tenant() {
        stubUser();
        // TenantContext intentionally not set

        new SrUserDetailsService(users).loadUserByUsername("alice");

        verify(users).findAuthUser("alice", "default");
    }

    @Test
    @DisplayName("user absent in the requested tenant → UsernameNotFoundException")
    void wrong_tenant_not_found() {
        TenantContext.set("qa");
        when(users.findAuthUser("ghost", "qa")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new SrUserDetailsService(users).loadUserByUsername("ghost"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
