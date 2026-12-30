package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Set;

/** What triggered abilities wait for. */
@Rule("603.1")
final class Events {
    static final Parser<ObjectFilter> SUBJECT = anyOf(
            References.THIS.thenReturn(ObjectFilter.self()),
            References.ATTACHED.map(ObjectFilter.Among::new),
            phrase("a", "an").then(Nouns.PERMANENT),
            phrase("another").then(Nouns.PERMANENT).map(filter -> Nouns.allOf(List.of(other(), filter))));

    static final Parser<Selection.OfPlayers> PLAYER = anyOf(
            phrase("you").thenReturn(new Selection.You()),
            phrase("a player").thenReturn(new Selection.Each(PlayerGroup.ALL)),
            phrase("an opponent").thenReturn(new Selection.Each(PlayerGroup.OPPONENTS)));

    static final Parser<DamageKind> DEALS_DAMAGE = anyOf(
            phrase("deals combat damage").thenReturn(DamageKind.COMBAT),
            phrase("deals damage").thenReturn(DamageKind.ANY));

    static final Parser<Phrase<EventPattern>> OF_OBJECTS = SUBJECT.flatMap(subject -> anyOf(
            phrase("enters").thenReturn(about(subject, EventPattern.enters(subject))),
            phrase("dies").thenReturn(about(subject, EventPattern.dies(subject))),
            phrase("is put into a graveyard from the battlefield")
                    .thenReturn(about(subject, EventPattern.dies(subject))),
            phrase("attacks or blocks")
                    .thenReturn(about(
                            subject,
                            new EventPattern.AnyOf(List.of(
                                    new EventPattern.Attack(subject),
                                    new EventPattern.Block(subject, new ObjectFilter.Any()))))),
            phrase("blocks or becomes blocked by a").then(Nouns.PERMANENT).map(other -> fights(subject, other)),
            phrase("is returned to a player's hand").thenReturn(returned(subject)),
            phrase("attacks").thenReturn(about(subject, new EventPattern.Attack(subject))),
            phrase("blocks").thenReturn(blocks(subject)),
            phrase("becomes blocked").thenReturn(about(subject, new EventPattern.BecomesBlocked(subject))),
            phrase("is dealt damage")
                    .thenReturn(about(
                            subject, new EventPattern.DamageToObject(new ObjectFilter.Any(), subject, DamageKind.ANY))),
            phrase("becomes the target of a spell or ability")
                    .thenReturn(about(subject, new EventPattern.BecomesTarget(subject))),
            phrase("becomes tapped").thenReturn(about(subject, new EventPattern.BecomesTapped(subject))),
            sequence(DEALS_DAMAGE.followedBy(phrase("to")), PLAYER, (kind, player) -> damage(subject, player, kind))));

    static final Parser<Phrase<EventPattern>> OF_PLAYERS = PLAYER.flatMap(player -> anyOf(
            phrase("casts", "cast").then(phrase("a", "an")).then(Nouns.SPELL).map(spells -> cast(spells, player)),
            phrase("discards", "discard")
                    .then(phrase("a", "an"))
                    .then(Nouns.CARD)
                    .map(cards -> discards(cards, player)),
            phrase("draws a card", "draw a card")
                    .thenReturn(player(new EventPattern.CardDraw(player), new Selection.FromEvent(EventRole.SUBJECT))),
            phrase("gains life", "gain life")
                    .thenReturn(
                            player(new EventPattern.LifeGain(player), new Selection.FromEvent(EventRole.SUBJECT)))));

    static final Parser<TurnPart> STEP = anyOf(
            phrase("upkeep").thenReturn(TurnPart.UPKEEP),
            phrase("draw step").thenReturn(TurnPart.DRAW),
            phrase("end step").thenReturn(TurnPart.END));

