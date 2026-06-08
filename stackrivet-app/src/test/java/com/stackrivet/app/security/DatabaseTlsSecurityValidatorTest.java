package com.stackrivet.app.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("DatabaseTlsSecurityValidator")
class DatabaseTlsSecurityValidatorTest {

    private static final String SECURE_MYSQL =
            "jdbc:mysql://h:3306/db?serverTimezone=UTC&sslMode=VERIFY_CA";
    private static final String LEGACY_INSECURE_MYSQL =
            "jdbc:mysql://h:3306/db?useSSL=true&requireSSL=false&verifyServerCertificate=false&allowPublicKeyRetrieval=true";

    @Nested
    @DisplayName("findInsecureTlsSettings · rule set")
    class Rules {

        @Test
        @DisplayName("MySQL sslMode=VERIFY_CA → no problems")
        void mysqlVerifyCa_clean() {
            assertThat(DatabaseTlsSecurityValidator.findInsecureTlsSettings(SECURE_MYSQL)).isEmpty();
        }

        @Test
        @DisplayName("MySQL VERIFY_IDENTITY → no problems")
        void mysqlVerifyIdentity_clean() {
            assertThat(DatabaseTlsSecurityValidator.findInsecureTlsSettings(
                    "jdbc:mysql://h/db?sslMode=VERIFY_IDENTITY")).isEmpty();
        }

        @Test
        @DisplayName("the old aliyun URL flags every insecure marker")
        void legacyInsecure_flagged() {
            assertThat(DatabaseTlsSecurityValidator.findInsecureTlsSettings(LEGACY_INSECURE_MYSQL))
                    .anyMatch(p -> p.contains("allowPublicKeyRetrieval"))
                    .anyMatch(p -> p.toLowerCase().contains("not verified") || p.contains("disabled"));
        }

        @Test
        @DisplayName("MySQL sslMode=REQUIRED (encrypted, unverified) is flagged")
        void mysqlRequired_flagged() {
            assertThat(DatabaseTlsSecurityValidator.findInsecureTlsSettings(
                    "jdbc:mysql://h/db?sslMode=REQUIRED")).isNotEmpty();
        }

        @Test
        @DisplayName("allowPublicKeyRetrieval=true alone is flagged even with VERIFY_CA")
        void allowPublicKeyRetrieval_flagged() {
            assertThat(DatabaseTlsSecurityValidator.findInsecureTlsSettings(
                    "jdbc:mysql://h/db?sslMode=VERIFY_CA&allowPublicKeyRetrieval=true"))
                    .anyMatch(p -> p.contains("allowPublicKeyRetrieval"));
        }

        @Test
        @DisplayName("PostgreSQL verify-full → no problems; plain ssl is flagged")
        void postgres() {
            assertThat(DatabaseTlsSecurityValidator.findInsecureTlsSettings(
                    "jdbc:postgresql://h/db?sslmode=verify-full")).isEmpty();
            assertThat(DatabaseTlsSecurityValidator.findInsecureTlsSettings(
                    "jdbc:postgresql://h/db?ssl=true")).isNotEmpty();
        }

        @Test
        @DisplayName("a later duplicate sslMode wins — VERIFY_CA then DISABLED is flagged, not passed")
        void duplicateSslMode_lastWins() {
            // a substring scan would match the verify-ca text and wave this through; effective parse
            // resolves sslMode to the LAST value (DISABLED) and flags the unverified connection.
            assertThat(DatabaseTlsSecurityValidator.findInsecureTlsSettings(
                    "jdbc:mysql://h/db?sslMode=VERIFY_CA&sslMode=DISABLED"))
                    .anyMatch(p -> p.contains("not verified"));
            // the benign reverse order (DISABLED then VERIFY_CA) is correctly clean
            assertThat(DatabaseTlsSecurityValidator.findInsecureTlsSettings(
                    "jdbc:mysql://h/db?sslMode=DISABLED&sslMode=VERIFY_CA")).isEmpty();
        }
    }

    @Nested
    @DisplayName("validate · profile-aware fail-fast")
    class Validate {

        private Environment env(String[] profiles, String url, boolean allowInsecure) {
            Environment e = mock(Environment.class);
            when(e.getActiveProfiles()).thenReturn(profiles);
            when(e.getProperty("spring.datasource.url", "")).thenReturn(url);
            when(e.getProperty(eq("stackrivet.security.allow-insecure-db-tls"),
                    eq(Boolean.class), eq(false))).thenReturn(allowInsecure);
            return e;
        }

        @Test
        @DisplayName("production profile + insecure URL → refuses to start")
        void prodInsecure_throws() {
            var validator = new DatabaseTlsSecurityValidator(
                    env(new String[]{"aliyun"}, LEGACY_INSECURE_MYSQL, false));
            assertThatThrownBy(validator::validate)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("does not verify the server certificate");
        }

        @Test
        @DisplayName("production profile + secure URL → starts")
        void prodSecure_ok() {
            var validator = new DatabaseTlsSecurityValidator(
                    env(new String[]{"aliyun"}, SECURE_MYSQL, false));
            assertThatCode(validator::validate).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("dev profile + insecure URL → warns, does not throw")
        void devInsecure_warnsOnly() {
            var validator = new DatabaseTlsSecurityValidator(
                    env(new String[]{"dev"}, LEGACY_INSECURE_MYSQL, false));
            assertThatCode(validator::validate).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("production + insecure + explicit override → starts with a warning")
        void prodInsecureOverride_ok() {
            var validator = new DatabaseTlsSecurityValidator(
                    env(new String[]{"aliyun"}, LEGACY_INSECURE_MYSQL, true));
            assertThatCode(validator::validate).doesNotThrowAnyException();
        }
    }
}
