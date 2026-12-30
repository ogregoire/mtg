package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import java.util.List;

/** Shows the subcommands of {@code ./mtg repo}. The launcher runs the checks itself, because they are tests. */
@IntoMap(value = Command.class, key = "repo")
public final class RepoCommand implements Command {
    private final Console console;

    /**
     * Creates the command.
     *
     * @param console where to print
     */
    @Inject
    public RepoCommand(Console console) {
        this.console = console;
    }

    @Override
    public String summary() {
        return "Checks that the whole repository matches the latest card data and rules";
    }

    @Override
    public int run(List<String> arguments) {
        var check = new Subcommands.Subcommand(
                "check",
                "Checks the completed sets, the fixtures, the citations and the lists taken from the rules",
                _ -> {
                    throw CommandException.usage("Usage: ./mtg repo check");
                });
        return new Subcommands("repo", check).run(console, arguments);
    }
}
