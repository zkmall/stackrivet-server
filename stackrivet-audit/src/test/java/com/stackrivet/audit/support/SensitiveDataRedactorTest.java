package com.stackrivet.audit.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SensitiveDataRedactor}. Verifies the four key patterns
 * required by (password / token / secret / captcha) plus truncation and
 * null-safety.
 */
@DisplayName("SensitiveDataRedactor · regex + truncation")
class SensitiveDataRedactorTest {

    @Test
    @DisplayName("password JSON value masked")
    void password_masked_json() {
        String in = "{\"username\":\"admin\",\"password\":\"hunter2\"}";
        String out = SensitiveDataRedactor.redact(in);
        assertThat(out).doesNotContain("hunter2");
        assertThat(out).contains("password");
        assertThat(out).contains(SensitiveDataRedactor.MASK);
    }

    @Test
    @DisplayName("token query-string value masked")
    void token_masked_query_string() {
        String in = "accessToken=eyJhbGciOiJIUzI1NiJ9.payload.signature&user=admin";
        String out = SensitiveDataRedactor.redact(in);
        assertThat(out).doesNotContain("eyJhbGciOiJIUzI1NiJ9");
        assertThat(out).contains("accessToken");
    }

    @Test
    @DisplayName("secret loose form masked")
    void secret_loose_masked() {
        String in = "secret = topsecretvalue";
        String out = SensitiveDataRedactor.redact(in);
        assertThat(out).doesNotContain("topsecretvalue");
    }

    @Test
    @DisplayName("captcha value masked")
    void captcha_masked() {
        String in = "captcha:ABC123,clientId:web";
        String out = SensitiveDataRedactor.redact(in);
        assertThat(out).doesNotContain("ABC123");
        assertThat(out).contains("clientId");
        assertThat(out).contains("web"); // non-sensitive key untouched
    }

    @Test
    @DisplayName("case-insensitive matching")
    void case_insensitive() {
        String in = "PASSWORD=hunter2";
        String out = SensitiveDataRedactor.redact(in);
        assertThat(out).doesNotContain("hunter2");
    }

    @Test
    @DisplayName("non-sensitive content untouched")
    void non_sensitive_pass_through() {
        String in = "{\"username\":\"admin\",\"role\":\"admin\"}";
        String out = SensitiveDataRedactor.redact(in);
        assertThat(out).isEqualTo(in);
    }

    @Test
    @DisplayName("truncate caps to 512 chars")
    void truncate_to_max() {
        String big = "x".repeat(10_000);
        String out = SensitiveDataRedactor.truncate(big);
        assertThat(out).hasSize(SensitiveDataRedactor.MAX_LEN);
        assertThat(out.charAt(0)).isEqualTo('x');
    }

    @Test
    @DisplayName("truncate(s, maxLen) caps to an explicit width")
    void truncate_to_explicit_length() {
        String big = "y".repeat(1_000);
        assertThat(SensitiveDataRedactor.truncate(big, SensitiveDataRedactor.ERROR_MESSAGE_MAX_LEN)).hasSize(255);
        assertThat(SensitiveDataRedactor.truncate(big, SensitiveDataRedactor.MAX_LEN)).hasSize(512);
        assertThat(SensitiveDataRedactor.truncate("short", 255)).isEqualTo("short");
        assertThat(SensitiveDataRedactor.truncate(null, 255)).isNull();
    }

    @Test
    @DisplayName("regression: a 256-511 char error message is capped to the varchar(255) column")
    void error_message_fits_column_width() {
        // A message in the 256-511 range passes the 512 MAX_LEN cap yet would
        // overflow sr_audit_operation_log.error_message varchar(255) on insert.
        String msg = "IllegalStateException: " + "e".repeat(400); // length 423: > 255, < 512
        String capped = SensitiveDataRedactor.truncate(msg, SensitiveDataRedactor.ERROR_MESSAGE_MAX_LEN);
        assertThat(SensitiveDataRedactor.ERROR_MESSAGE_MAX_LEN).isEqualTo(255);
        assertThat(capped).hasSize(255);
    }

    @Test
    @DisplayName("redact also truncates")
    void redact_truncates() {
        String big = "{\"password\":\"" + "x".repeat(2000) + "\"}";
        String out = SensitiveDataRedactor.redact(big);
        assertThat(out).hasSizeLessThanOrEqualTo(SensitiveDataRedactor.MAX_LEN);
        assertThat(out).doesNotContain("xxxxxxxx".repeat(10));
    }

    @Test
    @DisplayName("null in null out")
    void null_safe() {
        assertThat(SensitiveDataRedactor.redact(null)).isNull();
        assertThat(SensitiveDataRedactor.truncate(null)).isNull();
        assertThat(SensitiveDataRedactor.redact(null, 100)).isNull();
    }

    // ───────────────────── redaction completeness ─────────────────────