    @Rule("603.2b")
    static final Parser<Phrase<EventPattern>> BEGINNING = phrase("the beginning of")
            .then(anyOf(
                    phrase("your").then(STEP).map(part -> begins(part, new Selection.You())),
                    phrase("each player's").then(STEP).map(part -> begins(part, new Selection.Each(PlayerGroup.ALL))),
                    phrase("each opponent's")
                            .then(STEP)
                            .map(part -> begins(part, new Selection.Each(PlayerGroup.OPPONENTS))),
                    phrase("the end step", "each end step")
                            .thenReturn(begins(TurnPart.END, new Selection.Each(PlayerGroup.ALL)))));

    static final Parser<Phrase<EventPattern>> TRIGGER = anyOf(
            phrase("Whenever", "When").then(anyOf(OF_PLAYERS, OF_OBJECTS)),
            phrase("When").then(Conditions.CONDITION).map(state -> Phrase.of(new EventPattern.StateHolds(state))),
            phrase("At").then(BEGINNING));

    private Events() {}

    private static ObjectFilter other() {
        return new ObjectFilter.Not(ObjectFilter.self());
    }

    /** An event that later words can call "it" or "that creature". */
    @Rule("608.2k")
    private static Phrase<EventPattern> about(ObjectFilter subject, EventPattern event) {
        return scope -> {
            scope.mention(mentioned(subject, EventRole.SUBJECT));
            return event;
        };
    }

    private static Selection.OfObjects mentioned(ObjectFilter subject, EventRole role) {
        return subject.equals(ObjectFilter.self()) ? new Selection.This() : new Selection.FromEvent(role);
    }

    private static Phrase<EventPattern> blocks(ObjectFilter subject) {
        return about(subject, new EventPattern.Block(subject, new ObjectFilter.Any()));
    }

    @Rule({"509.3b", "509.3d"})
    private static Phrase<EventPattern> fights(ObjectFilter subject, ObjectFilter other) {
        return scope -> {
            scope.mention(new Selection.This());
            scope.mention((Selection.OfObjects) new Selection.FromEvent(EventRole.OPPONENT));
            return new EventPattern.AnyOf(
                    List.of(new EventPattern.Block(subject, other), new EventPattern.Block(other, subject)));
        };
    }

    private static Phrase<EventPattern> returned(ObjectFilter subject) {
        return scope -> {
            var object = mentioned(subject, EventRole.SUBJECT);
            scope.mention(object);
            scope.mention(new Selection.OwnerOf(object));
            return new EventPattern.ZoneChange(subject, Set.of(Zone.BATTLEFIELD), Set.of(Zone.HAND));
        };
    }

    private static Phrase<EventPattern> discards(ObjectFilter cards, Selection.OfPlayers player) {
        return player(
                new EventPattern.Discard(Nouns.allOf(List.of(cards, new ObjectFilter.OwnedBy(player)))),
                new Selection.OwnerOf(new Selection.FromEvent(EventRole.SUBJECT)));
    }

    private static Phrase<EventPattern> damage(ObjectFilter subject, Selection.OfPlayers player, DamageKind kind) {
        return scope -> {
            scope.mention(mentioned(subject, EventRole.SOURCE));
            scope.mention((Selection.OfPlayers) new Selection.FromEvent(EventRole.SUBJECT));
            return new EventPattern.DamageToPlayer(subject, player, kind);
        };
    }

    private static Phrase<EventPattern> cast(ObjectFilter spells, Selection.OfPlayers player) {
        return player(new EventPattern.SpellCast(spells, player), new Selection.FromEvent(EventRole.SOURCE));
    }

    private static Phrase<EventPattern> begins(TurnPart part, Selection.OfPlayers player) {
        return player(new EventPattern.TurnPartBegins(part, player), new Selection.FromEvent(EventRole.SUBJECT));
    }

    private static Phrase<EventPattern> player(EventPattern event, Selection.OfPlayers player) {
        return scope -> {
            scope.mention(player);
            return event;
        };
    }
}
