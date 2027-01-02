package be.imgn.mtg.cli;

import be.imgn.gaia.core.collect.Sets;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.db.CardDatabase;
import be.imgn.mtg.db.CardSync;
import be.imgn.mtg.db.SyncResult;
import be.imgn.mtg.fixtures.FixtureWriter;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** {@code ./mtg db}. */
@IntoMap(value = Command.class, key = "db")
public final class DbCommand implements Command {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String FIXTURES_USAGE = "Usage: ./mtg db fixtures <card name>, or ./mtg db fixtures -s <set>";

    private static final String PRINTS_USAGE = "Usage: ./mtg db prints -s <set> [--booster]";

    private final Console console;
    private final Clock clock;
    private final CardSync sync;
    private final Cards cards;
    private final FixtureWriter fixtures;
    private final Workspace workspace;

    /**
     * Creates the command.
     *
     * @param console where to print
     * @param clock what time it is
     * @param sync what updates the database
     * @param cards what finds cards
     * @param fixtures what writes fixtures
     * @param workspace where the project is
     */
    @Inject
    public DbCommand(
            Console console, Clock clock, CardSync sync, Cards cards, FixtureWriter fixtures, Workspace workspace) {
        this.console = console;
        this.clock = clock;
        this.sync = sync;
        this.cards = cards;
        this.fixtures = fixtures;
        this.workspace = workspace;
    }

    @Override
    public String summary() {
        return "Downloads the card data, and creates the fixtures of the tests";
    }

    @Override
    public int run(List<String> arguments) {
        return new Subcommands(
                        "db",
                        new Subcommands.Subcommand(
                                "sync [--force]",
                                "Updates the card database, at most once a week; --force only when the user asks",
                                this::sync),
                        new Subcommands.Subcommand(
                                "fixtures <card name>|-s <set>",
                                "Creates the fixtures of a card, or of the Modern cards and the prints of a set",
                                this::fixtures),
                        new Subcommands.Subcommand(
                                "prints -s <set> [--booster]",
                                "Lists the prints of a set: every version and finish of its cards, with its rarity",
                                this::prints),
                        new Subcommands.Subcommand(
                                "rulings <card name>",
                                "Shows the rulings of a card, as scenarios for its tests",
                                this::rulings))
                .run(console, arguments);
    }

    private int sync(List<String> arguments) {
        var force = arguments.equals(List.of("--force"));
        if (!arguments.isEmpty() && !force) {
            throw CommandException.usage("Usage: ./mtg db sync [--force]");
        }
        try {
            if (sync.upgrade()) {
                console.out().println("Upgraded the card database to a new version of its tables, with all its cards.");
            }
            return switch (sync.sync(force)) {
                case SyncResult.UpToDate(var since, var next) -> {
                    console.out()
                            .printf(
                                    "The card data was checked %s ago. It can be refreshed after %s.%n",
                                    age(since), time(next));
                    yield SUCCESS;
                }
                case SyncResult.WaitAfterFailure(var next) ->
                    throw CommandException.failure(
                            "The last check failed less than 10 minutes ago. Try again after " + time(next) + ".");
                case SyncResult.Filled filled -> {
                    console.out().println(describe(filled));
                    announce(filled.downloaded());
                    yield SUCCESS;
                }
                case SyncResult.Updated updated -> {
                    report(updated);
                    announce(updated.downloaded());
                    yield SUCCESS;
                }
            };
        } catch (IOException e) {
            throw CommandException.failure("The card data could not be updated: " + e.getMessage());
        }
    }

    private void announce(boolean downloaded) {
        if (downloaded) {
            workspace.announceNews();
        }
    }

    static String describe(SyncResult.Filled filled) {
        return "%s with %d cards%s."
                .formatted(
                        filled.created() ? "Created the card database" : "Populated the empty card database",
                        filled.cards(),
                        filled.downloaded() ? "" : " from the files that were already downloaded");
    }

