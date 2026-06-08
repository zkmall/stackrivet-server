package com.stackrivet.security.userdetails;

import com.stackrivet.common.status.EntityStatus;
import com.stackrivet.common.system.AuthUser;
import com.stackrivet.common.system.SystemUserDirectory;
import com.stackrivet.common.tenant.TenantContext;
import com.stackrivet.security.jwt.JwtTokenProvider;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Loads authentication principals through the system-owned user directory SPI.
 *
 * <p>Auth policy stays in security; physical system schema knowledge lives
 * behind the {@link SystemUserDirectory} implementation in the system module.
 */
@Service
public class SrUserDetailsService implements UserDetailsService {

    private final SystemUserDirectory users;

    public SrUserDetailsService(SystemUserDirectory users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        // Tenant is set on TenantContext by AuthServiceImpl.login before authentication
        // (from the login request, defaulting to "default"). Read it here so the user
        // lookup is scoped to the requested tenant; fall back to the default tenant for
        // any caller that did not set a tenant (preserves single-tenant behavior).
        String tenant = TenantContext.get();
        if (tenant == null || tenant.isBlank()) {
            tenant = JwtTokenProvider.DEFAULT_TENANT;
        }
        AuthUser row = users.findAuthUser(username, tenant)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        if (row.deleted() || !EntityStatus.isActive(row.status())) {
            throw new UsernameNotFoundException("User disabled or deleted: " + username);
        }

        List<String> permissions = users.findPermissions(row.id());
        List<GrantedAuthority> authorities = permissions.stream()
                .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                .toList();

        return new SrUserDetails(row.id(), row.username(), row.passwordHash(), true, authorities);
    }
}
