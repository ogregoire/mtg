package be.imgn.mtg.cli;

import java.util.List;

/**
 * A command of {@code ./mtg}. To add one, implement this interface and contribute the class with {@code @IntoMap(value
 * = Command.class, key = "<name>")}.
 */
public interface Command {
    /** The exit code of a command that did what it was asked. */
    int SUCCESS = 0;

    /** The exit code of a command that failed, or of a check that found a problem. */
    int FAILURE = 1;

    /** The exit code of a command that was called wrongly. */
    int USAGE = 2;

    /**
     * Returns when to use the command, on one line.
     *
     * @return the summary shown in the usage
     */
    String summary();

    /**
     * Runs the command.
     *
     * @param arguments the arguments after the name of the command
     * @return the exit code
     * @throws CommandException to print a message on stderr and exit with its code
     */
    int run(List<String> arguments);
}
