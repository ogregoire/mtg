package be.imgn.mtg.cli;

/** Ends a command with a message for its user, without a stack trace. */
public final class CommandException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final int exitCode;

    private CommandException(int exitCode, String message) {
        super(message);
        this.exitCode = exitCode;
    }

    /**
     * Returns an exception for a command that could not do what it was asked.
     *
     * @param message what went wrong, and what to do about it
     * @return the exception
     */
    public static CommandException failure(String message) {
        return new CommandException(Command.FAILURE, message);
    }

    /**
     * Returns an exception for a command that could not do what it was asked because of another exception.
     *
     * @param cause what went wrong
     * @return the exception, with the same message
     */
    public static CommandException failure(Throwable cause) {
        var exception = failure(String.valueOf(cause.getMessage()));
        exception.initCause(cause);
        return exception;
    }

    /**
     * Returns an exception for a command that was called wrongly.
     *
     * @param message what is wrong with the arguments
     * @return the exception
     */
    public static CommandException usage(String message) {
        return new CommandException(Command.USAGE, message);
    }

    int exitCode() {
        return exitCode;
    }
}