    @Test
    @DisplayName("Java record toString · password field masked, other fields kept")
    void record_toString_password_masked() {
        // formatArgs() captures controller args via toString(); a record renders as
        // Name[field=value, field2=value2].
        String in = "UserCreateRequest[username=alice, password=hunter2, email=a@x.test]";
        String out = SensitiveDataRedactor.redact(in);
        assertThat(out).doesNotContain("hunter2");
        assertThat(out).contains("username=alice");
        assertThat(out).contains("email=a@x.test");
        assertThat(out).contains(SensitiveDataRedactor.MASK);
    }

    @Test
    @DisplayName("quoted secret containing spaces is masked in FULL (no tail leak)")
    void quoted_value_with_spaces_fully_masked() {
        // A value with internal spaces (a passphrase) must be masked end to end,
        // not only up to its first space.
        String in = "{\"password\":\"my secret pass phrase\"}";
        String out = SensitiveDataRedactor.redact(in);
        assertThat(out).doesNotContain("secret");
        assertThat(out).doesNotContain("phrase");
        assertThat(out).contains("password");
        assertThat(out).contains(SensitiveDataRedactor.MASK);
    }

    @Test
    @DisplayName("unquoted multi-word secret masked up to the next field, comma terminator kept")
    void unquoted_multiword_value_masked_to_comma() {
        String in = "password=my pass phrase, tenant=default";
        String out = SensitiveDataRedactor.redact(in);
        assertThat(out).doesNotContain("phrase");
        assertThat(out).contains("tenant=default"); // boundary respected, neighbour intact
    }

    @Test
    @DisplayName("secret value containing a comma — first segment masked")
    void value_with_comma_first_segment_masked() {
        String in = "{\"token\":\"abc,def\"}";
        String out = SensitiveDataRedactor.redact(in);
        // Quoted: whole "abc,def" masked. Either way the leading segment never leaks.
        assertThat(out).doesNotContain("abc");
        assertThat(out).contains("token");
    }

    @Test
    @DisplayName("unquoted secret with an inner comma is masked in FULL (no tail leak past the comma)")
    void unquoted_value_with_inner_comma_fully_masked() {
        // The value's own comma is not a field boundary, so the whole secret is masked.
        assertThat(SensitiveDataRedactor.redact("password=hunter,beta")).doesNotContain("beta");
        // A real following field (", tenant=") still terminates the value.
        String out = SensitiveDataRedactor.redact("password=hunter,beta, tenant=default");
        assertThat(out).doesNotContain("hunter").doesNotContain("beta");
        assertThat(out).contains("tenant=default");
    }

    @Test
    @DisplayName("record toString with a comma-bearing password — neighbours kept, secret fully masked")
    void record_toString_comma_password_masked() {
        String in = "LoginRequest[username=admin, password=hunter,beta, tenant=default]";
        String out = SensitiveDataRedactor.redact(in);
        assertThat(out).doesNotContain("hunter").doesNotContain("beta");
        assertThat(out).contains("username=admin");
        assertThat(out).contains("tenant=default");
    }

    @Test
    @DisplayName("broadened key allow-list · privateKey / api_key / ssn masked")
    void broadened_keys_masked() {
        assertThat(SensitiveDataRedactor.redact("{\"privateKey\":\"RSAPRIV\"}")).doesNotContain("RSAPRIV");
        assertThat(SensitiveDataRedactor.redact("api_key=AKIA123DEADBEEF")).doesNotContain("AKIA123DEADBEEF");
        assertThat(SensitiveDataRedactor.redact("ssn=123-45-6789")).doesNotContain("123-45-6789");
        assertThat(SensitiveDataRedactor.redact("credential=topsecret")).doesNotContain("topsecret");
    }

    @Test
    @DisplayName("exception stack digest · embedded password in a cause message is redacted")
    void stack_digest_embedded_secret_redacted() {
        // Mirrors AuditExceptionSpiImpl.captureStackDigest -> redact(text, 2048).
        String stack = "java.lang.IllegalStateException: rejected password=hunter2\n"
                + "\tat com.stackrivet.foo.Bar.baz(Bar.java:42)\n"
                + "\tat com.stackrivet.foo.Qux.run(Qux.java:7)\n";
        String out = SensitiveDataRedactor.redact(stack, 2048);
        assertThat(out).doesNotContain("hunter2");
        assertThat(out).contains("Bar.java:42");          // stack frames preserved
        assertThat(out).hasSizeLessThanOrEqualTo(2048);
    }

    @Test
    @DisplayName("redact(s, maxLen) masks the secret and honours the explicit width")
    void redact_with_explicit_maxlen() {
        // (1) masking collapses even a 1 000-char secret value down to the mask.
        String masked = SensitiveDataRedactor.redact("password=" + "x".repeat(1000));
        assertThat(masked).isEqualTo("password=" + SensitiveDataRedactor.MASK);

        // (2) the explicit cap is applied to whatever remains (long non-secret body).
        String capped = SensitiveDataRedactor.redact("y".repeat(1000), SensitiveDataRedactor.ERROR_MESSAGE_MAX_LEN);
        assertThat(capped).hasSize(255);
    }
}
