package com.stackrivet.cli;

import picocli.CommandLine.Command;

import java.util.List;
import java.util.concurrent.Callable;

/**
 * {@code stackrivet doctor} — prints environment / configuration checks and exits non-zero if any
 * check FAILs, so it is usable as a pre-flight gate in deploy scripts.
 */
@Command(name = "doctor", description = "Check environment + configuration sanity.")
public class DoctorCommand implements Callable<Integer> {

    @Override
    public Integer call() {
        int javaMajor = Runtime.version().feature();
        List<Diagnostics.Check> checks = Diagnostics.run(System.getenv(), javaMajor);
        for (Diagnostics.Check c : checks) {
            String mark = switch (c.status()) {
                case OK -> "OK  ";
                case WARN -> "WARN";
                case FAIL -> "FAIL";
            };
            System.out.printf("  [%s] %-10s %s%n", mark, c.name(), c.detail());
        }
        boolean failed = Diagnostics.hasFailure(checks);
        System.out.println(failed ? "doctor: FAIL" : "doctor: OK");
        return failed ? 1 : 0;
    }
}
