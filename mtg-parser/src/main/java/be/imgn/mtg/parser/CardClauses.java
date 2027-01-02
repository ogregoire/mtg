package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.card.NameChoice;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Entering;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.GuessOutcome;
import be.imgn.mtg.oracle.value.Quantity;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.function.Function;

/** What effects do with cards that are not permanents or spells. */
@Rule("701.23a")
final class CardClauses {
    /** The owner of each object that moves. */
    @Rule("108.3")
    static final Destination TAPPED = new Destination.Battlefield(List.of(new Entering.Tapped()));

    @Rule("701.23a")
    static final Parser<Phrase<Selection.OfPlayers>> LIBRARIES = Parser.<Phrase<Selection.OfPlayers>>anyOf(
            phrase("your library").thenReturn(Phrase.of(new Selection.You())),
            Words.TARGET
                    .then(Parser.anyOf(
                            phrase("opponent's").thenReturn(PlayerGroup.OPPONENTS),
                            phrase("player's").thenReturn(PlayerGroup.ALL)))
                    .followedBy(phrase("library"))
                    .map(group -> scope -> {
                        var owner = scope.target(new Target(Amount.of(1), new TargetKind.Players(group)));
                        scope.mention((Selection.OfPlayers) owner);
                        return owner;
                    }));

    static final Parser<Phrase<Effect>> SEARCH = sequence(
            opening("search").then(LIBRARIES).followedBy(phrase("for")),
            Parser.<Quantity>anyOf(
                    phrase("up to").then(Amounts.NUMBER).map(Quantity.UpTo::new),
                    phrase("any number of").thenReturn(new Quantity.AnyNumber()),
                    phrase("a", "an").thenReturn(Amount.of(1))),
            Nouns.CARD,
            (libraries, quantity, cards) -> scope -> {
                var searched = libraries.in(scope);
                scope.mention(new Selection.Found());
                return new Effect.Search(new Selection.You(), new PlayerZone.Library(searched), quantity, cards);
            });

    /** The card that a search found, after "that". */
    static final Parser<Phrase<Selection.OfObjects>> THAT_FOUND = phrase("card").thenReturn(Scope::cards);

    /** The cards that a search found, when the text does not say "that card". */
    static final Parser<Phrase<Selection.OfObjects>> FOUND_BUT_THAT =
            phrase("those cards", "it", "them").thenReturn(Scope::cards);

    static final Parser<Phrase<Selection.OfObjects>> FOUND =
            anyOf(phrase("that").then(THAT_FOUND), FOUND_BUT_THAT);

    /** How a permanent enters, after "the battlefield": under the control of "you", tapped, or as usual. */
    @Rule({"110.2a", "110.5b"})
    static final Parser<Destination>.OrEmpty ENTERING = phrase("under your control")
            .<Destination>thenReturn(
                    new Destination.Battlefield(List.of(new Entering.UnderControlOf(new Selection.You()))))
            .or(phrase("tapped").thenReturn(TAPPED))
            .orElse(new Destination.Battlefield());

    /** Where the cards that a search found are put. */
    @Rule("701.23a")
    static final Parser<Destination> FOUND_DESTINATION = Parser.<Destination>anyOf(
            phrase("into your")
                    .then(Parser.<Destination>anyOf(
                            phrase("graveyard").thenReturn(new PlayerZone.Graveyard(new Selection.You())),
                            phrase("hand").thenReturn(new PlayerZone.Hand(new Selection.You())))),
            phrase("onto the battlefield").then(ENTERING),
            phrase("back in any order").thenReturn(new Destination.OnTop(new PlayerZone.Library(new Selection.You()))));

    /** The cards that a search found are revealed, after "reveal". */
    static final Parser<Phrase<Effect>> REVEAL_FOUND =
            FOUND.map(cards -> cards.map(found -> new Effect.Reveal(new Selection.You(), found)));

    /** The card that a search found is put somewhere, after "put that". */
    static final Parser<Phrase<Effect>> PUT_THAT_FOUND = sequence(THAT_FOUND, FOUND_DESTINATION, CardClauses::moved);

