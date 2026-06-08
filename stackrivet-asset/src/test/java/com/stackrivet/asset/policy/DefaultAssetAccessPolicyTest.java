package com.stackrivet.asset.policy;

import com.stackrivet.asset.entity.AssetEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DefaultAssetAccessPolicy · decision table")
class DefaultAssetAccessPolicyTest {

    final DefaultAssetAccessPolicy policy = new DefaultAssetAccessPolicy();

    @Test
    @DisplayName("public asset · anyone can read · authorities ignored")
    void public_asset_allows_anyone() {
        AssetEntity pub = asset("U000000001", "public");
        assertThat(policy.canRead(pub, "U000000999", List.of())).isTrue();
    }

    @Test
    @DisplayName("private asset · owner can read")
    void owner_can_read() {
        AssetEntity priv = asset("U000000001", "private");
        assertThat(policy.canRead(priv, "U000000001", List.of())).isTrue();
    }

    @Test
    @DisplayName("private asset · non-owner without super-admin authority is denied")
    void other_user_denied() {
        AssetEntity priv = asset("U000000001", "private");
        assertThat(policy.canRead(priv, "U000000002", List.of())).isFalse();
    }

    @Test
    @DisplayName("private asset · caller with system:user:list authority allowed (super-admin proxy)")
    void super_admin_allowed() {
        AssetEntity priv = asset("U000000001", "private");
        List<GrantedAuthority> superAdmin = List.of(new SimpleGrantedAuthority("system:user:list"));
        assertThat(policy.canRead(priv, "U000000999", superAdmin)).isTrue();
    }

    @Test
    @DisplayName("private asset · caller with unrelated authority still denied")
    void unrelated_authority_denied() {
        AssetEntity priv = asset("U000000001", "private");
        List<GrantedAuthority> unrelated = List.of(new SimpleGrantedAuthority("audit:operation:list"));
        assertThat(policy.canRead(priv, "U000000999", unrelated)).isFalse();
    }

    @Test
    @DisplayName("null asset → never allow (defensive)")
    void null_asset_denied() {
        assertThat(policy.canRead(null, "U000000001", List.of())).isFalse();
    }

    @Test
    @DisplayName("null authorities collection does not NPE")
    void null_authorities_safe() {
        AssetEntity priv = asset("U000000001", "private");
        assertThat(policy.canRead(priv, "U000000002", null)).isFalse();
        // owner still wins even if authorities=null
        assertThat(policy.canRead(priv, "U000000001", null)).isTrue();
    }

    private AssetEntity asset(String ownerId, String visibility) {
        AssetEntity e = new AssetEntity();
        e.setOwnerId(ownerId);
        e.setVisibility(visibility);
        return e;
    }
}
