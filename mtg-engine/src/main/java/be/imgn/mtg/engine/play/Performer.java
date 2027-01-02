package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.inject.Provider;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.Counters;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Showing;
import be.imgn.mtg.engine.state.Status;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.select.Zone;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** Makes things happen: everything in one call happens at the same time. */
@GameScoped
final class Performer {
    private final GameState state;
    private final Table table;
    private final Zones zones;
    private final Replacements replacements;
    private final Triggers triggers;
    private final Consistency consistency;
    private final Arrivals arrivals;
    private final Provider<Resolver> resolver;

    @Inject
    Performer(
            Table table,
            Zones zones,
            Replacements replacements,
            Triggers triggers,
            Consistency consistency,
            Arrivals arrivals,
            Provider<Resolver> resolver) {
        this.state = table.state();
        this.table = table;
        this.zones = zones;
        this.replacements = replacements;
        this.triggers = triggers;
        this.consistency = consistency;
        this.arrivals = arrivals;
        this.resolver = resolver;
    }

    /**
     * Performs actions, as replacement effects change them, and finds what they trigger.
     *
     * @return what happened
     */
    Happened perform(List<? extends Action> actions) {
        var actual = arrivals.arrange(withoutRepetition(replacements.apply(List.copyOf(actions))));
        var before = table.current();
        var found = new ArrayList<Function<Board, GameEvent>>();
        for (var action : actual) {
            found.addAll(execute(action, before));
        }
        var orphans = consistency.restore();
        var after = table.current();
        var events = withDamageTogether(
                found.stream().map(event -> event.apply(after)).toList());
        triggers.happened(events, before, after);
        exile(orphans);
        return Happened.of(!actual.isEmpty(), events);
    }

    Happened perform(Action action) {
        return perform(List.of(action));
    }

    /**
     * Adds, for each source and each damaged permanent or player, all the damage that it dealt or was dealt together.
     */
    @Rule({"120.9", "603.2c"})
    private static List<GameEvent> withDamageTogether(List<GameEvent> events) {
        var taken = new LinkedHashMap<ObjectId, GameEvent.DamageTaken>();
        var takenByPlayers = new LinkedHashMap<PlayerId, GameEvent.DamageTakenByPlayer>();
        var dealt = new LinkedHashMap<List<Object>, GameEvent.DamageDealt>();
        for (var event : events) {
            var part = switch (event) {
                case GameEvent.DamageToPlayer damage ->
                    Optional.of(new GameEvent.DamageDealt(damage.source(), damage.amount(), damage.combat()));
                case GameEvent.DamageToPermanent damage ->
                    Optional.of(new GameEvent.DamageDealt(damage.source(), damage.amount(), damage.combat()));
                default -> Optional.<GameEvent.DamageDealt>empty();
            };
            if (event instanceof GameEvent.DamageToPermanent damage) {
                taken.merge(
                        damage.permanent().id(),
                        new GameEvent.DamageTaken(damage.permanent(), damage.amount()),
                        (one, other) -> new GameEvent.DamageTaken(one.permanent(), one.amount() + other.amount()));
            }
            if (event instanceof GameEvent.DamageToPlayer damage) {
                takenByPlayers.merge(
                        damage.player(),
                        new GameEvent.DamageTakenByPlayer(damage.player(), damage.amount()),
                        (one, other) -> new GameEvent.DamageTakenByPlayer(one.player(), one.amount() + other.amount()));
            }
            part.ifPresent(found -> dealt.merge(
                    List.of(found.source().id(), found.combat()),
                    found,
                    (one, other) ->
                            new GameEvent.DamageDealt(one.source(), one.amount() + other.amount(), one.combat())));
        }
        return Stream.of(events, dealt.values(), taken.values(), takenByPlayers.values())
                .<GameEvent>flatMap(Collection::stream)
                .toList();
    }

    /** Several causes can move, destroy, tap or untap the same object, which happens only once. */
    @Rule("704.7")
    private static List<Action> withoutRepetition(List<Action> actions) {
        var once = new LinkedHashSet<Action>();
        return actions.stream()
                .filter(action -> switch (action) {
                    case Action.Move _,
                            Action.Destroy _,
                            Action.Tap _,
                            Action.Untap _,
                            Action.Regenerate _,
                            Action.Discard _ -> once.add(action);
                    default -> true;
                })
                .toList();
    }

    /** Keeps up with a change that is not an event. */
    void settle() {
        exile(consistency.restore());
        triggers.checkStates(table.current());
    }

