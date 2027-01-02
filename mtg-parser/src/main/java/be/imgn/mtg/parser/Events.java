package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.function.Function;

/** What triggered abilities wait for. */
@Rule("603.1")
final class Events {
    static final Parser<ObjectFilter> SUBJECT = anyOf(
            References.THIS
                    .then(phrase("or another"))
                    .then(Nouns.PERMANENT)
                    .map(filter -> Nouns.oneOf(List.of(ObjectFilter.self(), Nouns.allOf(List.of(other(), filter))))),
            References.THIS.thenReturn(ObjectFilter.self()),
            References.ATTACHED.map(ObjectFilter::among),
            phrase("a source an opponent controls")
                    .thenReturn(new ObjectFilter.ControlledBy(new Selection.EachPlayer(PlayerGroup.OPPONENTS))),
            phrase("a", "an").then(Nouns.PERMANENT),
            phrase("another").then(Nouns.PERMANENT).map(filter -> Nouns.allOf(List.of(other(), filter))));

    static final Parser<Selection.OfPlayers> PLAYER = anyOf(
            phrase("you").thenReturn(new Selection.You()),
            phrase("a player").thenReturn(new Selection.EachPlayer(PlayerGroup.ALL)),
            phrase("an opponent").thenReturn(new Selection.EachPlayer(PlayerGroup.OPPONENTS)));

    static final Parser<DamageKind> DEALS_DAMAGE = anyOf(
            phrase("deals combat damage").thenReturn(DamageKind.COMBAT),
            phrase("deals damage").thenReturn(DamageKind.ANY));

    static final Parser<Function<ObjectFilter, Phrase<EventPattern>>> OF_OBJECTS = anyOf(
            phrase("enters").thenReturn(subject -> about(subject, EventPattern.enters(subject))),
            phrase("dies").thenReturn(subject -> about(subject, EventPattern.dies(subject))),
            phrase("is put into a graveyard from the battlefield")
                    .thenReturn(subject ->
                            about(subject, new EventPattern.ZoneChange(subject, Zone.BATTLEFIELD, Zone.GRAVEYARD))),
            phrase("attacks or blocks")
                    .thenReturn(subject -> about(
                            subject,
                            new EventPattern.AnyOf(List.of(
                                    new EventPattern.Attack(subject), new EventPattern.BecomesBlocking(subject))))),
            phrase("blocks or becomes blocked by a")
                    .then(Nouns.PERMANENT)
                    .map(other -> subject -> fights(subject, other)),
            phrase("is returned to a player's hand").thenReturn(Events::returned),
            phrase("attacks").thenReturn(subject -> about(subject, new EventPattern.Attack(subject))),
            phrase("blocks").thenReturn(Events::blocks),
            phrase("becomes blocked by a", "becomes blocked by an")
                    .then(Nouns.PERMANENT)
                    .map(blockers -> subject -> blockedBy(subject, blockers)),
            phrase("becomes blocked").thenReturn(subject -> about(subject, new EventPattern.BecomesBlocked(subject))),
            sequence(
                    DEALS_DAMAGE.followedBy(phrase("to")),
                    PLAYER,
                    (kind, player) -> subject -> damage(subject, player, kind)),
            sequence(
                    DEALS_DAMAGE.followedBy(phrase("to")),
                    phrase("a", "an").then(Nouns.PERMANENT),
                    (kind, permanents) -> subject -> damageTo(subject, permanents, kind)),
            DEALS_DAMAGE.<Function<ObjectFilter, Phrase<EventPattern>>>map(kind -> subject ->
                    about(subject, new EventPattern.DealsDamage(subject, DamageRecipients.Anything.ANYTHING, kind))),
            phrase("is tapped for mana")
                    .thenReturn(subject -> about(
                            subject,
                            new EventPattern.TappedForMana(subject, new Selection.EachPlayer(PlayerGroup.ALL)))),
            phrase("is dealt damage")
                    .thenReturn(subject ->
                            about(subject, new EventPattern.IsDealtDamage(new Objects(Zone.BATTLEFIELD, subject)))),
            phrase("becomes the target of a spell or ability").thenReturn(Events::targeted),
            phrase("becomes tapped").thenReturn(subject -> about(subject, new EventPattern.BecomesTapped(subject))),
            phrase("becomes untapped")
                    .thenReturn(subject -> about(subject, new EventPattern.BecomesUntapped(subject))));

