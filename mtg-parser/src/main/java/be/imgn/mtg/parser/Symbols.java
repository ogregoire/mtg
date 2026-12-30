package be.imgn.mtg.parser;

import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.one;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import com.google.common.labs.parse.Parser;
import java.util.Set;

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

    static final Parser<ManaSymbol> MANA_SYMBOL = Parser.<ManaSymbol>anyOf(
                    sequence(COLOR_LETTER, string("/").then(COLOR_LETTER), Set::of)
                            .followedBy("/P")
                            .map(ManaSymbol.Phyrexian::new),
                    COLOR_LETTER.followedBy("/P").map(color -> new ManaSymbol.Phyrexian(Set.of(color))),
                    sequence(TYPE_LETTER, string("/").then(TYPE_LETTER), ManaSymbol.Hybrid::new),
                    sequence(
                            digits().map(Integer::parseInt),
                            string("/").then(COLOR_LETTER),
                            ManaSymbol.GenericHybrid::new),
                    TYPE_LETTER.map(ManaSymbol.Typed::new),
                    digits().map(Integer::parseInt).map(ManaSymbol.Generic::new),
                    one('X').thenReturn(new ManaSymbol.Variable()),
                    one('S').thenReturn(new ManaSymbol.Snow()))
            .between("{", "}");

    /** An amount of generic mana. */
    @Rule("107.4b")
    static final Parser<Integer> GENERIC = digits().map(Integer::parseInt).between("{", "}");

    static final Parser<ManaCost> MANA_COST = MANA_SYMBOL.atLeastOnce().map(ManaCost::new);

    static final Parser<String> TAP = string("{T}");

    private Symbols() {}
}