    /** Removes objects together with the players who own them. */
    @Rule({"603.6c", "800.4a"})
    void leaveGame(List<ObjectView> objects) {
        var before = table.current();
        objects.forEach(state::remove);
        var orphans = consistency.restore();
        List<GameEvent> events = objects.stream()
                .<GameEvent>map(object -> new GameEvent.ZoneChange(Optional.of(object), Optional.empty()))
                .toList();
        triggers.happened(events, before, table.current());
        exile(orphans);
    }

    /** Exiles the objects that only a player who left the game would control. */
    @Rule({"800.4a", "800.4c"})
    private void exile(List<ObjectView> orphans) {
        if (!orphans.isEmpty()) {
            perform(orphans.stream()
                    .map(object -> new Action.Move(
                            object.id(), Zone.EXILE, Entry.under(object.object().owner())))
                    .toList());
        }
    }

    /** Announces events that change nothing themselves, such as the beginning of a step. */
    void announce(List<GameEvent> events) {
        var board = table.current();
        triggers.happened(events, board, board);
    }

    /** Shows cards to all players, until a spell or ability leaves the stack, or an effect is complete. */
    @Rule({"701.20a", "701.20c"})
    void reveal(List<ObjectView> cards, Optional<ObjectId> until) {
        show(cards, state.players(), until);
        announce(cards.stream().<GameEvent>map(GameEvent.Reveal::new).toList());
    }

    /** Shows cards to one player until an effect is complete. */
    @Rule("701.20e")
    void look(PlayerId player, List<ObjectView> cards) {
        show(cards, List.of(player), Optional.empty());
        announce(cards.stream()
                .<GameEvent>map(card -> new GameEvent.Look(player, card))
                .toList());
    }

    private void show(List<ObjectView> cards, List<PlayerId> viewers, Optional<ObjectId> until) {
        cards.forEach(card -> state.show(new Showing(card.id(), Set.copyOf(viewers), until)));
    }

    private List<Function<Board, GameEvent>> execute(Action action, Board before) {
        return switch (action) {
            case Action.Move move -> {
                var object = before.known(move.object());
                yield state.object(move.object()).flatMap(_ -> zones.move(object, move)).stream()
                        .map(after -> entered(Optional.of(object), after))
                        .toList();
            }
            case Action.Create create -> List.of(entered(Optional.empty(), zones.create(create)));
            case Action.Instead instead -> follow(instead);
            case Action.Destroy _, Action.Discard _, Action.Counter _ -> {
                var event = announcement(action, before);
                yield List.of(_ -> event);
            }
            case Action.Damage damage -> {
                mark(damage);
                yield List.of(_ -> Replacements.event(damage, before));
            }
            case Action.GainLife _, Action.LoseLife _ -> List.of(changeLife(action));
            case Action.Draw draw -> draw(draw.player(), before);
            case Action.Tap tap -> {
                update(tap.permanent(), status -> status.withTapped(true));
                yield List.of(after -> new GameEvent.BecameTapped(after.known(tap.permanent())));
            }
            case Action.Untap untap -> untap(untap.permanent());
            case Action.PutCounters _, Action.RemoveCounters _, Action.Attach _ -> {
                change(action);
                yield List.of();
            }
            case Action.Regenerate regenerate -> regenerate(regenerate.permanent());
        };
    }

    /** Returns the event of an action that other actions carry out. */
    @Rule({"701.8a", "701.9a"})
    private GameEvent announcement(Action action, Board before) {
        return switch (action) {
            case Action.Destroy destroy -> new GameEvent.Destruction(before.known(destroy.permanent()));
            case Action.Discard discard -> new GameEvent.Discard(before.known(discard.card()), state.cause());
            case Action.Counter counter -> new GameEvent.Countered(before.known(counter.spell()));
            default -> throw new IllegalArgumentException("not carried out by other actions: " + action);
        };
    }

    private Function<Board, GameEvent> entered(Optional<ObjectView> before, ObjectId after) {
        return board -> new GameEvent.ZoneChange(before, Optional.of(board.known(after)), state.cause());
    }

    @Rule({"120.3e", "120.6", "702.2b"})
    private void mark(Action.Damage damage) {
        if (damage.recipient() instanceof ObjectId object) {
            var deathtouch = damage.source().characteristics().has(KeywordAbility.Simple.DEATHTOUCH);
            update(
                    object,
                    status -> status.withDamage(status.damage() + damage.amount())
                            .withDeathtouched(status.deathtouched() || deathtouch));
        }
    }

