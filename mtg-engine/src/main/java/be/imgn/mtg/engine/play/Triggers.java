package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.DelayedTrigger;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PendingTrigger;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Zone;
import java.util.List;
import java.util.Optional;

/** Finds the abilities that events trigger. */
@GameScoped
final class Triggers {
    private final GameState state;
    private final Queries queries;
    private final Asker asker;

    @Inject
    Triggers(GameState state, Queries queries, Asker asker) {
        this.state = state;
        this.queries = queries;
        this.asker = asker;
    }

    /** Records simultaneous events, and remembers what they trigger. */
    @Rule({"603.2", "603.2c", "603.10"})
    void happened(List<GameEvent> events, Board before, Board after) {
        events.forEach(state::record);
        for (var event : events) {
            trigger(event, before, true);
            trigger(event, after, false);
        }
        for (var delayed : state.delayed()) {
            triggerDelayed(delayed, events, before, after);
        }
        checkStates(after);
    }

    /**
     * Triggers the abilities that wait for a state. Each of them waits until it has left the stack before it triggers
     * again.
     */
    @Rule("603.8")
    void checkStates(Board board) {
        for (var object : board.objects()) {
            if (object.object().isPermanent()) {
                for (var ability : object.characteristics()
                        .abilitiesOf(Ability.Triggered.class)
                        .toList()) {
                    if (ability.event() instanceof EventPattern.StateHolds state
                            && !isWaiting(object.id(), ability)
                            && queries.holds(state.condition(), queries.context(board, Frame.of(object)))) {
                        this.state.trigger(new PendingTrigger(Frame.of(object), ability));
                    }
                }
            }
        }
    }

    private boolean isWaiting(ObjectId object, Ability.Triggered ability) {
        return state.pending().stream()
                        .anyMatch(trigger -> trigger.frame().source().equals(object)
                                && trigger.ability().equals(ability))
                || state.zone(Zone.STACK).stream()
                        .flatMap(id -> state.object(id).stream())
                        .anyMatch(onStack -> onStack.nature() instanceof Nature.StackAbility waiting
                                && waiting.source().equals(object)
                                && waiting.instructions().equals(ability.instructions()));
    }

    private void trigger(GameEvent event, Board board, boolean lookingBack) {
        for (var object : board.objects()) {
            for (var ability : object.characteristics()
                    .abilitiesOf(Ability.Triggered.class)
                    .toList()) {
                if (queries.looksBack(ability.event(), event) == lookingBack && functions(object, ability.event())) {
                    var frame = new Frame(
                            object.id(),
                            object.controller(),
                            List.of(),
                            Optional.of(event),
                            x(object, event),
                            object.object().announcement().memory().with(Memory.OTHER_CREATURE, other(object, event)));
                    triggerIfTrue(ability, event, frame, board);
                }
            }
        }
    }

    /**
     * Returns the creature that blocks or is blocked by an object, or by what the object is attached to, when the event
     * happens. The ability still knows it when that object or the attachment is gone.
     */
    @Rule({"301.5a", "509.3b", "509.3d", "608.2h"})
    private static Optional<ObjectId> other(ObjectView object, GameEvent event) {
        if (!(event instanceof GameEvent.Block block)) {
            return Optional.empty();
        }
        var attached = object.object().status().attachedTo();
        var blocker = block.blocker().id();
        var attacker = block.attacker().id();
        if (blocker.equals(object.id()) || attached.filter(blocker::equals).isPresent()) {
            return Optional.of(attacker);
        }
        return attacker.equals(object.id()) || attached.filter(attacker::equals).isPresent()
                ? Optional.of(blocker)
                : Optional.empty();
    }

    /** An ability with a condition triggers only if the condition is true. */
    @Rule("603.4")
    private boolean triggerIfTrue(Ability.Triggered ability, GameEvent event, Frame frame, Board board) {
        var context = queries.context(board, frame);
        var triggers = queries.matches(ability.event(), event, context) && queries.holds(ability.condition(), context);
        if (triggers) {
            state.trigger(new PendingTrigger(frame, ability));
        }
        return triggers;
    }

    @Rule({"603.7a", "603.7b"})
    private void triggerDelayed(DelayedTrigger delayed, List<GameEvent> events, Board before, Board after) {
        var pattern = delayed.ability().event();
        var matching = events.stream()
                .filter(event -> queries.matches(
                        pattern,
                        event,
                        queries.context(queries.looksBack(pattern, event) ? before : after, delayed.frame())))
                .toList();
        if (matching.isEmpty()) {
            return;
        }
        var chosen = delayed.uses() == Uses.ALWAYS
                ? matching
                : List.of(asker.chooseOne(delayed.frame().you(), Question.TRIGGER_EVENT, matching));
        for (var event : chosen) {
            triggerIfTrue(delayed.ability(), event, delayed.frame().during(event), after);
        }
        if (delayed.uses() == Uses.ONCE) {
            state.cancel(delayed);
        }
    }

    /** An ability about the object itself functions where that can happen, and the others on the battlefield. */
    @Rule({"113.6", "113.6k"})
    private static boolean functions(ObjectView object, EventPattern pattern) {
        var zone = object.object().zone();
        return switch (pattern) {
            case EventPattern.ZoneChange change
            when change.objects().equals(ObjectFilter.self())
                    && change.to() != Zone.BATTLEFIELD
                    && change.from() != Zone.BATTLEFIELD ->
                change.to().includes(zone) || change.from().includes(zone);
            case EventPattern.SpellCast cast when cast.spells().equals(ObjectFilter.self()) -> zone == Zone.STACK;
            case EventPattern.Discard discard when discard.cards().equals(ObjectFilter.self()) -> zone == Zone.HAND;
            case EventPattern.CausedBy caused -> functions(object, caused.event());
            case EventPattern.AnyOf any -> any.patterns().stream().anyMatch(part -> functions(object, part));
            default -> zone == Zone.BATTLEFIELD;
        };
    }

    /** An ability that triggers on its permanent entering knows the X of the spell that became the permanent. */
    @Rule("107.3m")
    private static int x(ObjectView object, GameEvent event) {
        return event instanceof GameEvent.ZoneChange change
                        && change.after()
                                .filter(after -> after.id().equals(object.id()))
                                .isPresent()
                        && object.object().isPermanent()
                ? object.object().announcement().x()
                : 0;
    }
}
