package com.stackrivet.cli;

import com.stackrivet.cli.Diagnostics.Check;
import com.stackrivet.cli.Diagnostics.Status;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Diagnostics · doctor checks")
class DiagnosticsTest {

    @Test
    @DisplayName("Java < 21 is a FAIL")
    void java_below_21_fails() {
        List<Check> checks = Diagnostics.run(Map.of(), 17);
        assertThat(checks).anyMatch(c -> c.name().equals("java") && c.status() == Status.FAIL);
        assertThat(Diagnostics.hasFailure(checks)).isTrue();
    }

    @Test
    @DisplayName("local storage + Java 21 + DB host → no failures")
    void healthy_local() {
        List<Check> checks = Diagnostics.run(
                Map.of("STACKRIVET_STORAGE_TYPE", "local", "STACKRIVET_DB_HOST", "db.example.com"), 21);
        assertThat(Diagnostics.hasFailure(checks)).isFalse();
    }

    @Test
    @DisplayName("s3 selected without credentials → storage FAIL")
    void s3_without_creds_fails() {
        List<Check> checks = Diagnostics.run(Map.of("STACKRIVET_STORAGE_TYPE", "s3"), 21);
        assertThat(checks).anyMatch(c -> c.name().equals("storage") && c.status() == Status.FAIL);
        assertThat(Diagnostics.hasFailure(checks)).isTrue();
    }

    @Test
    @DisplayName("s3 selected with app env vars → storage OK")
    void s3_with_creds_passes() {
        List<Check> checks = Diagnostics.run(Map.of(
                "STACKRIVET_STORAGE_TYPE", "s3",
                "STACKRIVET_S3_ENDPOINT", "https://s3.example.com",
                "STACKRIVET_S3_ACCESS_KEY", "ak",
                "STACKRIVET_S3_SECRET_KEY", "sk"), 21);
        assertThat(checks).anyMatch(c -> c.name().equals("storage") && c.status() == Status.OK);
    }

    @Test
    @DisplayName("aliyun_oss selected with app env vars → storage OK")
    void aliyun_oss_with_creds_passes() {
        List<Check> checks = Diagnostics.run(Map.of(
                "STACKRIVET_STORAGE_TYPE", "aliyun_oss",
                "STACKRIVET_ALIYUN_OSS_ENDPOINT", "https://oss-cn-hangzhou.aliyuncs.com",
                "STACKRIVET_ALIYUN_OSS_ACCESS_KEY", "ak",
                "STACKRIVET_ALIYUN_OSS_SECRET_KEY", "sk"), 21);
        assertThat(checks).anyMatch(c -> c.name().equals("storage") && c.status() == Status.OK);
    }

    @Test
    @DisplayName("unset DB host is a WARN, not a FAIL")
    void db_host_unset_warns() {
        List<Check> checks = Diagnostics.run(Map.of("STACKRIVET_STORAGE_TYPE", "local"), 21);
        assertThat(checks).anyMatch(c -> c.name().equals("database") && c.status() == Status.WARN);
        assertThat(Diagnostics.hasFailure(checks)).isFalse();
    }
}
