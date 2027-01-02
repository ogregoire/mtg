package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** How effects add mana. */
@Rule("106.4")
final class ManaClauses {
    /** Symbols that are printed together, as in "{G}{G}". */
    @Rule("107.4a")
    static final Parser<ProducedMana.Symbols> SYMBOLS =
            Symbols.MANA.atLeastOnce().map(ProducedMana.Symbols::new);

    /** The colors that a player chooses for an amount of mana, after "mana of any". */
    @Rule({"106.1a", "106.7"})
    static final Parser<Function<Amount, ProducedMana>> OF_ANY_COLOR = Parser.anyOf(
            phrase("one color").thenReturn(ProducedMana.AnyOneColor::new),
            phrase("color")
                    .then(phrase("that a")
                            .then(Nouns.PERMANENT)
                            .followedBy(phrase("could produce"))
                            .<Function<Amount, ProducedMana>>map(
                                    lands -> amount -> new ProducedMana.AnyColorProducibleBy(amount, lands))
                            .orElse(ManaClauses::oneOfAnyColor)));

    /** The colors or symbols that a player combines for an amount of mana, after "mana". */
    @Rule({"106.1a", "106.7"})
    static final Parser<Function<Amount, ProducedMana>> IN_ANY_COMBINATION = phrase("in any combination of")
            .then(Parser.<ProducedMana.CombinationOf>anyOf(
                    phrase("colors").thenReturn(new ProducedMana.AnyColor()),
                    Lists.andOrList(Symbols.MANA).map(ProducedMana.Symbols::new)))
            .map(mana -> amount -> new ProducedMana.AnyCombination(amount, mana));

    /** What follows the amount of mana that a player chooses the colors of. */
    @Rule({"106.1a", "106.7"})
    static final Parser<Function<Amount, ProducedMana>> OF_CHOICE =
            phrase("mana").then(Parser.anyOf(phrase("of any").then(OF_ANY_COLOR), IN_ANY_COMBINATION));

    /** As much mana as a characteristic of the object with the ability, after "an". */
    @Rule("106.1")
    static final Parser<ProducedMana> AMOUNT_OF = sequence(
            phrase("amount of").then(SYMBOLS).followedBy(phrase("equal to")),
            Amounts.STAT_OF_THIS,
            (mana, amount) -> new ProducedMana.AmountOf(amount, mana));

    /** Symbols, of which the player chooses one group if the text has several: "{R} or {G}". */
    @Rule("106.1")
    static final Parser<ProducedMana> SYMBOL_CHOICE = sequence(
            SYMBOLS,
            Lists.orListTail(SYMBOLS).optional(),
            (first, others) -> others.<ProducedMana>map(more -> new ProducedMana.OneOf(prepend(first, more)))
                    .orElse(first));

    /** Mana that is added once, whatever follows it. */
    static final Parser<ProducedMana> ONCE = Parser.<ProducedMana>anyOf(
            phrase("an").then(AMOUNT_OF),
            sequence(Amounts.NUMBER, OF_CHOICE, (amount, mana) -> mana.apply(amount)),
            SYMBOL_CHOICE);

    /** Mana, which "for each" adds as many times as something is counted. */
    @Rule("106.4")
    static final Parser<ProducedMana> PRODUCED =
            ONCE.optionallyFollowedBy(Amounts.FOR_EACH, (mana, count) -> new ProducedMana.ForEach(count, mana));

    static final Parser<Function<Selection.OfPlayers, List<Effect>>> MANA =
            PRODUCED.map(mana -> player -> List.of(new Effect.AddMana(player, mana)));

    /**
     * How many times another player adds mana: once, or for each of something, which can be theirs, as in "adds {C} for
     * each artifact they control".
     */
    @Rule({"106.4", "109.4"})
    static final Parser<Function<ProducedMana, Function<Selection.OfPlayers, Phrase<List<Effect>>>>>.OrEmpty
            TIMES_OF_THEIRS = Amounts.FOR_EACH_OF_THEIRS
                    .<Function<ProducedMana, Function<Selection.OfPlayers, Phrase<List<Effect>>>>>map(count ->
                            mana -> player -> Phrase.of(List.of(
                                    new Effect.AddMana(player, new ProducedMana.ForEach(count.apply(player), mana)))))
                    .orElse(mana -> player -> Phrase.of(List.of(new Effect.AddMana(player, mana))));