    static final Parser<Function<Selection.OfPlayers, Phrase<EventPattern>>> OF_PLAYERS = anyOf(
            phrase("casts a card", "cast a card").thenReturn(player -> cast(ObjectFilter.State.CARD, player)),
            phrase("casts", "cast")
                    .then(phrase("a", "an"))
                    .then(sequence(
                            Nouns.KIND_OF_SPELL,
                            phrase("with mana value equal to")
                                    .then(Amounts.THE_NUMBER_OF)
                                    .<ObjectFilter>map(value ->
                                            new ObjectFilter.WithStat(Stat.MANA_VALUE, Comparison.EQUAL, value))
                                    .or(Nouns.LIKE_EXILED)
                                    .orElse(new ObjectFilter.Any()),
                            (spells, value) -> Nouns.allOf(List.of(spells, value))))
                    .map(spells -> player -> cast(spells, player)),
            phrase("discards", "discard")
                    .then(phrase("a", "an"))
                    .then(Nouns.CARD)
                    .map(cards -> player -> discards(cards, player)),
            phrase("draws a card", "draw a card")
                    .thenReturn(player ->
                            player(new EventPattern.CardDraw(player), new Selection.FromEvent(EventRole.PLAYER))),
            phrase("taps a")
                    .then(Nouns.PERMANENT)
                    .followedBy(phrase("for mana"))
                    .map(permanents -> player -> player(
                            new EventPattern.TappedForMana(permanents, player),
                            new Selection.ControllerOf(new Selection.FromEvent(EventRole.OBJECT)))),
            anyOf(string("'re dealt damage"), phrase("is dealt damage"))
                    .thenReturn(player -> player(
                            new EventPattern.IsDealtDamage(new DamageRecipients.Players(player)),
                            new Selection.FromEvent(EventRole.PLAYER))),
            phrase("gains life", "gain life")
                    .thenReturn(player ->
                            player(new EventPattern.LifeGain(player), new Selection.FromEvent(EventRole.PLAYER))));

    /** What a spell or ability of an opponent does. */
    @Rule("603.2")
    static final Parser<Phrase<EventPattern>> CAUSED = phrase("a spell or ability an opponent controls causes")
            .then(sequence(
                    phrase("a").then(Nouns.PERMANENT),
                    phrase("to be put into your graveyard from the battlefield"),
                    (permanents, _) -> about(
                            permanents,
                            new EventPattern.ZoneChange(
                                    permanents, Zone.BATTLEFIELD, new PlayerZone.Graveyard(new Selection.You())))))
            .map(event -> event.map(Events::byOpponent));

    /** A shuffle that a spell or ability causes, which the shuffles of the rules are not. */
    @Rule({"603.2", "701.24a"})
    static final Parser<Phrase<EventPattern>> SHUFFLED = phrase("a spell or ability causes")
            .then(anyOf(
                    phrase("a player").<Selection.OfPlayers>thenReturn(new Selection.EachPlayer(PlayerGroup.ALL)),
                    phrase("an opponent").thenReturn(new Selection.EachPlayer(PlayerGroup.OPPONENTS))))
            .followedBy(phrase("to shuffle their library"))
            .map(player -> player(
                    new EventPattern.CausedBy(new EventPattern.Shuffle(player), new ObjectFilter.Any()),
                    new Selection.FromEvent(EventRole.PLAYER)));

