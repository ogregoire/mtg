package be.imgn.mtg.cli;

import be.imgn.gaia.core.collect.Sets;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.db.CardDatabase;
import be.imgn.mtg.parser.CardParser;
import be.imgn.mtg.parser.ParseResult;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * The options that select, filter and sort cards, which several commands share.
 *
 * @param name the name of a single card, if any
 * @param options the options, each with its value or an empty text
 */
record CardList(Optional<String> name, Map<Option, String> options) {
    /** The options of every command with a list of cards. */
    static final String USAGE = """
              <card name>               One card
              -s, --set <set>           The cards of a set, by its name or code
              -f, --format <format>     The cards that are legal in a format, such as modern
            With a set or a format:
              --unparsed                Only the cards that do not parse yet
              --text "<text>"           Only the cards whose text contains this, whatever the case
              --by-name, --by-size      Sort by name, or by the length of the text""";

    private static final Comparator<CardData> BY_NAME = Comparator.comparing(CardData::name);

    CardList {
        options = options.isEmpty() ? Map.of() : new EnumMap<>(options);
    }

    /**
     * Reads the arguments of a command.
     *
     * @param arguments the arguments
     * @param own the options that only this command has
     * @return the cards that they describe
     * @throws CommandException if they contradict each other, or are unknown
     */
    static CardList parse(List<String> arguments, Option... own) {
        var allowed =
                EnumSet.of(Option.SET, Option.FORMAT, Option.UNPARSED, Option.TEXT, Option.BY_NAME, Option.BY_SIZE);
        allowed.addAll(List.of(own));
        var options = new EnumMap<Option, String>(Option.class);
        Optional<String> name = Optional.empty();
        var remaining = arguments.iterator();
        while (remaining.hasNext()) {
            var argument = remaining.next();
            if (!argument.startsWith("-")) {
                if (name.isPresent()) {
                    throw CommandException.usage(
                            "Put the name of a card between quotes: \"%s %s\"".formatted(name.orElseThrow(), argument));
                }
                name = Optional.of(argument);
                continue;
            }
            var option = Option.of(argument, allowed);
            if (option.hasValue && !remaining.hasNext()) {
                throw CommandException.usage(argument + " needs a value");
            }
            options.put(option, option.hasValue ? remaining.next() : "");
        }
        return new CardList(name, options).checked();
    }

    private CardList checked() {
        if (name.isPresent() && !Set.of(Option.RESULTS).containsAll(options.keySet())) {
            throw CommandException.usage("A card name cannot be combined with options");
        }
        if (name.isEmpty() && !options.isEmpty() && !has(Option.SET) && !has(Option.FORMAT)) {
            throw CommandException.usage("Filters and sort options need a set (-s) or a format (-f)");
        }
        if (has(Option.BY_NAME) && has(Option.BY_SIZE)) {
            throw CommandException.usage("--by-name and --by-size cannot be combined");
        }
        return this;
    }

    boolean has(Option option) {
        return options.containsKey(option);
    }

    private Optional<String> value(Option option) {
        return Optional.ofNullable(options.get(option));
    }

    /** Returns the cards of the set and the format, before any filter. */
    List<CardData> selection(CardDatabase database) throws SQLException {
        var set = value(Option.SET);
        var format = value(Option.FORMAT);
        if (set.isEmpty()) {
            return inFormat(database, format.orElseThrow());
        }
        var cards = database.inSet(Cards.set(database, set.orElseThrow()));
        if (format.isEmpty()) {
            return cards;
        }
        var legal = Sets.setCopy(inFormat(database, format.orElseThrow()));
        return cards.stream().filter(legal::contains).toList();
    }

    private static List<CardData> inFormat(CardDatabase database, String format) throws SQLException {
        var code = format.toLowerCase(Locale.ROOT);
        var formats = database.formats();
        if (!formats.contains(code)) {
            throw Suggestions.unknown("format", format, formats);
        }
        return database.inFormat(code);
    }

    /** Applies the filters and the order to the selected cards. */
    List<CardData> shown(List<CardData> selection) {
        Predicate<CardData> filter = _ -> true;
        if (has(Option.UNPARSED)) {
            var parser = new CardParser();
            filter = filter.and(card -> parser.parse(card) instanceof ParseResult.Failed);
        }
        var text = value(Option.TEXT);
        if (text.isPresent()) {
            var searched = text.orElseThrow().toLowerCase(Locale.ROOT);
            filter = filter.and(card -> text(card).toLowerCase(Locale.ROOT).contains(searched));
        }
        var cards = selection.stream().filter(filter);
        if (has(Option.BY_SIZE)) {
            return cards.sorted(Comparator.comparingInt(CardData::textLength).thenComparing(BY_NAME))
                    .toList();
        }
        return cards.sorted(BY_NAME).toList();
    }

    /** Returns the text of all faces, as it is shown. */
    private String text(CardData card) {
        return card.faces().stream()
                .map(face -> has(Option.RAW) ? face.oracleText() : CardParser.text(face))
                .collect(Collectors.joining("\n"));
    }

    /** An option. */
    enum Option {
        SET(true, "--set", "-s"),
        FORMAT(true, "--format", "-f"),
        UNPARSED(false, "--unparsed"),
        TEXT(true, "--text"),
        BY_NAME(false, "--by-name"),
        BY_SIZE(false, "--by-size"),
        RAW(false, "--raw"),
        SHORT_NAMES(false, "--short-names"),
        MODEL(false, "--model"),
        RESULTS(false, "--results");

        private final boolean hasValue;
        private final String name;
        private final String shortName;

        Option(boolean hasValue, String name) {
            this(hasValue, name, name);
        }

        Option(boolean hasValue, String name, String shortName) {
            this.hasValue = hasValue;
            this.name = name;
            this.shortName = shortName;
        }

        private static Option of(String argument, EnumSet<Option> allowed) {
            return allowed.stream()
                    .filter(option -> List.of(option.name, option.shortName).contains(argument))
                    .findFirst()
                    .orElseThrow(() -> Suggestions.unknown(
                            "option",
                            argument,
                            allowed.stream().map(option -> option.name).toList()));
        }
    }
}
