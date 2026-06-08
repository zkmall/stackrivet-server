package com.stackrivet.security.userdetails;

import com.stackrivet.common.security.AuthenticatedUserPrincipal;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Concrete {@link UserDetails} backed by the system user directory.
 * Carries the snowflake id, username, password hash, status and granted
 * permission strings. Physical system schema knowledge stays outside security.
 *
 * <p>Also implements {@link AuthenticatedUserPrincipal} so the audit module can
 * resolve the caller id uniformly with the JWT path. This is the principal type
 * present only during the login authentication itself; every post-login request
 * carries a {@code JwtPrincipal} instead.
 */
public final class SrUserDetails implements UserDetails, AuthenticatedUserPrincipal {

    private final String id;
    private final String username;
    private final String passwordHash;
    private final boolean enabled;
    private final List<GrantedAuthority> authorities;

    public SrUserDetails(String id, String username, String passwordHash, boolean enabled,
                         List<GrantedAuthority> authorities) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.enabled = enabled;
        this.authorities = List.copyOf(authorities);
    }

    public String getId() { return id; }

    /** {@link AuthenticatedUserPrincipal} contract — aliases {@link #getId()}. */
    @Override public String userId() { return id; }

    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return username; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() { return authorities; }
    @Override public boolean isEnabled() { return enabled; }
    @Override public boolean isAccountNonExpired() { return enabled; }
    @Override public boolean isAccountNonLocked()  { return enabled; }
    @Override public boolean isCredentialsNonExpired() { return enabled; }
}
