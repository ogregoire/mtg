package be.imgn.mtg.engine.layer;

import be.imgn.mtg.annotations.Rule;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Decides which effect of a layer applies next. */
@Rule("613.8")
final class Dependencies {
    private Dependencies() {}

    /**
     * Returns the effect to apply next: the earliest one that depends on no other, except in a loop with it.
     *
     * @param pending the effects that have not been applied yet
     * @param after returns what the effects would be after one of them was applied
     * @return the next effect
     */
    @Rule({"613.7", "613.8b"})
    static Application next(
            Collection<Application> pending, Function<Application, Map<Application.Key, Application>> after) {
        var ordered = pending.stream()
                .sorted(Comparator.comparingLong(Application::timestamp))
                .toList();
        if (ordered.size() == 1 || ordered.stream().allMatch(Application::locked)) {
            return ordered.getFirst();
        }
        var dependencies = dependencies(ordered, after);
        return ordered.stream()
                .filter(effect -> reachable(effect.key(), dependencies).stream()
                        .allMatch(other -> reachable(other, dependencies).contains(effect.key())))
                .findFirst()
                .orElseThrow();
    }

    /** Finds the dependencies of each effect, by trying what every other effect would change about it. */
    @Rule("613.8a")
    private static Map<Application.Key, Set<Application.Key>> dependencies(
            List<Application> effects, Function<Application, Map<Application.Key, Application>> after) {
        var dependencies = new LinkedHashMap<Application.Key, Set<Application.Key>>();
        effects.forEach(effect -> dependencies.put(effect.key(), new LinkedHashSet<>()));
        for (var other : effects) {
            var changed = after.apply(other);
            for (var effect : effects) {
                var later = changed.get(effect.key());
                if (!effect.key().equals(other.key()) && (later == null || !effect.doesTheSameAs(later))) {
                    dependencies
                            .getOrDefault(effect.key(), new LinkedHashSet<>())
                            .add(other.key());
                }
            }
        }
        return dependencies;
    }

    private static Set<Application.Key> reachable(
            Application.Key from, Map<Application.Key, Set<Application.Key>> dependencies) {
        var reached = new LinkedHashSet<Application.Key>();
        var open = new ArrayList<>(dependencies.getOrDefault(from, Set.of()));
        while (!open.isEmpty()) {
            var next = open.removeLast();
            if (reached.add(next)) {
                open.addAll(dependencies.getOrDefault(next, Set.of()));
            }
        }
        return reached;
    }
}
