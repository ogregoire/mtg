package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.ObjectId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToIntBiFunction;

/**
 * Finds out whether a declaration of attackers or blockers could obey more requirements without disobeying a
 * restriction.
 *
 * @param <T> what the creatures attack or block
 */
@Rule({"508.1d", "509.1c"})
final class Requirements<T> {
    private final List<Creature<T>> creatures;
    private final Predicate<Map<ObjectId, List<T>>> restrictions;

    /**
     * Creates the search.
     *
     * @param choices for each creature, everything that it could do
     * @param obeyed how many requirements a creature obeys when it does something
     * @param restrictions whether a declaration disobeys no restriction
     */
    Requirements(
            Map<ObjectId, List<List<T>>> choices,
            ToIntBiFunction<ObjectId, List<T>> obeyed,
            Predicate<Map<ObjectId, List<T>>> restrictions) {
        this.restrictions = restrictions;
        this.creatures = new ArrayList<>();
        choices.forEach((creature, all) -> creatures.add(new Creature<>(
                creature,
                all.stream()
                        .map(choice -> new Option<>(choice, obeyed.applyAsInt(creature, choice)))
                        .sorted(Comparator.<Option<T>>comparingInt(Option::obeyed)
                                .reversed())
                        .toList())));
    }

    /** Returns every way to choose at most a number of options. */
    static <T> List<List<T>> choices(List<T> options, int most) {
        List<List<T>> choices = new ArrayList<>(List.of(List.of()));
        for (var option : options) {
            for (var choice : List.copyOf(choices)) {
                if (choice.size() < most) {
                    var more = new ArrayList<>(choice);
                    more.add(option);
                    choices.add(more);
                }
            }
        }
        return choices;
    }

    /** Returns whether some declaration obeys more requirements than a number. */
    boolean canObeyMoreThan(int number) {
        return search(0, number, new LinkedHashMap<>());
    }

    private boolean search(int index, int excess, Map<ObjectId, List<T>> chosen) {
        var possible = creatures.subList(index, creatures.size()).stream()
                .mapToInt(Creature::most)
                .sum();
        if (possible <= excess) {
            return false;
        }
        if (index == creatures.size()) {
            return restrictions.test(chosen);
        }
        var creature = creatures.get(index);
        for (var option : creature.options()) {
            chosen.put(creature.id(), option.choice());
            if (search(index + 1, excess - option.obeyed(), chosen)) {
                return true;
            }
        }
        chosen.remove(creature.id());
        return false;
    }

    /** One thing that a creature could do, and how many requirements that obeys. */
    private record Option<T>(List<T> choice, int obeyed) {}

    /** A creature with its options, the most obedient ones first. */
    private record Creature<T>(ObjectId id, List<Option<T>> options) {
        int most() {
            return options.getFirst().obeyed();
        }
    }
}
