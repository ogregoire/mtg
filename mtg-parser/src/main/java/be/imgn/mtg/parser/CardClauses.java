package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.ability.TargetSpec;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.EntryStatus;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Quantity;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.function.Function;

/** What effects do with cards that are not permanents or spells. */
@Rule("701.23a")
final class CardClauses {
    @Rule("701.23a")
    static final Parser<Phrase<Selection.OfPlayers>> LIBRARIES = Parser.<Phrase<Selection.OfPlayers>>anyOf(
            phrase("your library").thenReturn(Phrase.of(new Selection.You())),
            opening("target")
                    .then(Parser.anyOf(
                            phrase("opponent's").thenReturn(PlayerGroup.OPPONENTS),
                            phrase("player's").thenReturn(PlayerGroup.ALL)))
                    .followedBy(phrase("library"))
                    .map(group -> scope -> {
                        var owner = scope.target(new TargetSpec(Quantity.exactly(1), new TargetKind.OnePlayer(group)));
                        scope.mention((Selection.OfPlayers) owner);
                        return owner;
                    }));

    static final Parser<Phrase<Effect>> SEARCH = sequence(
            opening("search").then(LIBRARIES).followedBy(phrase("for")),
            Parser.<Quantity>anyOf(
                    phrase("up to").then(Amounts.NUMBER).map(Quantity.UpTo::new),
                    phrase("a", "an").thenReturn(Quantity.exactly(1))),
            Nouns.CARD,
            (libraries, quantity, cards) -> scope -> {
                var searched = libraries.in(scope);
                scope.mention(new Selection.Found());
                return new Effect.Search(new Selection.You(), searched, quantity, cards);
            });

    static final Parser<Phrase<Selection.OfObjects>> FOUND =
            phrase("that card", "those cards", "it", "them").thenReturn(Scope::found);

    /** What happens to the cards that a search found. */
    static final Parser<Phrase<Effect>> FOUND_CARDS = anyOf(
            opening("reveal").then(FOUND).map(cards -> cards.map(Effect.Reveal::new)),
            sequence(
                    opening("put").then(FOUND),
                    Parser.anyOf(
                            phrase("into your graveyard").thenReturn(new Destination.OwnersZone(Zone.GRAVEYARD)),
                            phrase("into your hand").thenReturn(new Destination.OwnersZone(Zone.HAND)),
                            phrase("onto the battlefield tapped").thenReturn(battlefield(EntryStatus.TAPPED)),
                            phrase("onto the battlefield under your control", "onto the battlefield")
                                    .thenReturn(battlefield(EntryStatus.UNTAPPED))),
                    (cards, destination) -> cards.map(moved -> new Effect.Move(moved, destination))));

    /** The cards on top of a library. */
    @Rule("401.1")
    static final Parser<Phrase<Selection.OfObjects>> TOP = phrase("the top")
            .then(sequence(
                    Parser.anyOf(
                            phrase("card of").thenReturn(Amount.of(1)), Amounts.NUMBER.followedBy(phrase("cards of"))),
                    LIBRARIES,
                    (amount, libraries) -> libraries.map(players -> new Selection.TopOf(players, amount))));

    @Rule({"701.20a", "701.20e"})
    static final Parser<Phrase<Effect>> SHOW = Parser.<Function<Selection.OfObjects, Effect>>anyOf(
                    opening("look at").thenReturn(cards -> new Effect.Look(new Selection.You(), cards)),
                    opening("reveal").thenReturn(Effect.Reveal::new))
            .flatMap(effect -> TOP.map(cards -> scope -> {
                var shown = cards.in(scope);
                scope.mention(new Selection.Found());
                return effect.apply(shown);
            }));

    @Rule("401.4")
    static final Parser<Phrase<Effect>> PUT_BACK = opening("put")
            .then(FOUND)
            .followedBy(phrase("back in any order"))
            .map(cards -> cards.map(moved -> new Effect.Move(moved, Destination.Library.TOP)));

    @Rule("608.2d")
    static final Parser<Phrase<Effect>> CHOOSE_CARD = sequence(
            opening("you choose").then(Costs.QUANTITY),
            Nouns.CARD.followedBy(phrase("from it")),
            (quantity, cards) -> scope -> new Effect.ChooseCards(new Selection.You(), quantity, cards, scope.found()));

    /** What to do with all the cards that were revealed. */
    static final Parser<Phrase<List<Effect>>> SORT_CARDS = opening("put all")
            .then(Nouns.CARD)
            .followedBy(
                    phrase("revealed this way into your hand and the rest on the bottom of your library in any order"))
            .map(filter -> scope -> {
                var revealed = new ObjectFilter.Among(scope.found());
                return List.of(
                        new Effect.Move(
                                inLibrary(Nouns.allOf(List.of(filter, revealed))),
                                new Destination.OwnersZone(Zone.HAND)),
                        new Effect.Move(inLibrary(revealed), Destination.Library.BOTTOM));
            });

    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> DEPENDING_ON_TYPE = sequence(
            phrase("If it's a").then(Nouns.CARD).followedBy(","),
            FOUND_CARDS.followedBy("."),
            phrase("Otherwise").followedBy(",").then(FOUND_CARDS).followedBy("."),
            (filter, then, otherwise) -> scope -> List.of(new Effect.If(
                    new Condition.Matches(scope.found(), filter),
                    List.of(then.in(scope)),
                    List.of(otherwise.in(scope)))));

    private CardClauses() {}

    static Destination battlefield(EntryStatus status) {
        return new Destination.Battlefield(new Selection.You(), status);
    }

    private static Selection.OfObjects inLibrary(ObjectFilter cards) {
        return new Selection.Every(new Objects(Zone.LIBRARY, cards));
    }
}
