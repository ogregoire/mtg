package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.cli.CardList.Option;
import be.imgn.mtg.parser.CardParser;
import java.util.List;

/** {@code ./mtg oracle}. */
@IntoMap(value = Command.class, key = "oracle")
public final class OracleCommand implements Command {
    private final Console console;
    private final Cards cards;

    /**
     * Creates the command.
     *
     * @param console where to print
     * @param cards what finds cards
     */
    @Inject
    public OracleCommand(Console console, Cards cards) {
        this.console = console;
        this.cards = cards;
    }

    @Override
    public String summary() {
        return "Shows the oracle text of cards, as the parser receives it";
    }

    @Override
    public int run(List<String> arguments) {
        if (arguments.isEmpty()) {
            console.out().println("Usage: ./mtg oracle <cards>");
            console.out().println();
            console.out().println(CardList.USAGE);
            console.out().println("  --raw                     Show the original text, with the name of the card");
            return SUCCESS;
        }
        var list = CardList.parse(arguments, Option.RAW);
        List<CardData> shown = cards.query(database -> list.name().isPresent()
                ? List.of(Cards.card(database, list.name().orElseThrow()))
                : list.shown(list.selection(database)));
        shown.forEach(card -> print(card, list.has(Option.RAW)));
        return SUCCESS;
    }

    private void print(CardData card, boolean raw) {
        for (var face : card.faces()) {
            console.out().println("=== " + face.name());
            console.out().println(raw ? face.oracleText() : CardParser.text(face));
        }
    }
}