    /** The cards that a search found are put somewhere, after "put", when the text does not say "that card". */
    static final Parser<Phrase<Effect>> PUT_FOUND = sequence(FOUND_BUT_THAT, FOUND_DESTINATION, CardClauses::moved);

    /** What happens to the cards that a search found. */
    static final Parser<Phrase<Effect>> FOUND_CARDS = anyOf(
            opening("reveal").then(REVEAL_FOUND),
            opening("put").then(anyOf(phrase("that").then(PUT_THAT_FOUND), PUT_FOUND)));

    /** The cards on top of a library. */
    @Rule("401.1")
    static final Parser<Phrase<Selection.OfObjects>> TOP = phrase("the top")
            .then(sequence(
                    Parser.anyOf(
                            phrase("card of").thenReturn(Amount.of(1)), Amounts.NUMBER.followedBy(phrase("cards of"))),
                    LIBRARIES,
                    (amount, libraries) ->
                            libraries.map(players -> new Selection.Top(amount, new PlayerZone.Library(players)))));

    @Rule("701.20e")
    static final Parser<Phrase<Effect>> LOOK = opening("look at")
            .then(Parser.<Phrase<Selection.OfObjects>>anyOf(
                    References.TARGET_PLAYERS
                            .followedBy("'s")
                            .followedBy(phrase("hand"))
                            .map(players -> players.map(owner -> new Selection.Every(
                                    new Objects(new PlayerZone.Hand(owner), new ObjectFilter.Any())))),
                    TOP))
            .map(cards -> scope -> {
                var shown = cards.in(scope);
                scope.mention(new Selection.LookedAt());
                return new Effect.Look(new Selection.You(), shown);
            });

    /** The cards on top of a library are revealed, after "reveal". */
    @Rule("701.20a")
    static final Parser<Phrase<Effect>> REVEAL_TOP = TOP.map(cards -> scope -> {
        var shown = cards.in(scope);
        scope.mention(new Selection.Revealed());
        return new Effect.Reveal(new Selection.You(), shown);
    });

    /** The kind of card that ends a revealing, as in "until you reveal a land card". */
    @Rule({"201.4", "608.2c"})
    static final Parser<ObjectFilter> UNTIL_CARD = phrase("a", "an")
            .then(Nouns.CARD)
            .optionallyFollowedBy(
                    phrase("with that name").thenReturn(new ObjectFilter.WithName(new NameChoice.ChosenCardName())),
                    (cards, name) -> Nouns.allOf(List.of(cards, name)));

    /** "You" reveal cards from the top of your library until a card of a kind is revealed, after "reveal". */
    @Rule({"608.2c", "701.20a"})
    static final Parser<Phrase<Effect>> REVEAL_UNTIL = phrase("cards from the top of your library until you reveal")
            .then(UNTIL_CARD)
            .map(card -> revealUntil(card).apply(new Selection.You()));

    /** The cards that were revealed from a library and are still in it go to its bottom, after "put". */
    @Rule({"401.4", "701.20b"})
    static final Parser<Phrase<Effect>> REVEALED_ON_BOTTOM = phrase(
                    "the revealed cards on the bottom of your library in any order")
            .thenReturn(scope -> new Effect.Move(
                    scope.revealed(), new Destination.OnBottom(new PlayerZone.Library(new Selection.You()))));

    /**
     * The cards that were revealed from a library, except the one that ended the revealing, after "exile all other
     * cards".
     */
    @Rule("701.20b")
    static final Parser<Phrase<Effect>> OTHER_REVEALED =
            phrase("revealed this way").thenReturn(scope -> new Effect.Exile(scope.otherRevealed()));

    /**
     * The player who revealed cards from the top of their library puts the card that ended it onto the battlefield, and
     * so controls it, and the others on the bottom, after "the player puts that".
     */
    @Rule({"110.2a", "401.4", "701.20b"})
    static final Parser<Phrase<List<Effect>>> SORTS = phrase(
                    "card onto the battlefield and the rest on the bottom of their library in any order")
            .thenReturn(scope -> {
                var library = scope.revealedFrom();
                var card = scope.cards();
                return List.of(
                        new Effect.Move(
                                card,
                                new Destination.Battlefield(List.of(new Entering.UnderControlOf(library.player())))),
                        new Effect.Move(scope.otherRevealed(), new Destination.OnBottom(library)));
            });

