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
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.function.Function;

/** What triggered abilities wait for. */
@Rule("603.1")
final class Events {
    /** The object with the ability and any other of a kind, after the words for that object: "or another Elf". */
    static final Parser<ObjectFilter> OR_ANOTHER = phrase("or another")
            .then(Nouns.PERMANENT)
            .map(filter -> Nouns.oneOf(List.of(ObjectFilter.self(), Nouns.allOf(List.of(other(), filter)))));

    /** The object with the ability, and any other of a kind if the text goes on: "this creature or another Elf". */
    static final Parser<ObjectFilter> THIS_OR_ANOTHER =
            References.THIS.then(Events.OR_ANOTHER.orElse(ObjectFilter.self()));

    static final Parser<ObjectFilter> OPPOSING_SOURCE = phrase("source an opponent controls")
            .thenReturn(new ObjectFilter.ControlledBy(new Selection.EachPlayer(PlayerGroup.OPPONENTS)));

    static final Parser<ObjectFilter> ANOTHER =
            phrase("another").then(Nouns.PERMANENT).map(filter -> Nouns.allOf(List.of(other(), filter)));

    /** The objects that an event is about. */
    static final Parser<ObjectFilter> SUBJECT = anyOf(
            THIS_OR_ANOTHER,
            References.ATTACHED.map(ObjectFilter::among),
            phrase("a").then(anyOf(OPPOSING_SOURCE, Nouns.PERMANENT)),
            phrase("an").then(Nouns.PERMANENT),
            ANOTHER);

    static final Parser<Selection.OfPlayers> PLAYER = anyOf(
            phrase("you").thenReturn(new Selection.You()),
            phrase("a player").thenReturn(new Selection.EachPlayer(PlayerGroup.ALL)),
            phrase("an opponent").thenReturn(new Selection.EachPlayer(PlayerGroup.OPPONENTS)));

    static final Parser<DamageKind> DEALS_DAMAGE = phrase("deals")
            .then(anyOf(
                    phrase("combat damage").thenReturn(DamageKind.COMBAT),
                    phrase("damage").thenReturn(DamageKind.ANY)));

    /** What damage is dealt to, after "to": players, or permanents of a kind. */
    @Rule("120.1")
    static final Parser<Damaged> DAMAGED = Parser.<Damaged>anyOf(
            phrase("you").thenReturn((subject, kind) -> damage(subject, new Selection.You(), kind)),
            phrase("a")
                    .then(Parser.<Damaged>anyOf(
                            phrase("player")
                                    .thenReturn((subject, kind) ->
                                            damage(subject, new Selection.EachPlayer(PlayerGroup.ALL), kind)),
                            Nouns.PERMANENT.map(permanents -> (subject, kind) -> damageTo(subject, permanents, kind)))),
            phrase("an")
                    .then(Parser.<Damaged>anyOf(
                            phrase("opponent")
                                    .thenReturn((subject, kind) ->
                                            damage(subject, new Selection.EachPlayer(PlayerGroup.OPPONENTS), kind)),
                            Nouns.PERMANENT.map(
                                    permanents -> (subject, kind) -> damageTo(subject, permanents, kind)))));

    /** Damage that objects deal: to players, to permanents, or to anything if the text names nothing. */
    @Rule("120.1")
    static final Parser<Function<ObjectFilter, Phrase<EventPattern>>> DEALING = sequence(
            DEALS_DAMAGE,
            phrase("to")
                    .then(DAMAGED)
                    .orElse((subject, kind) -> about(
                            subject, new EventPattern.DealsDamage(subject, DamageRecipients.Anything.ANYTHING, kind))),
            (kind, damaged) -> subject -> damaged.to(subject, kind));

    /** What happens to objects, after "is", when the word is not "tapped", which a state can also be. */
    static final Parser<Function<ObjectFilter, Phrase<EventPattern>>> IS_BUT_TAPPED = anyOf(
            phrase("put into a graveyard from the battlefield")
                    .thenReturn(subject ->
                            about(subject, new EventPattern.ZoneChange(subject, Zone.BATTLEFIELD, Zone.GRAVEYARD))),
            phrase("returned to a player's hand").thenReturn(Events::returned),
            phrase("dealt damage")
                    .thenReturn(subject ->
                            about(subject, new EventPattern.IsDealtDamage(new Objects(Zone.BATTLEFIELD, subject)))));

