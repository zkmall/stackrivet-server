package com.stackrivet.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;

import java.util.concurrent.Callable;

/**
 * Thin operator CLI for StackRivet (bundled separately from the application server). Subcommands
 * are added as they land; {@code doctor} is the first. Run with no subcommand to print usage.
 */
@Command(name = "stackrivet",
        mixinStandardHelpOptions = true,
        version = "StackRivet CLI 0.1.0",
        description = "Thin operator CLI for StackRivet.",
        subcommands = { DoctorCommand.class })
public class StackRivetCli implements Callable<Integer> {

    @Override
    public Integer call() {
        new CommandLine(this).usage(System.out);
        return 0;
    }

    public static void main(String[] args) {
        System.exit(new CommandLine(new StackRivetCli()).execute(args));
    }
}
