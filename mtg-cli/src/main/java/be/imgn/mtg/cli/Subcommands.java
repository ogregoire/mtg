package be.imgn.mtg.cli;

import be.imgn.gaia.core.collect.Maps;
import java.util.List;
import java.util.Map;

/** The subcommands of a command, such as {@code sync} in {@code ./mtg rules sync}. */
final class Subcommands {
    private final String command;
    private final Map<String, Subcommand> subcommands;

    Subcommands(String command, Subcommand... subcommands) {
        this.command = command;
        this.subcommands = List.of(subcommands).stream().collect(Maps.toMap(Subcommand::name, each -> each));
    }

    /** Runs the subcommand that the first argument names, or lists them when there is no argument. */
    int run(Console console, List<String> arguments) {
        if (arguments.isEmpty()) {
            printUsage(console);
            return Command.SUCCESS;
        }
        var name = arguments.getFirst();
        var subcommand = subcommands.get(name);
        if (subcommand == null) {
            throw Suggestions.unknown(command + " subcommand", name, subcommands.keySet());
        }
        return subcommand.action().run(arguments.subList(1, arguments.size()));
    }

    private void printUsage(Console console) {
        console.out().println("Usage: ./mtg " + command + " <subcommand>");
        console.out().println();
        Usage.print(
                console, subcommands.values().stream().collect(Maps.toMap(Subcommand::syntax, Subcommand::summary)));
    }

    /**
     * One subcommand.
     *
     * @param syntax its name, followed by its arguments as shown in the usage
     * @param summary when to use it, on one line
     * @param action what it does
     */
    record Subcommand(String syntax, String summary, Action action) {
        String name() {
            var space = syntax.indexOf(' ');
            return space < 0 ? syntax : syntax.substring(0, space);
        }
    }

    /** What a subcommand does. */
    @FunctionalInterface
    interface Action {
        /**
         * Runs the subcommand.
         *
         * @param arguments the arguments after the name of the subcommand
         * @return the exit code
         */
        int run(List<String> arguments);
    }
}