    /** What a permanent is tapped for, after "is tapped". */
    @Rule("106.12")
    static final Parser<Function<ObjectFilter, Phrase<EventPattern>>> TAPPED_FOR_MANA = phrase("for mana")
            .thenReturn(subject ->
                    about(subject, new EventPattern.TappedForMana(subject, new Selection.EachPlayer(PlayerGroup.ALL))));

    /** What happens to objects, after "is". */
    static final Parser<Function<ObjectFilter, Phrase<EventPattern>>> IS =
            anyOf(IS_BUT_TAPPED, phrase("tapped").then(TAPPED_FOR_MANA));

    /** What objects become, after "becomes". */
    static final Parser<Function<ObjectFilter, Phrase<EventPattern>>> BECOMES = anyOf(
            phrase("blocked")
                    .then(phrase("by")
                            .then(Words.ARTICLE)
                            .then(Nouns.PERMANENT)
                            .<Function<ObjectFilter, Phrase<EventPattern>>>map(
                                    blockers -> subject -> blockedBy(subject, blockers))
                            .orElse(subject -> about(subject, new EventPattern.BecomesBlocked(subject)))),
            phrase("the target of a spell or ability").thenReturn(Events::targeted),
            phrase("tapped").thenReturn(subject -> about(subject, new EventPattern.BecomesTapped(subject))),
            phrase("untapped").thenReturn(subject -> about(subject, new EventPattern.BecomesUntapped(subject))));

    /** What objects do, or what happens to them, when the verb is not "is", which a state can also begin with. */
    static final Parser<Function<ObjectFilter, Phrase<EventPattern>>> OF_OBJECTS_BUT_IS = anyOf(
            phrase("enters").thenReturn(subject -> about(subject, EventPattern.enters(subject))),
            phrase("dies").thenReturn(subject -> about(subject, EventPattern.dies(subject))),
            phrase("attacks")
                    .then(phrase("or blocks")
                            .<Function<ObjectFilter, Phrase<EventPattern>>>thenReturn(subject -> about(
                                    subject,
                                    new EventPattern.AnyOf(List.of(
                                            new EventPattern.Attack(subject),
                                            new EventPattern.BecomesBlocking(subject)))))
                            .orElse(subject -> about(subject, new EventPattern.Attack(subject)))),
            phrase("blocks")
                    .then(phrase("or becomes blocked by")
                            .then(Words.ARTICLE)
                            .then(Nouns.PERMANENT)
                            .<Function<ObjectFilter, Phrase<EventPattern>>>map(
                                    other -> subject -> fights(subject, other))
                            .orElse(Events::blocks)),
            phrase("becomes").then(BECOMES),
            DEALING);

    /** What objects do, or what happens to them. Each alternative begins with a verb of its own. */
    static final Parser<Function<ObjectFilter, Phrase<EventPattern>>> OF_OBJECTS =
            anyOf(phrase("is").then(IS), OF_OBJECTS_BUT_IS);

    /** What a spell that is cast also is, after its description: "with mana value equal to the number of". */
    @Rule({"202.3", "601.2"})
    static final Parser<ObjectFilter> CAST_WITH = anyOf(
            phrase("with")
                    .then(Parser.<ObjectFilter>anyOf(
                            phrase("mana value equal to")
                                    .then(Amounts.THE_NUMBER_OF)
                                    .map(value -> new ObjectFilter.WithStat(Stat.MANA_VALUE, Comparison.EQUAL, value)),
                            phrase("the").then(Nouns.NAME_OF_EXILED))),
            phrase("that").then(Nouns.SHARES_WITH_EXILED));

    /** What a player casts, after the article: a card, or a spell of a kind. */
    @Rule("601.2")
    static final Parser<ObjectFilter> CAST = Parser.<ObjectFilter>anyOf(
            phrase("card").thenReturn(ObjectFilter.State.CARD),
            sequence(
                    Nouns.KIND_OF_SPELL,
                    CAST_WITH.orElse(new ObjectFilter.Any()),
                    (spells, value) -> Nouns.allOf(List.of(spells, value))));

    /** The spell that a player casts, after the verb. */
    @Rule("601.2")
    static final Parser<Function<Selection.OfPlayers, Phrase<EventPattern>>> CASTS =
            Words.ARTICLE.then(CAST).map(spells -> player -> cast(spells, player));

    /** What players do, when the verb is not "cast", which a state of "you" can also begin with. */
    static final Parser<Function<Selection.OfPlayers, Phrase<EventPattern>>> OF_PLAYERS_BUT_CAST = anyOf(
            phrase("discards", "discard")
                    .then(Words.ARTICLE)
                    .then(Nouns.CARD)
                    .map(cards -> player -> discards(cards, player)),
            phrase("draws", "draw")
                    .then(phrase("a card"))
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
            phrase("gains", "gain")
                    .then(phrase("life"))
                    .thenReturn(player ->
                            player(new EventPattern.LifeGain(player), new Selection.FromEvent(EventRole.PLAYER))));