    /** An event that this card can wait for while it is in a hand. */
    @Rule("113.6k")
    static final Parser<Phrase<EventPattern>> IN_HAND = phrase(
                    "When a spell or ability an opponent controls causes you to discard this card")
            .thenReturn(about(
                    ObjectFilter.self(),
                    byOpponent(new EventPattern.Discard(new Selection.You(), ObjectFilter.self()))));

    static final Parser<TurnPart> STEP = anyOf(
            phrase("upkeep").thenReturn(TurnPart.UPKEEP),
            phrase("draw step").thenReturn(TurnPart.DRAW),
            phrase("end step").thenReturn(TurnPart.END));

    /**
     * A step that is named without a player, as in "each upkeep" and "the end step", is the step of whoever is the
     * active player by then; "each player's upkeep" names the players.
     */
    @Rule({"102.1", "505.1a", "603.2b"})
    static final Parser<Phrase<EventPattern>> BEGINNING = phrase("the beginning of")
            .then(anyOf(
                    phrase("your").then(STEP).map(part -> begins(part, new Selection.You())),
                    phrase("your first main phase")
                            .thenReturn(player(
                                    new EventPattern.PhaseBegins(Phase.PRECOMBAT_MAIN, new Selection.You()),
                                    new Selection.FromEvent(EventRole.PLAYER))),
                    phrase("each player's")
                            .then(STEP)
                            .map(part -> begins(part, new Selection.EachPlayer(PlayerGroup.ALL))),
                    phrase("each opponent's")
                            .then(STEP)
                            .map(part -> begins(part, new Selection.EachPlayer(PlayerGroup.OPPONENTS))),
                    phrase("each player's first main phase")
                            .thenReturn(player(
                                    new EventPattern.PhaseBegins(
                                            Phase.PRECOMBAT_MAIN, new Selection.EachPlayer(PlayerGroup.ALL)),
                                    new Selection.FromEvent(EventRole.PLAYER))),
                    phrase("each").then(STEP).map(part -> begins(part, new Selection.ActivePlayer())),
                    phrase("the end step").thenReturn(begins(TurnPart.END, new Selection.ActivePlayer()))));

    static final Parser<Phrase<EventPattern>> TRIGGER = anyOf(
            phrase("Whenever", "When")
                    .then(anyOf(
                            CAUSED,
                            SHUFFLED,
                            sequence(PLAYER, OF_PLAYERS, (player, event) -> event.apply(player)),
                            sequence(SUBJECT, OF_OBJECTS, (subject, event) -> event.apply(subject)))),
            phrase("When").then(Conditions.CONDITION).map(state -> Phrase.of(new EventPattern.StateHolds(state))),
            phrase("At").then(BEGINNING));

    private Events() {}

    private static EventPattern byOpponent(EventPattern event) {
        return new EventPattern.CausedBy(
                event, new ObjectFilter.ControlledBy(new Selection.EachPlayer(PlayerGroup.OPPONENTS)));
    }

    private static ObjectFilter other() {
        return new ObjectFilter.Other(new Selection.This());
    }

    /** An event that later words can call "it" or "that creature". */
    @Rule("608.2k")
    private static Phrase<EventPattern> about(ObjectFilter subject, EventPattern event) {
        return scope -> {
            scope.mention(mentioned(subject, EventRole.OBJECT));
            return event;
        };
    }

    private static Selection.OfObjects mentioned(ObjectFilter subject, EventRole role) {
        return subject.equals(ObjectFilter.self()) ? new Selection.This() : new Selection.FromEvent(role);
    }

    /** An object becomes a target, and later words can refer to "that spell or ability". */
    @Rule({"115.1", "608.2k"})
    private static Phrase<EventPattern> targeted(ObjectFilter subject) {
        return scope -> {
            scope.mention(mentioned(subject, EventRole.OBJECT));
            scope.mentionCause(new Selection.FromEvent(EventRole.SPELL_OR_ABILITY));
            return new EventPattern.BecomesTarget(subject);
        };
    }

