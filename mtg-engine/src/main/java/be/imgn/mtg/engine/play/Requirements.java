package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.ObjectId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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
    private final List<Option<T>> options = new ArrayList<>();
    private final Map<ObjectId, Integer> most;
    private final Predicate<Map<ObjectId, List<T>>> restrictions;

    /**
     * Creates the search.
     *
     * @param choices for each creature, everything that it could attack or block
     * @param most how many of these it can attack or block at once
     * @param obeyed how many requirements a creature obeys when it attacks or blocks something
     * @param restrictions whether a declaration disobeys no restriction
     */
    Requirements(
            Map<ObjectId, List<T>> choices,
            Map<ObjectId, Integer> most,
            ToIntBiFunction<ObjectId, T> obeyed,
            Predicate<Map<ObjectId, List<T>>> restrictions) {
        this.most = most;
        this.restrictions = restrictions;
        choices.forEach((creature, all) -> all.stream()
                .map(choice -> new Option<>(creature, choice, obeyed.applyAsInt(creature, choice)))
                .sorted(Comparator.<Option<T>>comparingInt(Option::obeyed).reversed())
                .forEach(options::add));
    }

    /** Returns whether some declaration obeys more requirements than a number. */
    boolean canObeyMoreThan(int number) {
        return search(0, number, new LinkedHashMap<>());
    }

    /** Tries the options one by one, and gives up as soon as even obeying everything else is not enough. */
    private boolean search(int index, int excess, Map<ObjectId, List<T>> chosen) {
        if (possible(index, chosen) <= excess) {
            return false;
        }
        if (index == options.size()) {
            return restrictions.test(chosen);
        }
        var option = options.get(index);
        var together = chosen.computeIfAbsent(option.creature(), _ -> new ArrayList<>());
        if (together.size() < most.getOrDefault(option.creature(), 0)) {
            together.add(option.choice());
            if (search(index + 1, excess - option.obeyed(), chosen)) {
                return true;
            }
            together.removeLast();
        }
        return search(index + 1, excess, chosen);
    }

    /** Returns how many requirements the options from an index on could obey, without any restriction. */
    private int possible(int index, Map<ObjectId, List<T>> chosen) {
        var left = new HashMap<ObjectId, Integer>();
        var possible = 0;
        for (var option : options.subList(index, options.size())) {
            var creature = option.creature();
            var free = left.computeIfAbsent(
                    creature,
                    _ -> most.getOrDefault(creature, 0)
                            - chosen.getOrDefault(creature, List.of()).size());
            if (free > 0) {
                possible += option.obeyed();
                left.put(creature, free - 1);
            }
        }
        return possible;
    }

    /** One thing that a creature could attack or block, and how many requirements that obeys. */
    private record Option<T>(ObjectId creature, T choice, int obeyed) {}
}
