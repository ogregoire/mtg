package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.parser.CardParser;
import be.imgn.mtg.parser.ParseResult;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/** {@code ./mtg status}. */
@IntoMap(value = Command.class, key = "status")
public final class StatusCommand implements Command {
    /** A line of the table in docs/sets.md. */
    private static final Pattern SET = Pattern.compile("(?m)^\\| (\\w+) \\| ([^|]+) \\| \\d{4}-.*\\| ([^|]*)\\|$");

    private static final int COMPLETE = 3;

    private final Console console;
    private final Cards cards;
    private final TestResults results;
    private final Workspace workspace;
    private final CardParser parser;

    /**
     * Creates the command.
     *
     * @param console where to print
     * @param cards what finds cards
     * @param results the results of the last test runs
     * @param workspace where the list of sets is
     * @param parser what parses the cards
     */
    @Inject
    public StatusCommand(Console console, Cards cards, TestResults results, Workspace workspace, CardParser parser) {
        this.console = console;
        this.cards = cards;
        this.results = results;
        this.workspace = workspace;
        this.parser = parser;
    }

    @Override
    public String summary() {
        return "Shows how many cards of each set parse, and how many work in the engine";
    }

    @Override
    public int run(List<String> arguments) {
        if (!arguments.isEmpty()) {
            console.out().println("Usage: ./mtg status");
            return List.of("-h", "--help").contains(arguments.getFirst()) ? SUCCESS : FAILURE;
        }
        var byCard = results.byCard();
        var legal = new HashSet<>(cards.query(database -> database.inFormat("modern")));
        console.out().println("Code  Cards  Parsed  Verified  Set");
        for (var set : sets()) {
            var code = set.group(1);
            var selection = cards.query(database -> database.inSet(Cards.set(database, code))).stream()
                    .filter(legal::contains)
                    .toList();
            console.out()
                    .printf(
                            "%-4s  %5d  %6d  %8d  %s%s%n",
                            code,
                            selection.size(),
                            selection.stream().filter(this::parses).count(),
                            selection.stream()
                                    .filter(card -> isVerified(card, byCard))
                                    .count(),
                            set.group(2),
                            set.group(COMPLETE).isBlank() ? "" : ", complete");
        }
        warn(byCard);
        return SUCCESS;
    }

    private List<MatchResult> sets() {
        try {
            return SET.matcher(Files.readString(workspace.root().resolve("docs/sets.md")))
                    .results()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private boolean parses(CardData card) {
        return parser.parse(card) instanceof ParseResult.Parsed;
    }

    private static boolean isVerified(CardData card, Map<String, List<TestResults.Result>> byCard) {
        var tests = byCard.getOrDefault(card.name(), List.of());
        return !tests.isEmpty() && tests.stream().allMatch(TestResults.Result::passed);
    }

    private void warn(Map<String, List<TestResults.Result>> byCard) {
        var oldest = byCard.values().stream()
                .flatMap(List::stream)
                .map(TestResults.Result::time)
                .min(Instant::compareTo);
        if (oldest.isEmpty()) {
            console.out().println("There are no test results: run ./mtg build.");
        } else if (oldest.get().isBefore(results.lastChange())) {
            console.out().println("Some test results are older than the code: run ./mtg build.");
        }
    }
}
