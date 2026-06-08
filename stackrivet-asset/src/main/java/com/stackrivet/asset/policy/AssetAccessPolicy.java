package com.stackrivet.asset.policy;

import com.stackrivet.asset.entity.AssetEntity;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;

/**
 * gate · {@code "private files require permission check before signed URL"}.
 *
 * <p>Business modules can register additional {@code @Component} strategies that
 * answer for their own {@code biz_type} (e.g. ticket-attachment policy checks
 * the ticket's assignee + watchers). The default impl handles the common cases:
 * owner-yes, super-admin-yes, public-asset-always-yes.
 *
 * <p>Implementations MUST be side-effect-free — they receive a read-only asset
 * row and the caller's identity / authorities, and return a boolean. The
 * service layer is responsible for translating {@code false} into either
 * 403 or 404 depending on what the caller is allowed to know about row existence.
 */
public interface AssetAccessPolicy {

    /**
     * @return {@code true} iff the caller is allowed to download / fetch metadata
     *         for the given asset. {@code false} = deny (the caller MUST NOT
     *         learn whether the row exists from the response).
     */
    boolean canRead(AssetEntity asset, String callerUserId, Collection<? extends GrantedAuthority> authorities);
}
