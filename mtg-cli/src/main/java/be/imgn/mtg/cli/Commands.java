package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Every command of {@code ./mtg}. */
public final class Commands {
    private final Map<String, Command> commands;
    private final Console console;

    /**
     * Creates the entry point of the commands.
     *
     * @param commands the commands by name
     * @param console where to print
     */
    @Inject
    public Commands(Map<String, Command> commands, Console console) {
        this.commands = new TreeMap<>(commands);
        this.console = console;
    }

    int run(List<String> arguments) {
        if (arguments.isEmpty()) {
            printUsage();
            return Command.SUCCESS;
        }
        try {
            var name = arguments.getFirst();
            var command = commands.get(name);
            if (command == null) {
                throw Suggestions.unknown("command", name, commands.keySet());
            }
            return command.run(arguments.subList(1, arguments.size()));
        } catch (CommandException e) {
            console.err().println(e.getMessage());
            return e.exitCode();
        }
    }

    private void printUsage() {
        console.out().println("Usage: ./mtg <command>");
        console.out().println();
        var summaries = new TreeMap<String, String>();
        commands.forEach((name, command) -> summaries.put(name, command.summary()));
        Usage.print(console, summaries);
    }
}