    /** The cards that are chosen among those that the words before mentioned, after the words that say how many. */
    @Rule("608.2d")
    static final Parser<Function<Quantity, Phrase<Effect>>> CARDS_FROM_IT =
            Nouns.CARD.followedBy(phrase("from it")).map(cards -> quantity -> chosenFromIt(quantity, cards));

    /** One card that is chosen among them and that words before "card" describe, after "a". */
    @Rule("608.2d")
    static final Parser<Phrase<Effect>> DESCRIBED_CARD_FROM_IT =
            Nouns.DESCRIBED_CARD.followedBy(phrase("from it")).map(cards -> chosenFromIt(Amount.of(1), cards));

    /** One card that is chosen among them, after "a card". */
    @Rule("608.2d")
    static final Parser<Phrase<Effect>> CARD_FROM_IT = sequence(
            Nouns.CARD_QUALITY.orElse(new ObjectFilter.Any()),
            phrase("from it"),
            (cards, _) -> chosenFromIt(Amount.of(1), cards));

    /** What to do with all the cards that were revealed, after "put all". */
    static final Parser<Phrase<List<Effect>>> SORTED = Nouns.CARD
            .followedBy(
                    phrase("revealed this way into your hand and the rest on the bottom of your library in any order"))
            .map(filter -> scope -> {
                var library = new PlayerZone.Library(new Selection.You());
                var revealed = ObjectFilter.among(scope.revealed());
                return List.of(
                        new Effect.Move(
                                inYourLibrary(Nouns.allOf(List.of(filter, revealed))),
                                new PlayerZone.Hand(new Selection.You())),
                        new Effect.Move(
                                new Selection.In(library, scope.revealed()), new Destination.OnBottom(library)));
            });

    /** What the player whom the words before are about may do with the card. */
    @Rule({"110.2a", "608.2d"})
    static final Parser<Phrase<Effect>> PLAYER_MAY = opening("the player may")
            .then(FOUND_CARDS)
            .map(action -> scope -> {
                var player = scope.thatPlayer();
                return new Effect.May(player, List.of(action.in(scope)));
            });

    /** What happens to a card that was found if it is of a kind, and otherwise, after "If". */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> DEPENDING_ON_TYPE = sequence(
            phrase("it's").then(Words.ARTICLE).then(Nouns.CARD).followedBy(","),
            anyOf(FOUND_CARDS, PLAYER_MAY).followedBy("."),
            phrase("Otherwise")
                    .followedBy(",")
                    .then(FOUND_CARDS)
                    .followedBy(".")
                    .optional(),
            (filter, then, otherwise) -> scope -> {
                var condition = new Condition.Matches(scope.cards(), filter);
                var first = List.of(then.in(scope));
                return List.of(new Effect.If(
                        condition,
                        first,
                        otherwise.map(effect -> List.of(effect.in(scope))).orElse(List.of())));
            });

    /** Each player decides and chooses, and then all the chosen cards move at the same time. */
    @Rule({"101.4", "110.2a", "608.2d"})
    static final Parser<Function<Selection.OfPlayers, List<Effect>>> MAY_PUT_FROM_HAND = phrase("put")
            .then(Words.ARTICLE)
            .then(Nouns.CARD)
            .followedBy(phrase("from their hand onto the battlefield"))
            .map(filter -> choosers -> {
                var each = new Selection.CurrentPlayer();
                var chosen = new Selection.Chosen(each, Amount.of(1), new Objects(new PlayerZone.Hand(each), filter));
                return List.of(
                        new Effect.May(choosers, List.of(new Effect.Move(chosen, new Destination.Battlefield()))));
            });

    /** A player puts their hand on the bottom of their library and draws as many cards, after "puts". */
    @Rule({"401.4", "608.2c"})
    static final Parser<Function<Selection.OfPlayers, List<Effect>>> REPLACE_HAND = phrase(
                    "the cards in their hand on the bottom of their library in any order")
            .followedBy(",")
            .followedBy(phrase("then draws that many cards"))
            .thenReturn(drawing -> List.of(
                    new Effect.Move(
                            new Selection.Every(new Objects(new PlayerZone.Hand(drawing), new ObjectFilter.Any())),
                            new Destination.OnBottom(new PlayerZone.Library(drawing))),
                    new Effect.Draw(drawing, new Amount.Count(new Selection.MovedTo(Zone.LIBRARY)))));

