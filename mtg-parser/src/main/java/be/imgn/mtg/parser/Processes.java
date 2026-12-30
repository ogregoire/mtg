package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.EntryStatus;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.CoinSide;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Quantity;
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

    private static List<Effect> auction(ObjectFilter filter) {
        var exiled = new Objects(Zone.EXILE, new ObjectFilter.Among(new Selection.Moved(Zone.EXILE)));
        var player = new Selection.Current();
        var turn = new Effect.Move(
                new Selection.Chosen(player, Quantity.exactly(1), exiled),
                new Destination.Battlefield(player, EntryStatus.TAPPED));
        return List.of(
                new Effect.Move(
                        new Selection.Every(new Objects(Zone.BATTLEFIELD, filter)),
                        new Destination.OwnersZone(Zone.EXILE)),
                new Effect.Repeat(
                        List.of(new Effect.EachInTurn(new Selection.You(), List.of(turn))),
                        new Condition.Compare(new Amount.Count(exiled), Comparison.EQUAL, Amount.of(0))));
    }
}
