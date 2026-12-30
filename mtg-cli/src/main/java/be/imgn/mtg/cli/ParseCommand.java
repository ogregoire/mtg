package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.cli.CardList.Option;
import be.imgn.mtg.parser.CardParser;
import be.imgn.mtg.parser.ParseResult;
import java.util.List;
import java.util.Locale;

/** {@code ./mtg parse}. */
@IntoMap(value = Command.class, key = "parse")
public final class ParseCommand implements Command {
    private static final double PERCENT = 100;

    private final Console console;
    private final Cards cards;
    private final CardParser parser;

    /**
     * Creates the command.
     *
     * @param console where to print
     * @param cards what finds cards
     * @param parser what parses them
     */
    @Inject
    public ParseCommand(Console console, Cards cards, CardParser parser) {
        this.console = console;
        this.cards = cards;
        this.parser = parser;
    }

    @Override
    public String summary() {
        return "Shows which cards parse, and the model of a card";
    }

    @Override
    public int run(List<String> arguments) {
        if (arguments.isEmpty()) {
            printShare(cards.query(database -> database.inFormat("modern")), "Modern cards");
            return SUCCESS;
        }
        if (List.of("-h", "--help").contains(arguments.getFirst())) {
            console.out().println("Usage: ./mtg parse [<cards>]");
            console.out().println();
            console.out().println(CardList.USAGE);
            console.out().println("  --short-names             Only the cards that call themselves by a shorter name");
            console.out().println("  --model                   The text and the model of each card, to review them");
            return SUCCESS;
        }
        var list = CardList.parse(arguments, Option.SHORT_NAMES, Option.MODEL);
        if (list.name().isPresent()) {
            return print(
                    cards.query(database -> Cards.card(database, list.name().orElseThrow())));
        }
        var selection = cards.query(list::selection);
        printShare(selection, "selected cards");
        var shown = list.shown(selection).stream()
                .filter(card -> !list.has(Option.SHORT_NAMES) || hasShortName(card))
                .toList();
        if (shown.size() < selection.size()) {
            console.out().printf("%d cards match the filters.%n", shown.size());
        }
        shown.forEach(card -> {
            if (list.has(Option.MODEL)) {
                console.out().println();
                print(card);
            } else {
                printStatus(card);
            }
        });
        return SUCCESS;
    }

    private static boolean hasShortName(CardData card) {
        return card.faces().stream().anyMatch(CardParser::usesShortName);
    }

    private void printShare(List<CardData> selection, String description) {
        var parsed = selection.stream()
                .filter(card -> parser.parse(card) instanceof ParseResult.Parsed)
                .count();
        console.out()
                .printf(
                        Locale.ROOT,
                        "%d of %d %s parse (%.1f%%).%n",
                        parsed,
                        selection.size(),
                        description,
                        selection.isEmpty() ? PERCENT : PERCENT * parsed / selection.size());
    }

    private void printStatus(CardData card) {
        console.out()
                .println(
                        switch (parser.parse(card)) {
                            case ParseResult.Parsed _ -> "parsed  " + card.name();
                            case ParseResult.Failed failure ->
                                "failed  %s: %s"
                                        .formatted(card.name(), failure.text().replace("\n", " // "));
                        });
    }

    private int print(CardData card) {
        for (var face : card.faces()) {
            console.out().println("=== " + String.join("  ", face.name(), face.manaCost()));
            console.out()
                    .println(face.typeLine()
                            + (face.power() == null ? "" : "  %s/%s".formatted(face.power(), face.toughness())));
            console.out().println(CardParser.text(face));
        }
        console.out().println();
        return switch (parser.parse(card)) {
            case ParseResult.Parsed parsed -> {
                console.out().println("Model: " + ModelText.indented(parsed.definition()));
                parsed.ignored().forEach(text -> console.out().println("Without a function: " + text));
                yield SUCCESS;
            }
            case ParseResult.Failed failure -> {
                console.out().println("Failed on " + failure.face() + ", from here: " + failure.text());
                console.out().println(failure.reason());
                yield FAILURE;
            }
        };
    }
}