    private void report(SyncResult.Updated updated) {
        console.out()
                .println(
                        updated.downloaded()
                                ? "Downloaded new card data."
                                : "Updated the card database from the files that were already downloaded.");
        updated.added().forEach(card -> console.out().println("New card: " + card));
        updated.removed()
                .forEach(card -> console.out().println("No longer in the data of Scryfall, but kept: " + card));
        for (var change : updated.changed()) {
            console.out().println("Changed card: " + change.card());
            change.differences().forEach(difference -> console.out().println("  " + difference));
        }
        console.out()
                .printf(
                        "%d cards added, %d removed by Scryfall but kept, %d changed in a way that affects the game.%n",
                        updated.added().size(),
                        updated.removed().size(),
                        updated.changed().size());
    }

    private String age(Instant since) {
        var age = Duration.between(since, clock.instant());
        return age.toDays() > 0
                ? age.toDays() + " days"
                : age.toHours() + " hours and " + age.toMinutesPart() + " minutes";
    }

    private String time(Instant instant) {
        return instant.atZone(clock.getZone()).format(TIME);
    }

    /** Returns the cards of a set that are legal in Modern: the others, such as banned cards, are out of scope. */
    private static List<CardData> modernCards(CardDatabase database, String set) throws SQLException {
        var modern = Sets.setCopy(database.inFormat("modern"));
        return database.inSet(Cards.set(database, set)).stream()
                .filter(modern::contains)
                .toList();
    }

    private int fixtures(List<String> arguments) {
        var ofSet = !arguments.isEmpty() && List.of("-s", "--set").contains(arguments.getFirst());
        if (arguments.size() != (ofSet ? 2 : 1)) {
            throw CommandException.usage(FIXTURES_USAGE);
        }
        List<CardData> selected = cards.query(database -> ofSet
                ? modernCards(database, arguments.getLast())
                : List.of(Cards.card(database, arguments.getFirst())));
        var written = 0;
        try {
            for (var card : selected) {
                written += fixtures.write(card) ? 1 : 0;
            }
        } catch (IOException e) {
            throw CommandException.failure("The fixtures could not be written: " + e.getMessage());
        }
        console.out().printf("%d fixtures, of which %d were new or changed.%n", selected.size(), written);
        if (ofSet) {
            writePrints(arguments.getLast());
        }
        return SUCCESS;
    }

    /** Writes every print of a set, whatever its legality: a booster holds what was printed. */
    private void writePrints(String name) {
        var set = cards.query(database -> Cards.set(database, name));
        var prints = cards.query(database -> database.prints(set.code(), false));
        try {
            var changed = fixtures.write(set.code(), prints);
            console.out()
                    .printf(
                            "%d prints of %s in one fixture, which %s.%n",
                            prints.size(), set.name(), changed ? "was new or changed" : "was up to date");
        } catch (IOException e) {
            throw CommandException.failure("The fixtures could not be written: " + e.getMessage());
        }
    }

    private int prints(List<String> arguments) {
        var onlyBooster = arguments.size() > 2;
        var expected = onlyBooster ? List.of(arguments.getFirst(), arguments.get(1), "--booster") : arguments;
        if (arguments.size() < 2
                || !arguments.equals(expected)
                || !List.of("-s", "--set").contains(expected.getFirst())) {
            throw CommandException.usage(PRINTS_USAGE);
        }
        var prints = cards.query(database -> {
            var set = Cards.set(database, arguments.get(1));
            return database.prints(set.code(), onlyBooster);
        });
        console.out().println(PrintTable.HEADER);
        prints.forEach(print -> console.out().println(PrintTable.line(print)));
        console.out().printf("%d prints.%n", prints.size());
        return SUCCESS;
    }

    private int rulings(List<String> arguments) {
        if (arguments.size() != 1) {
            throw CommandException.usage("Usage: ./mtg db rulings <card name>");
        }
        var rulings = cards.query(database -> database.rulings(Cards.card(database, arguments.getFirst())));
        rulings.forEach(ruling -> console.out().println(ruling.publishedAt() + ": " + ruling.comment()));
        if (rulings.isEmpty()) {
            console.out().println("There are no rulings.");
        }
        return SUCCESS;
    }
}
