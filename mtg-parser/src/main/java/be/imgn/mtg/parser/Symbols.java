package be.imgn.mtg.parser;

import static com.google.common.labs.parse.Parser.consecutive;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import com.google.common.labs.parse.Parser;
import com.google.mu.util.CharPredicate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Mana symbols, and other symbols in braces. */
@Rule("107.4")
final class Symbols {
    static final Parser<Color> COLOR_LETTER = Stream.of(Color.values())
            .map(color -> string(letter(color)).thenReturn(color))
            .collect(Parser.or());

    /** Any symbol. Its text is read once and then looked up, because many symbols begin with the same letter. */
    static final Parser<ManaSymbol> MANA_SYMBOL = consecutive(CharPredicate.noneOf("{}"), "a mana symbol")
            .map(Symbols::symbol)
            .suchThat(Optional::isPresent, "a mana symbol of the rules")
            .map(Optional::orElseThrow)
            .between("{", "}");

    /** A symbol that adds one mana of one type. */
    @Rule({"107.4a", "107.4c"})
    static final Parser<ManaType> MANA = MANA_SYMBOL
            .suchThat(ManaType.class::isInstance, "the symbol for one mana of one type")
            .map(ManaType.class::cast);

    /** An amount of generic mana. */
    @Rule("107.4b")
    static final Parser<Integer> GENERIC = digits().map(Integer::parseInt).between("{", "}");

    static final Parser<ManaCost> MANA_COST = MANA_SYMBOL.atLeastOnce().map(ManaCost::new);

    static final Parser<String> TAP = string("{T}");

    /** Every symbol besides the numbers, by the text between its braces. */
    @Rule("107.4")
    private static final Map<String, ManaSymbol> SYMBOLS = Stream.of(
                    texts(ManaType.values(), Symbols::text),
                    texts(ManaSymbol.Hybrid.values(), symbol -> text(symbol.colors())),
                    texts(ManaSymbol.MonocoloredHybrid.values(), Symbols::text),
                    texts(ManaSymbol.Phyrexian.values(), symbol -> text(symbol.colors()) + "/P"),
                    Stream.of(Map.entry("X", ManaSymbol.Special.X), Map.entry("S", ManaSymbol.Special.SNOW_MANA)))
            .flatMap(entries -> entries)
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

    private Symbols() {}

    private static <T extends ManaSymbol> Stream<Map.Entry<String, ManaSymbol>> texts(
            T[] symbols, Function<T, String> text) {
        return Stream.of(symbols).map(symbol -> Map.entry(text.apply(symbol), symbol));
    }

    private static Optional<ManaSymbol> symbol(String text) {
        return CharPredicate.range('0', '9').matchesAllOf(text)
                ? Optional.of(new ManaSymbol.Generic(Integer.parseInt(text)))
                : Optional.ofNullable(SYMBOLS.get(text));
    }

    private static String text(ManaType type) {
        return type == ManaType.COLORLESS ? "C" : text(type.colors());
    }

    private static String text(List<Color> colors) {
        return colors.stream().map(Symbols::letter).collect(Collectors.joining("/"));
    }

    private static String text(ManaSymbol.MonocoloredHybrid symbol) {
        var other = symbol.other() instanceof ManaSymbol.Generic(var amount) ? String.valueOf(amount) : "C";
        return other + "/" + text(symbol.colors());
    }

    @Rule("107.4a")
    private static String letter(Color color) {
        return switch (color) {
            case WHITE -> "W";
            case BLUE -> "U";
            case BLACK -> "B";
            case RED -> "R";
            case GREEN -> "G";
        };
    }
}
