package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.EnchantmentType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Lets players decide how objects arrive in their new zones. */
@GameScoped
final class Arrivals {
    private final Table table;
    private final Targeting targeting;
    private final Asker asker;

    @Inject
    Arrivals(Table table, Targeting targeting, Asker asker) {
        this.table = table;
        this.targeting = targeting;
        this.asker = asker;
    }

    /** Returns the actions that can happen, in the order that the players choose. */
    List<Action> arrange(List<Action> actions) {
        return ordered(
                actions.stream().flatMap(action -> attached(action).stream()).toList());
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
        var groups = new LinkedHashMap<List<Object>, List<Action.Move>>();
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
        for (var player : table.state().playersFromActive()) {
            groups.forEach((key, moves) -> {
                if (key.contains(player)) {
                    result.removeAll(moves);
                    var objects = moves.stream()
                            .map(move -> table.current().known(move.object()))
                            .toList();
                    asker.order(player, Question.OBJECT_ORDER, objects).stream()
                            .map(object -> moves.get(objects.indexOf(object)))
                            .forEach(result::add);
                }
            });
        }
        return result;
    }

    private static void add(Map<List<Object>, List<Action.Move>> groups, List<Object> key, Action.Move action) {
        groups.computeIfAbsent(key, _ -> new ArrayList<>()).add(action);
    }

    /**
     * Returns whether an object has a static ability that is written in full. The static abilities that keywords stand
     * for do the same whatever their timestamps.
     */
    private boolean isStatic(ObjectId object) {
        return table.current().known(object).characteristics().abilities().stream()
                .anyMatch(held -> held.written() instanceof Ability.Static);
    }
}
