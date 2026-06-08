package com.stackrivet.system.auth;

import com.stackrivet.common.system.AuthUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("JdbcSystemUserDirectory")
class JdbcSystemUserDirectoryTest {

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final JdbcSystemUserDirectory directory = new JdbcSystemUserDirectory(jdbc);

    @Test
    @DisplayName("findAuthUser · maps user row and binds tenant")
    void findAuthUser_mapsRow() {
        when(jdbc.queryForMap(anyString(), eq("admin"), eq("default"))).thenReturn(Map.of(
                "id", "U1",
                "username", "admin",
                "password_hash", "{bcrypt}hash",
                "status", "active",
                "deleted", 0
        ));

        AuthUser user = directory.findAuthUser("admin", "default").orElseThrow();

        assertThat(user.id()).isEqualTo("U1");
        assertThat(user.username()).isEqualTo("admin");
        assertThat(user.passwordHash()).isEqualTo("{bcrypt}hash");
        assertThat(user.deleted()).isFalse();
        verify(jdbc).queryForMap(anyString(), eq("admin"), eq("default"));
    }

    @Test
    @DisplayName("findAuthUser · empty row becomes Optional.empty")
    void findAuthUser_empty() {
        when(jdbc.queryForMap(anyString(), eq("ghost"), eq("default")))
                .thenThrow(new EmptyResultDataAccessException(1));

        assertThat(directory.findAuthUser("ghost", "default")).isEmpty();
    }

    @Test
    @DisplayName("findProfile · maps nullable profile columns")
    void findProfile_mapsNullableColumns() {
        Map<String, Object> row = new HashMap<>();
        row.put("id", "U1");
        row.put("username", "admin");
        row.put("nickname", "Administrator");
        row.put("email", null);
        row.put("avatar_asset_id", null);
        when(jdbc.queryForMap(anyString(), eq("U1"))).thenReturn(row);

        var profile = directory.findProfile("U1").orElseThrow();

        assertThat(profile.nickname()).isEqualTo("Administrator");
        assertThat(profile.email()).isNull();
        assertThat(profile.avatarAssetId()).isNull();
    }

    @Test
    @DisplayName("recordLastLogin · delegates update with bound params")
    void recordLastLogin() {
        LocalDateTime now = LocalDateTime.parse("2026-05-30T22:50:00");

        directory.recordLastLogin("U1", now);

        verify(jdbc).update(anyString(), eq(now), eq("U1"));
    }

    @Test
    @DisplayName("findPermissions and role scopes delegate to SQL owner")
    void listMethodsDelegate() {
        when(jdbc.queryForList(anyString(), eq(String.class), eq("U1")))
                .thenReturn(List.of("system:user:list"))
                .thenReturn(List.of("all"));

        assertThat(directory.findPermissions("U1")).containsExactly("system:user:list");
        assertThat(directory.findRoleDataScopeCodes("U1")).containsExactly("all");
    }
}