    /** What players do. Each alternative begins with a verb of its own. */
    static final Parser<Function<Selection.OfPlayers, Phrase<EventPattern>>> OF_PLAYERS =
            anyOf(phrase("casts", "cast").then(CASTS), OF_PLAYERS_BUT_CAST);

    /** What a spell or ability of an opponent does, after "a spell or ability an opponent controls causes". */
    @Rule("603.2")
    static final Parser<Phrase<EventPattern>> CAUSED = sequence(
                    phrase("a").then(Nouns.PERMANENT),
                    phrase("to be put into your graveyard from the battlefield"),
                    (permanents, _) -> about(
                            permanents,
                            new EventPattern.ZoneChange(
                                    permanents, Zone.BATTLEFIELD, new PlayerZone.Graveyard(new Selection.You()))))
            .map(event -> event.map(Events::byOpponent));

    /** A shuffle that a spell or ability causes, which the shuffles of the rules are not, after "causes". */
    @Rule({"603.2", "701.24a"})
    static final Parser<Phrase<EventPattern>> SHUFFLED = anyOf(
                    phrase("a player").<Selection.OfPlayers>thenReturn(new Selection.EachPlayer(PlayerGroup.ALL)),
                    phrase("an opponent").thenReturn(new Selection.EachPlayer(PlayerGroup.OPPONENTS)))
            .followedBy(phrase("to shuffle their library"))
            .map(player -> player(
                    new EventPattern.CausedBy(new EventPattern.Shuffle(player), new ObjectFilter.Any()),
                    new Selection.FromEvent(EventRole.PLAYER)));

    /** What a spell or ability causes, after "a spell or ability". */
    @Rule("603.2")
    static final Parser<Phrase<EventPattern>> CAUSE = anyOf(
            phrase("an opponent controls causes").then(CAUSED), phrase("causes").then(SHUFFLED));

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

    /** A step or the first main phase, after the words that say whose it is. */
    @Rule({"505.1a", "603.2b"})
    static final Parser<Function<Selection.OfPlayers, Phrase<EventPattern>>> STEP_OR_MAIN_PHASE = anyOf(
            STEP.map(part -> player -> begins(part, player)),
            phrase("first main phase")
                    .thenReturn(player -> player(
                            new EventPattern.PhaseBegins(Phase.PRECOMBAT_MAIN, player),
                            new Selection.FromEvent(EventRole.PLAYER))));

    /**
     * A step that is named without a player, as in "each upkeep" and "the end step", is the step of whoever is the
     * active player by then; "each player's upkeep" names the players.
     */
    @Rule({"102.1", "505.1a", "603.2b"})
    static final Parser<Phrase<EventPattern>> BEGINNING = phrase("the beginning of")
            .then(anyOf(
                    phrase("your").then(STEP_OR_MAIN_PHASE).map(period -> period.apply(new Selection.You())),
                    phrase("each")
                            .then(anyOf(
                                    phrase("player's")
                                            .then(STEP_OR_MAIN_PHASE)
                                            .map(period -> period.apply(new Selection.EachPlayer(PlayerGroup.ALL))),
                                    phrase("opponent's")
                                            .then(STEP)
                                            .map(part -> begins(part, new Selection.EachPlayer(PlayerGroup.OPPONENTS))),
                                    STEP.map(part -> begins(part, new Selection.ActivePlayer())))),
                    phrase("the end step").thenReturn(begins(TurnPart.END, new Selection.ActivePlayer()))));

    static final Parser<Phrase<EventPattern>> OF_SUBJECT =
            sequence(Nouns.PERMANENT, OF_OBJECTS, (subject, event) -> event.apply(subject));

    /** What a spell or ability, a player or an object does, after "a". */
    @Rule("603.2")
    static final Parser<Phrase<EventPattern>> OF_A = anyOf(
            phrase("spell or ability").then(CAUSE),
            phrase("player").then(OF_PLAYERS).map(event -> event.apply(new Selection.EachPlayer(PlayerGroup.ALL))),
            sequence(OPPOSING_SOURCE, OF_OBJECTS, (subject, event) -> event.apply(subject)),
            OF_SUBJECT);

