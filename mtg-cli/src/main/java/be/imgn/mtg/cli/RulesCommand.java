package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import be.imgn.mtg.rules.CitationCheck;
import be.imgn.mtg.rules.Citations;
import be.imgn.mtg.rules.RulesDownloader;
import be.imgn.mtg.rules.RulesDownloader.Outcome;
import be.imgn.mtg.rules.RulesLibrary;
import java.io.IOException;
import java.util.List;
import java.util.NoSuchElementException;

/** {@code ./mtg rules}. */
@IntoMap(value = Command.class, key = "rules")
public final class RulesCommand implements Command {
    private final Console console;
    private final Workspace workspace;
    private final RulesLibrary library;
    private final RulesDownloader downloader;

    /**
     * Creates the command.
     *
     * @param console where to print
     * @param workspace where the project is
     * @param library the versions of the rules
     * @param downloader what downloads a new version
     */
    @Inject
    public RulesCommand(Console console, Workspace workspace, RulesLibrary library, RulesDownloader downloader) {
        this.console = console;
        this.workspace = workspace;
        this.library = library;
        this.downloader = downloader;
    }

    @Override
    public String summary() {
        return "Shows, searches and updates the Comprehensive Rules";
    }

    @Override
    public int run(List<String> arguments) {
        try {
            return new Subcommands(
                            "rules",
                            new Subcommands.Subcommand(
                                    "show <number>",
                                    "Shows a section, a rule or a subrule, with everything under it",
                                    this::show),
                            new Subcommands.Subcommand(
                                    "search \"<text>\"",
                                    "Lists the rules and the glossary entries that contain a text",
                                    this::search),
                            new Subcommands.Subcommand(
                                    "sync", "Downloads the latest version, at most one check a day", this::sync),
                            new Subcommands.Subcommand(
                                    "check",
                                    "Lists the cited rules that disappeared or changed since the last check",
                                    this::check))
                    .run(console, arguments);
        } catch (NoSuchElementException e) {
            throw CommandException.failure(e);
        }
    }

    private int show(List<String> arguments) {
        if (arguments.size() != 1) {
            throw CommandException.usage("Usage: ./mtg rules show <number>, such as 704.5a");
        }
        var number = arguments.getFirst().replaceFirst("\\.$", "");
        var entries = library.latest().withSubrules(number);
        if (entries.isEmpty()) {
            throw CommandException.failure("There is no rule " + number + " in the latest version.");
        }
        entries.forEach(console.out()::println);
        return SUCCESS;
    }

    private int search(List<String> arguments) {
        if (arguments.isEmpty()) {
            throw CommandException.usage("Usage: ./mtg rules search \"<text>\"");
        }
        var text = String.join(" ", arguments);
        var rules = library.latest();
        var entries = rules.searchRules(text);
        var glossary = rules.searchGlossary(text);
        if (entries.isEmpty() && glossary.isEmpty()) {
            throw CommandException.failure("Nothing in the latest version contains \"" + text + "\".");
        }
        entries.forEach(console.out()::println);
        glossary.forEach(console.out()::println);
        return SUCCESS;
    }

    private int sync(List<String> arguments) {
        if (!arguments.isEmpty()) {
            throw CommandException.usage("Usage: ./mtg rules sync");
        }
        try {
            return switch (downloader.sync()) {
                case Outcome.CheckedRecently(var next) -> {
                    console.out()
                            .println("The rules were checked less than a day ago. They can be checked again after "
                                    + next + ".");
                    yield SUCCESS;
                }
                case Outcome.UpToDate(var version) -> {
                    console.out().println("The latest version, " + version + ", is already there.");
                    yield SUCCESS;
                }
                case Outcome.Downloaded(var version) -> {
                    console.out().println("Downloaded the version of " + version + ".");
                    workspace.announceNews();
                    yield check(List.of());
                }
            };
        } catch (IOException e) {
            throw CommandException.failure("The rules could not be downloaded: " + e.getMessage());
        }
    }

    private int check(List<String> arguments) {
        if (!arguments.isEmpty()) {
            throw CommandException.usage("Usage: ./mtg rules check");
        }
        var latest = library.latest();
        var checked = library.version(library.checkedVersion());
        var citations = Citations.in(workspace.root());
        var problems = CitationCheck.check(citations, checked, latest);
        problems.forEach(problem -> console.out().println(problem + "\n"));
        console.out()
                .printf(
                        "%d citations, last checked against %s. The latest version is %s: %d cited rules to review.%n",
                        citations.size(), checked.effectiveDate(), latest.effectiveDate(), problems.size());
        if (!problems.isEmpty()) {
            console.out().println("Follow the new-rules skill.");
            return FAILURE;
        }
        if (!checked.effectiveDate().equals(latest.effectiveDate())) {
            console.out().println("Set the version in docs/rules/checked.toml to " + latest.effectiveDate() + ".");
        }
        return SUCCESS;
    }
}
