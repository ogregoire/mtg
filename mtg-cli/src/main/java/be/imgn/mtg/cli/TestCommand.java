package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.cli.CardList.Option;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;

/**
 * {@code ./mtg test}. The launcher runs this command twice: first to select the cards, and once their tests ran, with
 * {@code --results}.
 */
@IntoMap(value = Command.class, key = "test")
public final class TestCommand implements Command {
    private final Console console;
    private final Cards cards;
    private final TestResults results;
    private final Workspace workspace;

    /**
     * Creates the command.
     *
     * @param console where to print
     * @param cards what finds cards
     * @param results the results of the last runs
     * @param workspace where the selection goes
     */
    @Inject
    public TestCommand(Console console, Cards cards, TestResults results, Workspace workspace) {
        this.console = console;
        this.cards = cards;
        this.results = results;
        this.workspace = workspace;
    }

    @Override
    public String summary() {
        return "Runs the tests of cards in the engine, and shows which cards have none";
    }

    @Override
    public int run(List<String> arguments) {
        if (arguments.isEmpty() || List.of("-h", "--help").contains(arguments.getFirst())) {
            console.out().println("Usage: ./mtg test <cards>");
            console.out().println();
            console.out().println(CardList.USAGE);
            console.out().println("  --results                 Only show the results of the last runs");
            return SUCCESS;
        }
        var list = CardList.parse(arguments, Option.RESULTS);
        var selected = cards.query(database -> list.name().isPresent()
                ? List.of(Cards.card(database, list.name().orElseThrow()))
                : list.shown(list.selection(database)));
        var names = selected.stream().map(CardData::name).toList();
        if (list.has(Option.RESULTS)) {
            return show(names);
        }
        select(names);
        return SUCCESS;
    }

    private void select(List<String> names) {
        try {
            Files.createDirectories(workspace.temporary());
            Files.write(workspace.temporary().resolve("selected-cards.txt"), names);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private int show(List<String> names) {
        var byCard = results.byCard();
        var untested = names.stream().filter(name -> !byCard.containsKey(name)).toList();
        var failed = names.stream()
                .filter(name -> !byCard.getOrDefault(name, List.of()).stream().allMatch(TestResults.Result::passed))
                .toList();
        console.out()
                .printf(
                        "%d of %d cards pass their tests, %d fail and %d have no test.%n",
                        names.size() - untested.size() - failed.size(), names.size(), failed.size(), untested.size());
        for (var name : failed) {
            byCard.getOrDefault(name, List.of()).stream()
                    .filter(result -> !result.passed())
                    .forEach(result -> console.out().println("failed   " + name + ": " + result.test()));
        }
        untested.forEach(name -> console.out().println("no test  " + name));
        return failed.isEmpty() ? SUCCESS : FAILURE;
    }
}