    /** What an opponent does, after "an opponent". */
    static final Parser<Phrase<EventPattern>> OF_OPPONENT =
            OF_PLAYERS.map(event -> event.apply(new Selection.EachPlayer(PlayerGroup.OPPONENTS)));

    /** What happens to what this object is attached to, or to another object of a kind. */
    static final Parser<Phrase<EventPattern>> OF_ATTACHED_OR_ANOTHER = sequence(
            anyOf(References.ATTACHED.map(ObjectFilter::among), ANOTHER),
            OF_OBJECTS,
            (subject, event) -> event.apply(subject));

    /**
     * Something that happens. The words that several events begin with are read once, and what follows them tells
     * whether the event is about a player, an object, or a spell or ability.
     */
    @Rule("603.2")
    static final Parser<Phrase<EventPattern>> EVENT = anyOf(
            phrase("a").then(OF_A),
            phrase("an").then(anyOf(phrase("opponent").then(OF_OPPONENT), OF_SUBJECT)),
            phrase("you").then(OF_PLAYERS).map(event -> event.apply(new Selection.You())),
            sequence(THIS_OR_ANOTHER, OF_OBJECTS, (subject, event) -> event.apply(subject)),
            OF_ATTACHED_OR_ANOTHER);

    /** What "you" do, or what is true of "you", after "When you". "Cast" begins both, and is read once. */
    @Rule({"603.2", "603.8"})
    static final Parser<Phrase<EventPattern>> WHEN_YOU = anyOf(
            phrase("casts").then(CASTS).map(event -> event.apply(new Selection.You())),
            phrase("cast")
                    .then(anyOf(
                            CASTS.map(event -> event.apply(new Selection.You())),
                            Conditions.CAST_IT.map(Events::state))),
            OF_PLAYERS_BUT_CAST.map(event -> event.apply(new Selection.You())),
            Conditions.OF_YOU_BUT_CAST.map(Events::state));

    /**
     * What the object with the ability does or is, after "When" and the words for it. "Is" begins an event and a state,
     * and so does "is tapped": both are read once.
     */
    @Rule({"603.2", "603.8"})
    static final Parser<Phrase<EventPattern>> WHEN_THIS = anyOf(
            sequence(OR_ANOTHER, OF_OBJECTS, (subject, event) -> event.apply(subject)),
            phrase("is")
                    .then(anyOf(
                            IS_BUT_TAPPED.map(event -> event.apply(ObjectFilter.self())),
                            Conditions.IS_BUT_TAPPED.map(Events::state),
                            phrase("tapped")
                                    .then(TAPPED_FOR_MANA
                                            .map(event -> event.apply(ObjectFilter.self()))
                                            .orElse(state(Conditions.IS_TAPPED))))),
            OF_OBJECTS_BUT_IS.map(event -> event.apply(ObjectFilter.self())),
            Conditions.HAS_COUNTERS.map(Events::state));

    /**
     * What follows "When": an event, or a state, which a state trigger waits for. The subject is read once, and the
     * words after it tell which of the two it is.
     */
    @Rule({"603.2", "603.8"})
    static final Parser<Phrase<EventPattern>> WHEN = anyOf(
            phrase("a").then(anyOf(OF_A, Conditions.CARD_EXILED_IS.map(Events::state))),
            phrase("an")
                    .then(anyOf(
                            phrase("opponent").then(anyOf(OF_OPPONENT, Conditions.WAS_DEALT_DAMAGE.map(Events::state))),
                            OF_SUBJECT)),
            phrase("you").then(WHEN_YOU),
            References.THIS.then(WHEN_THIS),
            OF_ATTACHED_OR_ANOTHER,
            Conditions.OF_NEITHER.map(Events::state));

    @Rule({"603.1", "603.8"})
    static final Parser<Phrase<EventPattern>> TRIGGER = anyOf(
            phrase("Whenever").then(EVENT),
            phrase("When").then(WHEN),
            phrase("At").then(BEGINNING));

    private Events() {}

    private static EventPattern byOpponent(EventPattern event) {
        return new EventPattern.CausedBy(
                event, new ObjectFilter.ControlledBy(new Selection.EachPlayer(PlayerGroup.OPPONENTS)));
    }

    /** A state that a state trigger waits for. */
    @Rule("603.8")
    private static Phrase<EventPattern> state(Condition state) {
        return Phrase.of(new EventPattern.StateHolds(state));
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

    /** What damage is dealt to, which says what the event is once its source and the kind of damage are known. */
    @FunctionalInterface
    interface Damaged {
        Phrase<EventPattern> to(ObjectFilter subject, DamageKind kind);
    }
}