    /** Mana of a type that the permanent of the event produced, after "mana of any". */
    @Rule({"106.1", "106.12a"})
    static final Parser<Function<Amount, Function<Selection.OfPlayers, Phrase<List<Effect>>>>> OF_TYPE_PRODUCED =
            phrase("type that land produced")
                    .thenReturn(amount -> player -> scope -> List.of(
                            new Effect.AddMana(player, new ProducedMana.AnyTypeProducedBy(amount, scope.that()))));

    /** The mana that a number is the amount of, when another player adds it. */
    static final Parser<Function<Amount, Function<Selection.OfPlayers, Phrase<List<Effect>>>>> OF_THEIR_CHOICE = phrase(
                    "mana")
            .then(Parser.<Function<Amount, Function<Selection.OfPlayers, Phrase<List<Effect>>>>>anyOf(
                    phrase("of any")
                            .then(Parser.<Function<Amount, Function<Selection.OfPlayers, Phrase<List<Effect>>>>>anyOf(
                                    OF_TYPE_PRODUCED,
                                    sequence(
                                            OF_ANY_COLOR,
                                            TIMES_OF_THEIRS,
                                            (mana, times) -> amount -> times.apply(mana.apply(amount))))),
                    sequence(
                            IN_ANY_COMBINATION,
                            TIMES_OF_THEIRS,
                            (mana, times) -> amount -> times.apply(mana.apply(amount)))));

    /**
     * The mana that another player adds, after "adds". "An additional" is what a triggered mana ability adds to the
     * mana of another ability.
     */
    @Rule({"106.4", "605.1b"})
    static final Parser<Function<Selection.OfPlayers, Phrase<List<Effect>>>> ADDED = Parser.anyOf(
            phrase("an")
                    .then(Parser.<Function<Selection.OfPlayers, Phrase<List<Effect>>>>anyOf(
                            phrase("additional").then(MANA).map(add -> player -> Phrase.of(add.apply(player))),
                            sequence(AMOUNT_OF, TIMES_OF_THEIRS, (mana, times) -> times.apply(mana)))),
            sequence(Amounts.NUMBER, OF_THEIR_CHOICE, (amount, mana) -> mana.apply(amount)),
            sequence(SYMBOL_CHOICE, TIMES_OF_THEIRS, (mana, times) -> times.apply(mana)));

    static final Parser<List<Effect>> ADD = opening("add").then(MANA).map(mana -> mana.apply(new Selection.You()));

    /**
     * What follows an ability that adds mana, but other mana if something is true, after "If", what must be true and a
     * comma.
     */
    @Rule({"106.4", "608.2c"})
    static final Parser<Function<Condition, UnaryOperator<List<Effect>>>> INSTEAD = ADD.followedBy(phrase("instead"))
            .followedBy(".")
            .<Function<Condition, UnaryOperator<List<Effect>>>>map(other -> condition -> usual -> {
                if (!usual.stream().allMatch(Effect.AddMana.class::isInstance)) {
                    throw new UnclearTextException("Only mana can be replaced by other mana");
                }
                return List.of(new Effect.If(condition, other, usual));
            });

    private ManaClauses() {}

    /** "Mana of any color" is only said of one mana: more of it is "of any one color" or "in any combination". */
    private static ProducedMana oneOfAnyColor(Amount amount) {
        if (!amount.equals(Amount.of(1))) {
            throw new UnclearTextException("Several mana are of any one color, or in any combination of colors");
        }
        return new ProducedMana.AnyOneColor(amount);
    }

    private static <T> List<T> prepend(T first, List<T> others) {
        return Stream.concat(Stream.of(first), others.stream()).toList();
    }
}
