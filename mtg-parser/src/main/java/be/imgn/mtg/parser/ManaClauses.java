package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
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
                    anyOf(
                                    string(",").then(Symbols.MANA),
                                    phrase("or").then(Symbols.MANA),
                                    string(",").then(phrase("or")).then(Symbols.MANA))
                            .atLeastOnce(),
                    (first, others) -> player -> List.of(mana(
                            player,
                            1,
                            Stream.concat(Stream.of(first), others.stream()).collect(Collectors.toSet())))),
            Symbols.MANA.atLeastOnce().map(symbols -> player -> fixed(player, symbols)));

    static final Parser<List<Effect>> ADD = opening("add").then(MANA).map(mana -> mana.apply(new Selection.You()));

    /** What a triggered mana ability adds to the mana of another ability. */
    @Rule("605.1b")
    static final Parser<Phrase<List<Effect>>> ADDITIONAL = sequence(
            References.PLAYERS.followedBy(phrase("adds an additional")), MANA, (player, mana) -> player.map(mana));

    /** An ability that adds other mana under a condition. */
    @Rule({"106.4", "608.2c"})
    static final Parser<Phrase<List<Effect>>> INSTEAD = sequence(
            ADD.followedBy("."),
            phrase("If").then(Conditions.CONDITION).followedBy(","),
            ADD.followedBy(phrase("instead")).followedBy("."),
            (usual, condition, other) -> Phrase.of(List.of(new Effect.If(condition, other, usual))));

    private ManaClauses() {}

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
