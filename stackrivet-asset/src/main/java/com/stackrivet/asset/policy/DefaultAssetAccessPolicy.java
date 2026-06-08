package com.stackrivet.asset.policy;

import com.stackrivet.asset.entity.AssetEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Objects;

/**
 * Default {@link AssetAccessPolicy} shipped with Community.
 *
 * <p>Decision table:
 * <table>
 *   <tr><th>Condition</th><th>Result</th></tr>
 *   <tr><td>asset.visibility = "public"</td><td>allow (public assets bypass the gate)</td></tr>
 *   <tr><td>asset.ownerId = callerUserId</td><td>allow (the owner can always read)</td></tr>
 *   <tr><td>caller has "system:user:list" authority (super-admin proxy)</td><td>allow</td></tr>
 *   <tr><td>otherwise</td><td>deny</td></tr>
 * </table>
 *
 * <p>Tenant scoping is NOT enforced here — the upstream MyBatis-Plus tenant
 * interceptor already filters cross-tenant rows out of the SELECT, so this
 * policy never sees a foreign-tenant asset. If the row reaches this method,
 * the caller has already passed the tenant gate.
 */
@Component
public class DefaultAssetAccessPolicy implements AssetAccessPolicy {

    /** Super-admin proxy: anyone who can list system users can also read every asset within their tenant. */
    public static final String SUPER_ADMIN_AUTHORITY = "system:user:list";

    @Override
    public boolean canRead(AssetEntity asset, String callerUserId, Collection<? extends GrantedAuthority> authorities) {
        if (asset == null) return false;
        if ("public".equalsIgnoreCase(asset.getVisibility())) return true;
        if (Objects.equals(asset.getOwnerId(), callerUserId)) return true;
        if (authorities != null) {
            for (GrantedAuthority a : authorities) {
                if (SUPER_ADMIN_AUTHORITY.equals(a.getAuthority())) return true;
            }
        }
        return false;
    }
}
