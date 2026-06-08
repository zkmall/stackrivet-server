package com.stackrivet.app.security;

import com.stackrivet.security.config.PasswordEncoderConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Locks in the property {@link BootstrapAdminPasswordValidator} relies on: the seed password
 * stackrivet2026 is detected by {@code matches()}, not by comparing against one fixed hash. BCrypt is
 * salted, so re-setting the admin back to stackrivet2026 produces a different hash — an equals-check
 * against a frozen seed hash would miss it and let the weak credential survive the prod fail-fast.
 */
@DisplayName("Bootstrap admin seed-password detection · salt-independent")
class BootstrapAdminSeedDetectionTest {

    /** The exact hash shipped by the consolidated baseline seed_admin section (un-prefixed BCrypt). */
    private static final String V002_SEED_HASH =
            "$2a$10$yXLvM/thI8PkbQp5aodYg.xMRhK05.FYdVjnMlMGHRwOOUCcCmrAC";

    private final PasswordEncoder encoder = new PasswordEncoderConfig().passwordEncoder();

    @Test
    @DisplayName("the original un-prefixed seed hash verifies stackrivet2026")
    void seedHash_matches() {
        assertThat(encoder.matches(BootstrapAdminPasswordValidator.SEED_PASSWORD, V002_SEED_HASH)).isTrue();
    }

    @Test
    @DisplayName("a freshly re-encoded stackrivet2026 (new salt, different bytes) STILL verifies — equals() would miss it")
    void reEncodedSeed_matches_evenThoughHashDiffers() {
        String reEncoded = encoder.encode(BootstrapAdminPasswordValidator.SEED_PASSWORD);
        assertThat(reEncoded).isNotEqualTo(V002_SEED_HASH); // salt makes the hash different
        assertThat(encoder.matches(BootstrapAdminPasswordValidator.SEED_PASSWORD, reEncoded)).isTrue();
    }

    @Test
    @DisplayName("a genuinely rotated password does not verify as the seed")
    void rotatedPassword_doesNotMatch() {
        String rotated = encoder.encode("a-properly-rotated-secret");
        assertThat(encoder.matches(BootstrapAdminPasswordValidator.SEED_PASSWORD, rotated)).isFalse();
    }
}