    /** Follows the effects that happen instead of an event. They announce their own events. */
    @Rule({"614.5", "614.6"})
    private List<Function<Board, GameEvent>> follow(Action.Instead instead) {
        replacements.following(
                instead.applied(), () -> resolver.get().follow(instead.effects(), instead.frame(), Map.of()));
        return List.of();
    }

    @Rule("119.3")
    private Function<Board, GameEvent> changeLife(Action action) {
        return switch (action) {
            case Action.GainLife gain -> {
                state.updatePlayer(gain.player(), player -> player.withLife(player.life() + gain.amount()));
                yield _ -> new GameEvent.LifeGain(gain.player(), gain.amount());
            }
            case Action.LoseLife loss -> {
                state.updatePlayer(loss.player(), player -> player.withLife(player.life() - loss.amount()));
                var left = state.player(loss.player()).life();
                yield _ -> new GameEvent.LifeLoss(loss.player(), loss.amount(), loss.fromDamage(), left);
            }
            default -> throw new IllegalArgumentException("changes no life total: " + action);
        };
    }

    @Rule("121.1")
    private List<Function<Board, GameEvent>> draw(PlayerId player, Board before) {
        var top = state.zone(Zone.LIBRARY, player).stream().findFirst().map(before::known);
        return zones.draw(player, before)
                .map(card -> List.of(entered(top, card), _ -> new GameEvent.CardDraw(player)))
                .orElse(List.of());
    }

    @Rule("613.7c")
    private void putCounters(Action.PutCounters put) {
        var found = state.object(put.object());
        if (found.isEmpty()) {
            return;
        }
        var object = found.get();
        var counters = new LinkedHashMap<>(object.counters());
        var old = counters.getOrDefault(put.kind(), new Counters(0, 0)).count();
        counters.put(put.kind(), new Counters(old + put.count(), state.nextTimestamp()));
        state.update(object.withCounters(counters));
    }

    /** The counters that are left keep their timestamp. */
    @Rule("122.1")
    private void removeCounters(Action.RemoveCounters remove) {
        state.object(remove.object()).ifPresent(object -> {
            var had = object.counters().get(remove.kind());
            if (had != null) {
                var counters = new LinkedHashMap<>(object.counters());
                counters.put(remove.kind(), new Counters(Math.max(0, had.count() - remove.count()), had.timestamp()));
                counters.values().removeIf(left -> left.count() == 0);
                state.update(object.withCounters(counters));
            }
        });
    }

    /** Does what no ability can trigger on. */
    private void change(Action action) {
        switch (action) {
            case Action.PutCounters put -> putCounters(put);
            case Action.RemoveCounters remove -> removeCounters(remove);
            case Action.Attach attach -> attach(attach);
            default -> throw new IllegalArgumentException(action.toString());
        }
    }

    /** What becomes attached to something gets a new timestamp. What becomes unattached keeps its timestamp. */
    @Rule({"613.7e", "701.3c", "701.3d"})
    private void attach(Action.Attach attach) {
        state.object(attach.permanent()).ifPresent(found -> {
            var moved = found.withStatus(found.status().withAttachedTo(attach.to()));
            state.update(attach.to().isPresent() ? moved.withTimestamp(state.nextTimestamp()) : moved);
        });
    }

    /** Only a permanent that was tapped becomes untapped. */
    @Rule({"603.2e", "701.26b"})
    private List<Function<Board, GameEvent>> untap(ObjectId permanent) {
        var wasTapped =
                state.object(permanent).filter(found -> found.status().tapped()).isPresent();
        update(permanent, status -> status.withTapped(false));
        return wasTapped ? List.of(after -> new GameEvent.BecameUntapped(after.known(permanent))) : List.of();
    }

    @Rule("701.19a")
    private List<Function<Board, GameEvent>> regenerate(ObjectId permanent) {
        var found = state.object(permanent);
        if (found.isEmpty()) {
            return List.of();
        }
        var tapped = found.get().status().tapped();
        update(permanent, status -> status.withDamage(0).withDeathtouched(false).withTapped(true));
        Consistency.removeFromCombat(state, permanent);
        return tapped ? List.of() : List.of(after -> new GameEvent.BecameTapped(after.known(permanent)));
    }

    private void update(ObjectId object, UnaryOperator<Status> change) {
        state.object(object).ifPresent(found -> state.update(found.withStatus(change.apply(found.status()))));
    }
}
