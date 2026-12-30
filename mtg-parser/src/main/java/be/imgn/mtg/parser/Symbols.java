package be.imgn.mtg.parser;

import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.one;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Mana symbols, and other symbols in braces. */
@Rule("107.4")
final class Symbols {
    static final Parser<Color> COLOR_LETTER = anyOf(
            one('W').thenReturn(Color.WHITE),
            one('U').thenReturn(Color.BLUE),
            one('B').thenReturn(Color.BLACK),
            one('R').thenReturn(Color.RED),
            one('G').thenReturn(Color.GREEN));
    static final Parser<ManaType> TYPE_LETTER =
            anyOf(COLOR_LETTER.map(ManaType::of), one('C').thenReturn(ManaType.COLORLESS));

    /** A symbol that adds one mana of one type. */
    @Rule({"107.4a", "107.4c"})
    static final Parser<ManaType> MANA = TYPE_LETTER.between("{", "}");

    /** Every symbol, with the ones that begin like others first. */
    @Rule({"107.4", "107.4e", "107.4f"})
    static final Parser<ManaSymbol> MANA_SYMBOL = Parser.<ManaSymbol>anyOf(
                    each(ManaSymbol.Phyrexian.values(), symbol -> text(symbol.colors()) + "/P"),
                    each(ManaSymbol.Hybrid.values(), symbol -> text(symbol.colors())),
                    each(ManaSymbol.MonocoloredHybrid.values(), Symbols::text),
                    TYPE_LETTER,
                    digits().map(Integer::parseInt).map(ManaSymbol.Generic::new),
                    one('X').thenReturn(ManaSymbol.Special.X),
                    one('S').thenReturn(ManaSymbol.Special.SNOW_MANA))
            .between("{", "}");

    /** An amount of generic mana. */
    @Rule("107.4b")
    static final Parser<Integer> GENERIC = digits().map(Integer::parseInt).between("{", "}");

    static final Parser<ManaCost> MANA_COST = MANA_SYMBOL.atLeastOnce().map(ManaCost::new);

    static final Parser<String> TAP = string("{T}");

    private Symbols() {}

    /** Matches the text of one of several symbols. */
    private static <T extends ManaSymbol> Parser<T> each(T[] symbols, Function<T, String> text) {
        return Stream.of(symbols)
                .map(symbol -> string(text.apply(symbol)).thenReturn(symbol))
                .collect(Parser.or());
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
