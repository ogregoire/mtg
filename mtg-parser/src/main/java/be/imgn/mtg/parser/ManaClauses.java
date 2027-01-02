package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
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

    /** What follows the amount of mana that a player chooses the colors of. */
    @Rule({"106.1a", "106.7"})
    static final Parser<Function<Amount, ProducedMana>> OF_CHOICE = phrase("mana")
            .then(Parser.<Function<Amount, ProducedMana>>anyOf(
                    phrase("of any")
                            .then(Parser.<Function<Amount, ProducedMana>>anyOf(
                                    phrase("one color").thenReturn(ProducedMana.AnyOneColor::new),
                                    phrase("color")
                                            .then(phrase("that a")
                                                    .then(Nouns.PERMANENT)
                                                    .followedBy(phrase("could produce"))
                                                    .<Function<Amount, ProducedMana>>map(lands -> amount ->
                                                            new ProducedMana.AnyColorProducibleBy(amount, lands))
                                                    .orElse(ManaClauses::oneOfAnyColor)))),
                    phrase("in any combination of")
                            .then(Parser.<ProducedMana.CombinationOf>anyOf(
                                    phrase("colors").thenReturn(new ProducedMana.AnyColor()),
                                    Lists.andOrList(Symbols.MANA).map(ProducedMana.Symbols::new)))
                            .map(mana -> amount -> new ProducedMana.AnyCombination(amount, mana))));

    /** Mana that is added once, whatever follows it. */
    static final Parser<ProducedMana> ONCE = Parser.<ProducedMana>anyOf(
            sequence(
                    phrase("an amount of").then(SYMBOLS).followedBy(phrase("equal to")),
                    Amounts.STAT_OF_THIS,
                    (mana, amount) -> new ProducedMana.AmountOf(amount, mana)),
            sequence(Amounts.NUMBER, OF_CHOICE, (amount, mana) -> mana.apply(amount)),
            sequence(
                    SYMBOLS,
                    Lists.orListTail(SYMBOLS).optional(),
                    (first, others) -> others.<ProducedMana>map(more -> new ProducedMana.OneOf(prepend(first, more)))
                            .orElse(first)));

    /** Mana, which "for each" adds as many times as something is counted. */
    @Rule("106.4")
    static final Parser<ProducedMana> PRODUCED =
            ONCE.optionallyFollowedBy(Amounts.FOR_EACH, (mana, count) -> new ProducedMana.ForEach(count, mana));

    static final Parser<Function<Selection.OfPlayers, List<Effect>>> MANA =
            PRODUCED.map(mana -> player -> List.of(new Effect.AddMana(player, mana)));

    /** Mana for each permanent of the player who adds it, as in "adds {C} for each artifact they control". */
    @Rule({"106.4", "109.4"})
    static final Parser<Function<Selection.OfPlayers, List<Effect>>> FOR_EACH_OF_THEIRS = sequence(
            ONCE,
            phrase("for each").then(Nouns.PERMANENT).followedBy(phrase("they control")),
            (mana, filter) -> player -> List.of(new Effect.AddMana(
                    player,
                    new ProducedMana.ForEach(
                            new Amount.Count(new Objects(
                                    Zone.BATTLEFIELD,
                                    Nouns.allOf(List.of(filter, new ObjectFilter.ControlledBy(player))))),
                            mana))));

    /** Mana of a type that the permanent of the event produced, as in "one mana of any type that land produced". */
    @Rule({"106.1", "106.12a"})
    static final Parser<Function<Selection.OfPlayers, Phrase<List<Effect>>>> OF_TYPE_PRODUCED = Amounts.NUMBER
            .followedBy(phrase("mana of any type that land produced"))
            .map(amount -> player -> scope ->
                    List.of(new Effect.AddMana(player, new ProducedMana.AnyTypeProducedBy(amount, scope.that()))));

    static final Parser<List<Effect>> ADD = opening("add").then(MANA).map(mana -> mana.apply(new Selection.You()));

    /** What a triggered mana ability adds to the mana of another ability. */
    @Rule("605.1b")
    static final Parser<Function<Selection.OfPlayers, List<Effect>>> ADDITIONAL =
            phrase("an additional").then(MANA);

    /** What follows an ability that adds mana, but other mana under a condition. */
    @Rule({"106.4", "608.2c"})
    static final Parser<UnaryOperator<List<Effect>>> INSTEAD = sequence(
            phrase("If").then(Conditions.CONDITION).followedBy(","),
            ADD.followedBy(phrase("instead")).followedBy("."),
            (condition, other) -> usual -> {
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