    /**
     * A player chooses a card name and reveals the top card of their library, which goes to their hand if it has that
     * name; otherwise it is put into the graveyard and the player is dealt damage. This follows "chooses". Nothing
     * happens if there is no card to reveal.
     */
    @Rule({"201.4", "608.2c"})
    static final Parser<Function<Selection.OfPlayers, Phrase<List<Effect>>>> NAMES_AND_REVEALS = sequence(
            phrase("a card name, then reveals the top card of their library")
                    .followedBy(".")
                    .followedBy(phrase("If that card has the chosen name, that player puts it into their hand"))
                    .followedBy(".")
                    .followedBy(phrase("Otherwise, they put it into their graveyard and")),
            References.THIS_OBJECT.followedBy(phrase("deals")),
            Amounts.NUMBER.followedBy(phrase("damage to them")),
            (_, source, damage) -> player -> scope -> {
                var card = new Selection.Revealed();
                return List.of(
                        new Effect.ChooseCardName(player),
                        new Effect.Reveal(player, new Selection.Top(Amount.of(1), new PlayerZone.Library(player))),
                        new Effect.If(
                                new Condition.Matches(card, new ObjectFilter.WithName(new NameChoice.ChosenCardName())),
                                List.of(new Effect.Move(card, new PlayerZone.Hand(player))),
                                List.of(
                                        new Effect.Move(card, new PlayerZone.Graveyard(player)),
                                        new Effect.DealDamage(source.in(scope), damage, player))));
            });

    /** What a player guesses without seeing it, as in "guesses whether a card with that name is in your hand". */
    @Rule({"201.4", "608.2d"})
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> GUESSES = phrase(
                    "guesses whether a card with that name is in your hand")
            .thenReturn(players -> Phrase.of(new Effect.Guess(
                    players,
                    new Condition.Exists(new Objects(
                            new PlayerZone.Hand(new Selection.You()),
                            new ObjectFilter.WithName(new NameChoice.ChosenCardName()))))));

    /** How the player who guessed did, as in "your opponent guessed wrong". */
    @Rule("608.2c")
    static final Parser<Phrase<Condition>> GUESSED = phrase("your opponent guessed")
            .then(anyOf(
                    phrase("right").thenReturn(GuessOutcome.RIGHT),
                    phrase("wrong").thenReturn(GuessOutcome.WRONG)))
            .map(outcome -> scope -> new Condition.Guessed(scope.thatPlayer(), outcome));

    private CardClauses() {}

    /** Players reveal cards from the top of their library until a card of a kind is revealed. */
    @Rule({"608.2c", "701.20a"})
    static Function<Selection.OfPlayers, Phrase<Effect>> revealUntil(ObjectFilter card) {
        return players -> scope -> {
            var library = new PlayerZone.Library(players);
            scope.revealUntil(library, card);
            return new Effect.Reveal(players, new Selection.TopUntil(library, card));
        };
    }

    /**
     * Returns players as a subject when they are described and not just named: the words that follow say "their",
     * "they" and "the player" of them, so they are said once.
     */
    @Rule("608.2c")
    static Selection.OfPlayers once(Selection.OfPlayers players, Scope scope) {
        return players instanceof Selection.ControllerOf || players instanceof Selection.OwnerOf
                ? scope.subject(players)
                : players;
    }

    private static Phrase<Effect> moved(Phrase<Selection.OfObjects> cards, Destination destination) {
        return cards.map(moved -> new Effect.Move(moved, destination));
    }

    private static Phrase<Effect> chosenFromIt(Quantity quantity, ObjectFilter cards) {
        return scope -> {
            var among = scope.cards();
            scope.mention(new Selection.ChosenCards());
            return new Effect.ChooseCards(new Selection.You(), quantity, cards, among);
        };
    }

    private static Selection.OfObjects inYourLibrary(ObjectFilter cards) {
        return new Selection.Every(new Objects(new PlayerZone.Library(new Selection.You()), cards));
    }
}
