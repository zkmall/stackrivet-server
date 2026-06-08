package com.stackrivet.cli;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pure environment / configuration sanity checks for the {@code doctor} command — no I/O, so it
 * is fully unit-testable. The picocli command supplies the real environment ({@code System.getenv})
 * and the running Java major version.
 */
public final class Diagnostics {

    public enum Status { OK, WARN, FAIL }

    public record Check(String name, Status status, String detail) {}

    private Diagnostics() {}

    public static List<Check> run(Map<String, String> env, int javaMajor) {
        List<Check> checks = new ArrayList<>();

        checks.add(javaMajor >= 21
                ? new Check("java", Status.OK, "Java " + javaMajor)
                : new Check("java", Status.FAIL, "Java " + javaMajor + " < 21 (StackRivet targets JDK 21)"));

        String storage = env.getOrDefault("STACKRIVET_STORAGE_TYPE", "local").toLowerCase();
        switch (storage) {
            case "local" -> checks.add(new Check("storage", Status.OK, "local filesystem"));
            case "s3" -> checks.add(storageCheck(env, storage, "STACKRIVET_S3"));
            case "aliyun_oss" -> checks.add(storageCheck(env, storage, "STACKRIVET_ALIYUN_OSS"));
            default -> checks.add(new Check("storage", Status.FAIL, "unknown storage-type '" + storage + "'"));
        }

        checks.add(notBlank(env.get("STACKRIVET_DB_HOST"))
                ? new Check("database", Status.OK, "DB host configured")
                : new Check("database", Status.WARN, "STACKRIVET_DB_HOST unset (will use the profile default)"));

        return checks;
    }

    public static boolean hasFailure(List<Check> checks) {
        return checks.stream().anyMatch(c -> c.status() == Status.FAIL);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static Check storageCheck(Map<String, String> env, String storage, String prefix) {
        boolean complete = notBlank(env.get(prefix + "_ENDPOINT"))
                && notBlank(env.get(prefix + "_ACCESS_KEY"))
                && notBlank(env.get(prefix + "_SECRET_KEY"));
        return complete
                ? new Check("storage", Status.OK, storage + " endpoint + credentials present")
                : new Check("storage", Status.FAIL,
                        storage + " selected but " + prefix + "_ENDPOINT/ACCESS_KEY/SECRET_KEY incomplete");
    }
}
