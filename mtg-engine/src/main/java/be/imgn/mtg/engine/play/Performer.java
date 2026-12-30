package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.Counters;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Status;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.EnchantmentType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private final Targeting targeting;
    private final Asker asker;

    @Inject
    Performer(
            Table table,
            Zones zones,
            Replacements replacements,
            Triggers triggers,
            Consistency consistency,
            Targeting targeting,
            Asker asker) {
        this.state = table.state();
        this.table = table;
        this.zones = zones;
        this.replacements = replacements;
        this.triggers = triggers;
        this.consistency = consistency;
        this.targeting = targeting;
        this.asker = asker;
    }

    /**
     * Performs actions, as replacement effects change them, and finds what they trigger.
     *
     * @return what happened
     */
    Happened perform(List<? extends Action> actions) {
        var actual = ordered(withoutRepetition(replacements.apply(List.copyOf(actions))).stream()
                .flatMap(action -> attached(action).stream())
                .toList());
        var before = table.current();
        var found = new ArrayList<Function<Board, GameEvent>>();
        for (var action : actual) {
            found.addAll(execute(action, before));
        }
        var orphans = consistency.restore();
        var after = table.current();
        var events =
                withDamageDealt(found.stream().map(event -> event.apply(after)).toList());
        triggers.happened(events, before, after);
        exile(orphans);
        return new Happened(!actual.isEmpty(), Happened.moves(events));
    }

    Happened perform(Action action) {
        return perform(List.of(action));
    }

    /** Adds, for each source of damage, that it dealt damage. */
    @Rule({"120.9", "603.2c"})
    private static List<GameEvent> withDamageDealt(List<GameEvent> events) {
        var dealt = new LinkedHashMap<List<Object>, GameEvent.DamageDealt>();
        for (var event : events) {
            var part = switch (event) {
                case GameEvent.DamageToPlayer damage ->
                    Optional.of(new GameEvent.DamageDealt(damage.source(), damage.amount(), damage.combat()));
                case GameEvent.DamageToPermanent damage ->
                    Optional.of(new GameEvent.DamageDealt(damage.source(), damage.amount(), damage.combat()));
                default -> Optional.<GameEvent.DamageDealt>empty();
            };
            part.ifPresent(found -> dealt.merge(
                    List.of(found.source().id(), found.combat()),
                    found,
                    (one, other) ->
                            new GameEvent.DamageDealt(one.source(), one.amount() + other.amount(), one.combat())));
        }
        return Stream.concat(events.stream(), dealt.values().stream()).toList();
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

    private List<Function<Board, GameEvent>> execute(Action action, Board before) {
        return switch (action) {
            case Action.Move move -> {
                var object = before.known(move.object());
                yield state.object(move.object()).flatMap(_ -> zones.move(object, move)).stream()
                        .map(after -> entered(Optional.of(object), after))
                        .toList();
            }
            case Action.Create create -> List.of(entered(Optional.empty(), zones.create(create)));
            case Action.Destroy _, Action.Discard _ -> {
                var event = announcement(action, before);
                yield List.of(_ -> event);
            }
            case Action.Damage damage -> {
                mark(damage);
                yield List.of(_ -> Replacements.event(damage, before));
            }
            case Action.GainLife gain -> {
                state.updatePlayer(gain.player(), player -> player.withLife(player.life() + gain.amount()));
                yield List.of(_ -> new GameEvent.LifeGain(gain.player(), gain.amount()));
            }
            case Action.LoseLife loss -> {
                state.updatePlayer(loss.player(), player -> player.withLife(player.life() - loss.amount()));
                yield List.of(_ -> new GameEvent.LifeLoss(loss.player(), loss.amount()));
            }
            case Action.Draw draw -> draw(draw.player(), before);
            case Action.Tap tap -> {
                update(tap.permanent(), status -> status.withTapped(true));
                yield List.of(after -> new GameEvent.BecameTapped(after.known(tap.permanent())));
            }
            case Action.Untap untap -> {
                update(untap.permanent(), status -> status.withTapped(false));
                yield List.of();
            }
            case Action.PutCounters put -> {
                putCounters(put);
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

    /** Chooses what an Aura that was not cast will enchant. An Aura that can enchant nothing does not move. */
    @Rule({"303.4f", "303.4g"})
    private Optional<Action> attached(Action action) {
        if (!(action instanceof Action.Move move)
                || move.to() != Zone.BATTLEFIELD
                || move.entry().attachedTo().isPresent()) {
            return Optional.of(action);
        }
        var aura = table.current().known(move.object());
        if (!aura.characteristics().types().subtypes().contains(EnchantmentType.AURA)) {
            return Optional.of(action);
        }
        var controller = move.entry().controller();
        var options = targeting.enchantable(aura.controlledBy(controller), table.current());
        return options.isEmpty()
                ? Optional.empty()
                : Optional.of(new Action.Move(
                        move.object(),
                        move.to(),
                        move.entry().attached(Optional.of(asker.chooseOne(controller, Question.ENCHANT, options)))));
    }

    /**
     * Arranges objects that move together. The players choose the timestamps of their permanents, which matter only if
     * several of these have static abilities, and the order of their cards in a graveyard.
     */
    @Rule({"404.3", "613.7m"})
    private List<Action> ordered(List<Action> actions) {
        var groups = new LinkedHashMap<List<Object>, List<Action>>();
        for (var action : actions) {
            if (action instanceof Action.Move move) {
                var object = table.current().known(move.object());
                if (move.to() == Zone.GRAVEYARD && object.object().nature() instanceof Nature.Card) {
                    add(groups, List.of(object.object().owner(), move.to()), move);
                } else if (move.to() == Zone.BATTLEFIELD && isStatic(move.object())) {
                    add(groups, List.of(move.entry().controller(), move.to()), move);
                }
            }
        }
        var result = new ArrayList<>(actions);
        for (var player : state.playersFromActive()) {
            groups.forEach((key, moves) -> {
                if (key.contains(player)) {
                    result.removeAll(moves);
                    result.addAll(asker.order(player, Question.OBJECT_ORDER, moves));
                }
            });
        }
        return result;
    }

    private static void add(Map<List<Object>, List<Action>> groups, List<Object> key, Action action) {
        groups.computeIfAbsent(key, _ -> new ArrayList<>()).add(action);
    }

    private boolean isStatic(ObjectId object) {
        return table.current().known(object).characteristics().abilities().stream()
                .anyMatch(held -> held.ability() instanceof Ability.Static);
    }
}
