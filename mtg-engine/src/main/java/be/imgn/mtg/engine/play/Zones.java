package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.Change;
import be.imgn.mtg.engine.state.Characteristics;
import be.imgn.mtg.engine.state.Counters;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Lifetime;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.ResolvedEffect;
import be.imgn.mtg.engine.state.Status;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Moves objects between zones. Replacement effects have already been applied. */
@GameScoped
final class Zones {
    private static final Set<Zone> CONTROLLED = Set.of(Zone.BATTLEFIELD, Zone.STACK);

    private final GameState state;

    @Inject
    Zones(GameState state) {
        this.state = state;
    }

    /** Moves an object, if it can move there, and returns the object that it became. An ability ceases to exist. */
    @Rule({"400.3", "400.7", "111.8", "406.3a", "608.2n", "701.6a"})
    Optional<ObjectId> move(ObjectView before, Action.Move move) {
        var object = before.object();
        if (object.nature() instanceof Nature.StackAbility) {
            state.remove(before);
            return Optional.empty();
        }
        if (object.isFaceDown() && CONTROLLED.contains(move.to())) {
            // It has no characteristics to enter with: whoever plays it turns it face up first (rule 406.3a)
            throw new UnsupportedElementException(move);
        }
        if ((move.to() == Zone.BATTLEFIELD && !canEnterBattlefield(before)) || object.isTokenOffBattlefield()) {
            return Optional.empty();
        }
        state.remove(before);
        var after = enter(object.nature(), object.owner(), move.to(), move.entry());
        if (object.zone() == Zone.STACK && move.to() == Zone.BATTLEFIELD) {
            state.continueOn(object.id(), after);
        }
        return Optional.of(after);
    }

    /**
     * Draws a card, if there is one. A token or a copy of a card that lies in the library until it ceases to exist is
     * not a card.
     */
    @Rule({"121.1", "121.4", "704.5b", "108.2", "108.2b"})
    Optional<ObjectId> draw(PlayerId player, Board board) {
        var top = state.zone(Zone.LIBRARY, player).stream()
                .map(board::known)
                .filter(object -> !object.object().isCeasingToExist())
                .findFirst();
        if (top.isEmpty()) {
            state.updatePlayer(player, drawing -> drawing.withDrewFromEmptyLibrary(true));
            return Optional.empty();
        }
        var card = top.get();
        return move(card, new Action.Move(card.id(), Zone.HAND, Entry.under(player)));
    }

    @Rule("111.2")
    ObjectId create(Action.Create create) {
        return enter(create.token(), create.entry().controller(), Zone.BATTLEFIELD, create.entry());
    }

    private ObjectId enter(Nature nature, PlayerId owner, Zone zone, Entry entry) {
        var controller = CONTROLLED.contains(zone) ? entry.controller() : owner;
        var created = state.create(nature, owner, controller, zone);
        var counters = new LinkedHashMap<CounterKind, Counters>();
        entry.counters().forEach((kind, count) -> counters.put(kind, new Counters(count, state.nextTimestamp())));
        state.update(created.withCounters(counters)
                .withAnnouncement(entry.announcement())
                .withStatus(Status.INITIAL.withTapped(entry.tapped()).withAttachedTo(entry.attachedTo())));
        if (entry.first()) {
            state.putFirst(created);
        }
        entry.copy().ifPresent(values -> copy(created.id(), controller, values));
        return created.id();
    }

    /** The object is a copy from the moment that it exists in its zone, for as long as it is that object. */
    @Rule({"707.2", "707.5"})
    private void copy(ObjectId object, PlayerId controller, Characteristics values) {
        state.start(new ResolvedEffect(
                state.nextTimestamp(),
                Set.of(object),
                List.of(new Change.Copy(values)),
                new Lifetime(
                        Duration.Fixed.INDEFINITE, new Frame(object, controller, List.of(), Optional.empty(), 0))));
    }

    @Rule("400.4a")
    private static boolean canEnterBattlefield(ObjectView object) {
        return !object.characteristics().is(CardType.INSTANT)
                && !object.characteristics().is(CardType.SORCERY);
    }
}
