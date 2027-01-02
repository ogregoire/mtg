package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Entering;
import be.imgn.mtg.oracle.effect.Exiling;
import be.imgn.mtg.oracle.event.TurnReference;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.CoinSide;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Extreme;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;
import java.util.List;

/** Effects that repeat a process. */
@Rule("608.2c")
final class Processes {
    @Rule({"705.1", "705.2"})
    static final Parser<Phrase<List<Effect>>> COIN_FLIPS = sequence(
            phrase("You and")
                    .then(References.TARGET_PLAYERS)
                    .followedBy(phrase("each flip a coin"))
                    .followedBy("."),
            References.THIS_OBJECT.followedBy(phrase("deals")),
            Amounts.NUMBER
                    .followedBy(phrase("damage to each player whose coin comes up tails"))
                    .followedBy(".")
                    .followedBy(phrase("Repeat this process until both players' coins come up heads on the same flip"))
                    .followedBy("."),
            (opponent, source, damage) -> scope -> List.of(new Effect.Repeat(
                    List.of(
                            new Effect.FlipCoins(
                                    new Selection.Together(List.of(new Selection.You(), opponent.in(scope)))),
                            new Effect.DealDamage(source.in(scope), damage, new Selection.WhoFlipped(CoinSide.TAILS))),
                    new Condition.AllFlipped(CoinSide.HEADS))));

    /** What ends a series of coin flips. The player decides whether to stop after each flip. */
    @Rule({"608.2d", "705.2"})
    static final Parser<Condition> STOP = Lists.orList(Parser.<Condition>anyOf(
                    phrase("lose a flip").thenReturn(new Condition.LostFlip(new Selection.You())),
                    phrase("choose to stop flipping").thenReturn(new Condition.ChoosesToStop(new Selection.You()))))
            .map(conditions -> conditions.size() == 1 ? conditions.getFirst() : new Condition.AnyOf(conditions));

    @Rule({"608.2c", "705.2"})
    static final Parser<Phrase<List<Effect>>> FLIPS_UNTIL = opening("flip a coin until you")
            .then(STOP)
            .followedBy(".")
            .map(until ->
                    Phrase.of(List.of(new Effect.Repeat(List.of(new Effect.FlipCoins(new Selection.You())), until))));

    /** What is true of the coins that "you" flipped for this spell or ability. */
    @Rule("705.2")
    static final Parser<Condition> FLIPPED = phrase("you")
            .then(Parser.<Condition>anyOf(
                    phrase("lose a flip").thenReturn(new Condition.LostFlip(new Selection.You())),
                    phrase("win")
                            .then(Amounts.NUMBER)
                            .followedBy(phrase("or more flips"))
                            .map(amount -> new Condition.Compare(
                                    new Amount.FlipsWon(new Selection.You()), Comparison.AT_LEAST, amount))));

    /** What happens after the flips, as in "If you win two or more flips, …" and "… has no effect". */
    @Rule({"101.3", "608.2c", "705.2"})
    static final Parser<Phrase<List<Effect>>> IF_FLIPPED = sequence(
            opening("if").then(FLIPPED).followedBy(","),
            Parser.anyOf(
                    References.THIS
                            .then(phrase("has no effect"))
                            .followedBy(".")
                            .thenReturn(Phrase.of(List.<Effect>of(new Effect.HasNoEffect()))),
                    Clauses.SENTENCE),
            (condition, effects) -> effects.map(then -> List.of(new Effect.If(condition, then, List.of()))));

    /**
     * Players exile cards and compare them, and the tied players go on until one of them has the greatest. The
     * sentences stay in the order of the card: the engine follows the one about the tie before it gives the turn.
     */
    @Rule({"500.7", "608.2c"})
    static final Parser<Phrase<List<Effect>>> CONTEST = sequence(
            References.PLAYERS
                    .followedBy(phrase("exiles the top card of their library"))
                    .followedBy(".")
                    .followedBy(phrase("The player who exiled the card with the greatest")),
            Amounts.STAT
                    .followedBy(phrase("takes an extra turn after this one"))
                    .followedBy(".")
                    .followedBy(phrase("If two or more players' cards are tied for greatest,"
                            + " the tied players repeat this process until the tie is broken"))
                    .followedBy("."),
            (players, stat) -> players.map(all -> contest(all, stat)));

    @Rule({"101.4", "110.2a", "608.2f"})
    static final Parser<Phrase<List<Effect>>> AUCTION = opening("exile all")
            .then(Nouns.PERMANENT)
            .followedBy(".")
            .followedBy(phrase("Starting with you, each player chooses one of the exiled cards"
                    + " and puts it onto the battlefield tapped under their control"))
            .followedBy(".")
            .followedBy(phrase("Repeat this process until all cards exiled this way have been chosen"))
            .followedBy(".")
            .map(filter -> Phrase.of(auction(filter)));

    private Processes() {}

    private static List<Effect> contest(Selection.OfPlayers players, Stat stat) {
        var compared = new Selection.JustExiled();
        var greatest = new Objects(Zone.EXILE, new ObjectFilter.WithExtreme(Extreme.GREATEST, stat, compared));
        var tied = new Condition.Tied(Extreme.GREATEST, stat, compared);
        return List.of(
                exileTopCards(players),
                new Effect.TakeExtraTurn(
                        new Selection.WhoExiled(new Selection.Every(greatest)), new TurnReference.ThisTurn()),
                new Effect.If(
                        tied,
                        List.of(new Effect.Repeat(
                                List.of(exileTopCards(new Selection.TiedPlayers())), new Condition.Unless(tied))),
                        List.of()));
    }

    /** Players each exile the top card of their own library. */
    @Rule({"406.2", "701.13a"})
    private static Effect exileTopCards(Selection.OfPlayers players) {
        return new Effect.Exile(
                new Selection.Top(Amount.of(1), new PlayerZone.Library(players)), List.of(new Exiling.By(players)));
    }

    private static List<Effect> auction(ObjectFilter filter) {
        var exiled = new Selection.Exiled();
        var player = new Selection.CurrentPlayer();
        var turn = new Effect.Move(
                new Selection.Chosen(player, Amount.of(1), exiled),
                new Destination.Battlefield(List.of(new Entering.Tapped(), new Entering.UnderControlOf(player))));
        return List.of(
                new Effect.Exile(new Selection.Every(new Objects(Zone.BATTLEFIELD, filter))),
                new Effect.Repeat(
                        List.of(new Effect.EachInTurn(new Selection.You(), List.of(turn))),
                        new Condition.Compare(new Amount.Count(exiled), Comparison.EQUAL, Amount.of(0))));
    }
}
