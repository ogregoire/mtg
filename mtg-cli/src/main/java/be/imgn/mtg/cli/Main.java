package be.imgn.mtg.cli;

import be.imgn.inject.Injector;
import java.util.List;

/** The entry point of {@code ./mtg}, called by the launcher once the project is compiled. */
public final class Main {
    private Main() {}

    /**
     * Runs a command, and exits with its code.
     *
     * @param args the command and its arguments
     */
    public static void main(String[] args) {
        System.exit(run(List.of(args)));
    }

    /** Creates the injector, which validates the configuration, and runs the command. */
    @SuppressWarnings("SystemOut")
    private static int run(List<String> arguments) {
        try (var injector = Injector.create()) {
            return injector.getInstance(Commands.class).run(arguments);
        } catch (CommandException e) {
            System.err.println(e.getMessage());
            return e.exitCode();
        }
    }
}
