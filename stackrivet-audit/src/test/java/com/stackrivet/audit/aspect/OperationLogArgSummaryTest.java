package com.stackrivet.audit.aspect;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link OperationLogAspect#summarizeArg} masks secrets in request DTOs by record
 * component NAME, so a sensitive value is masked in full regardless of its content
 * (a comma-bearing password that the regex pass alone could not fully hide).
 */
@DisplayName("OperationLogAspect · structured arg summary")
class OperationLogArgSummaryTest {

    record LoginLike(String username, String password, String tenant) {}
    record Nested(String note, byte[] blob) {}

    @Test
    @DisplayName("record · sensitive component masked in full, neighbours kept")
    void recordMasksSensitiveComponentByName() {
        String out = OperationLogAspect.summarizeArg(new LoginLike("admin", "hunter,abc=def", "default"));
        assertThat(out).doesNotContain("hunter").doesNotContain("abc=def");
        assertThat(out).contains("username=admin");
        assertThat(out).contains("tenant=default");
        assertThat(out).contains("password=********");
    }

    @Test
    @DisplayName("record · non-sensitive components pass through (capped)")
    void recordKeepsNonSensitive() {
        String out = OperationLogAspect.summarizeArg(new Nested("hello", new byte[]{1, 2}));
        assertThat(out).contains("note=hello").contains("Nested[");
    }

    @Test
    @DisplayName("null and plain (non-record) args fall back to a capped toString")
    void nonRecordFallback() {
        assertThat(OperationLogAspect.summarizeArg(null)).isEqualTo("null");
        assertThat(OperationLogAspect.summarizeArg("plain-string")).isEqualTo("plain-string");
        assertThat(OperationLogAspect.summarizeArg("x".repeat(500))).hasSize(256);
    }
}