    private static Phrase<EventPattern> blocks(ObjectFilter subject) {
        return about(subject, new EventPattern.BecomesBlocking(subject));
    }

    @Rule({"509.3b", "509.3d"})
    private static Phrase<EventPattern> fights(ObjectFilter subject, ObjectFilter other) {
        return scope -> {
            // The creature of the event, not whichever creature the description means later (rule 603.2)
            scope.mention(mentioned(subject, EventRole.OBJECT));
            scope.mention((Selection.OfObjects) new Selection.FromEvent(EventRole.OTHER_CREATURE));
            return new EventPattern.AnyOf(
                    List.of(new EventPattern.Block(subject, other), new EventPattern.Block(other, subject)));
        };
    }

    /** A creature becomes blocked by a creature of a kind, which later words call "that creature". */
    @Rule({"509.3c", "509.3d"})
    private static Phrase<EventPattern> blockedBy(ObjectFilter subject, ObjectFilter blockers) {
        return scope -> {
            scope.mention(subject instanceof Selection.Reference reference ? reference : new Selection.This());
            scope.mention((Selection.OfObjects) new Selection.FromEvent(EventRole.OTHER_CREATURE));
            return new EventPattern.Block(blockers, subject);
        };
    }

    private static Phrase<EventPattern> returned(ObjectFilter subject) {
        return scope -> {
            var object = mentioned(subject, EventRole.OBJECT);
            scope.mention(object);
            scope.mention((Selection.OfPlayers) new Selection.FromEvent(EventRole.PLAYER));
            return new EventPattern.ZoneChange(subject, Zone.BATTLEFIELD, Zone.HAND);
        };
    }

    private static Phrase<EventPattern> discards(ObjectFilter cards, Selection.OfPlayers player) {
        return player(new EventPattern.Discard(player, cards), new Selection.FromEvent(EventRole.PLAYER));
    }

    private static Phrase<EventPattern> damage(ObjectFilter subject, Selection.OfPlayers player, DamageKind kind) {
        return scope -> {
            scope.mention(mentioned(subject, EventRole.SOURCE));
            scope.mention((Selection.OfPlayers) new Selection.FromEvent(EventRole.PLAYER));
            return new EventPattern.DealsDamage(subject, new DamageRecipients.Players(player), kind);
        };
    }

    /**
     * Damage to a permanent, which later words call "that creature". A source that the text names otherwise, such as
     * "equipped creature", is not what those words mean; with any other source they are not clear.
     */
    @Rule("608.2k")
    private static Phrase<EventPattern> damageTo(ObjectFilter subject, ObjectFilter permanents, DamageKind kind) {
        return scope -> {
            if (!(subject instanceof Selection.Reference)) {
                scope.mention((Selection.OfObjects) new Selection.FromEvent(EventRole.SOURCE));
            }
            scope.mention((Selection.OfObjects) new Selection.FromEvent(EventRole.OBJECT));
            return new EventPattern.DealsDamage(subject, new Objects(Zone.BATTLEFIELD, permanents), kind);
        };
    }

    /** A spell that is cast, which later words call "that spell", and the player who casts it. */
    @Rule("608.2k")
    private static Phrase<EventPattern> cast(ObjectFilter spells, Selection.OfPlayers player) {
        return scope -> {
            scope.mentionSpell(new Selection.FromEvent(EventRole.OBJECT));
            scope.mention((Selection.OfPlayers) new Selection.FromEvent(EventRole.PLAYER));
            return new EventPattern.SpellCast(spells, player);
        };
    }

    private static Phrase<EventPattern> begins(TurnPart part, Selection.OfPlayers player) {
        return player(new EventPattern.StepBegins(part, player), new Selection.FromEvent(EventRole.PLAYER));
    }

    private static Phrase<EventPattern> player(EventPattern event, Selection.OfPlayers player) {
        return scope -> {
            scope.mention(player);
            return event;
        };
    }
}
