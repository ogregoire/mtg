package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.CombatRole;
import be.imgn.mtg.engine.state.GameObject;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Keeps up with changes that follow from continuous effects, after everything that happens. */
@GameScoped
final class Consistency {
    private static final Set<Zone> CONTROLLED = Set.of(Zone.BATTLEFIELD, Zone.STACK);

    private final GameState state;
    private final Table table;
    private final Queries queries;

    @Inject
    Consistency(GameState state, Table table, Queries queries) {
        this.state = state;
        this.table = table;
        this.queries = queries;
    }

    /** Returns the objects that nobody in the game controls any more. */
    List<ObjectView> restore() {
        endExpiredEffects();
        rememberLookers();
        for (var object : table.current().objects()) {
            if (object.object().isPermanent()) {
                var changed = state.controls(object.id(), object.controller());
                var combat = object.object().status().combat();
                if (combat.isPresent() && (changed || !object.characteristics().is(CardType.CREATURE))) {
                    removeFromCombat(state, object.id());
                } else if (combat.orElse(null) instanceof CombatRole.Attacking attacking) {
                    checkAttacked(object.object(), attacking);
                }
            }
        }
        return table.current().objects().stream()
                .filter(object -> CONTROLLED.contains(object.object().zone()))
                .filter(object -> !state.players().contains(object.controller()))
                .toList();
    }

    /** Ends the effects whose "for as long as" is over. The end of one can be the end of others. */
    @Rule("611.2b")
    private void endExpiredEffects() {
        long version;
        do {
            version = state.version();
            var board = table.current();
            state.end(lifetime -> lifetime.duration() instanceof Duration.AsLongAs duration
                    && !queries.holds(duration.condition(), queries.context(board, lifetime.frame())));
        } while (version != state.version());
    }

    /**
     * Remembers the players whom an effect allows to look at a card that was exiled face down: they may go on looking
     * at it when the effect no longer applies.
     */
    @Rule("406.3")
    private void rememberLookers() {
        for (var card : state.zone(Zone.EXILE)) {
            var object = state.object(card).filter(GameObject::isFaceDown);
            if (object.isPresent()) {
                var board = table.current();
                var before = object.get().announcement().memory().get(Memory.LOOKERS);
                var lookers = new LinkedHashSet<>(before);
                state.players().stream()
                        .filter(player -> table.rules().mayLookAt(board, player, card))
                        .forEach(lookers::add);
                if (!lookers.equals(before)) {
                    state.update(object.get().remembering(Memory.LOOKERS, Set.copyOf(lookers)));
                }
            }
        }
    }

    @Rule("506.4")
    static void removeFromCombat(GameState state, ObjectId object) {
        state.object(object)
                .filter(found -> found.status().combat().isPresent())
                .ifPresent(found -> state.update(found.withStatus(found.status().withCombat(Optional.empty()))));
    }

    /** A creature whose player left the game stays an attacking creature, but attacks nobody. */
    @Rule("506.4c")
    private void checkAttacked(GameObject attacker, CombatRole.Attacking attacking) {
        if (attacking.attacked().orElse(null) instanceof PlayerId player
                && !state.players().contains(player)) {
            var role = new CombatRole.Attacking(Optional.empty(), attacking.blocked());
            state.update(attacker.withStatus(attacker.status().withCombat(Optional.of(role))));
        }
    }
}
