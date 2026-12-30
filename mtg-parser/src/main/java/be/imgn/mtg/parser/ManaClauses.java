package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** How effects add mana. */
@Rule("106.4")
final class ManaClauses {
    @Rule("106.1a")
    private static final Set<ManaType> COLORS =
            Set.of(ManaType.WHITE, ManaType.BLUE, ManaType.BLACK, ManaType.RED, ManaType.GREEN);

    static final Parser<Function<Selection.OfPlayers, List<Effect>>> MANA = anyOf(
            phrase("one mana of any color that a")
                    .then(Nouns.PERMANENT)
                    .followedBy(phrase("could produce"))
                    .map(lands -> player -> List.of(new Effect.AddProducibleMana(player, lands))),
            phrase("one mana of any color").thenReturn(player -> List.of(mana(player, 1, COLORS))),
            sequence(
                    Symbols.MANA,
                    Parser.<Function<ManaType, Function<Selection.OfPlayers, List<Effect>>>>anyOf(
                                    Lists.orListTail(Symbols.MANA)
                                            .map(others -> first -> player ->
                                                    List.of(mana(player, 1, Set.copyOf(prepend(first, others))))),
                                    Symbols.MANA
                                            .atLeastOnce()
                                            .map(others -> first -> player -> fixed(player, prepend(first, others))))
                            .orElse(only -> player -> List.of(mana(player, 1, Set.of(only)))),
                    (first, others) -> others.apply(first)));

    static final Parser<List<Effect>> ADD = opening("add").then(MANA).map(mana -> mana.apply(new Selection.You()));

    /** What a triggered mana ability adds to the mana of another ability. */
    @Rule("605.1b")
    static final Parser<Function<Selection.OfPlayers, List<Effect>>> ADDITIONAL =
            phrase("adds an additional").then(MANA);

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

    private static List<ManaType> prepend(ManaType first, List<ManaType> others) {
        return Stream.concat(Stream.of(first), others.stream()).toList();
    }

    private static Effect mana(Selection.OfPlayers player, int amount, Set<ManaType> types) {
        return new Effect.AddMana(player, Amount.of(amount), types);
    }

    private static List<Effect> fixed(Selection.OfPlayers player, List<ManaType> symbols) {
        return symbols.stream()
                .distinct()
                .map(type ->
                        mana(player, (int) symbols.stream().filter(type::equals).count(), Set.of(type)))
                .toList();
    }
}
