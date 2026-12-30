package be.imgn.mtg.parser;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.TargetSpec;
import be.imgn.mtg.oracle.select.Selection;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** What an ability has mentioned so far, which words such as "it" and "that player" refer to. */
final class Scope {
    private final List<TargetSpec> targets = new ArrayList<>();
    private final Set<Selection.OfObjects> objects = new LinkedHashSet<>();
    private final Set<Selection.OfPlayers> players = new LinkedHashSet<>();

    /** Returns the scope of a mode, which knows what was mentioned before the modes, and has targets of its own. */
    @Rule("700.2")
    Scope mode() {
        var mode = new Scope();
        mode.objects.addAll(objects);
        mode.players.addAll(players);
        return mode;
    }

    /** Adds one use of the word "target", and returns its position among them. */
    @Rule("115.3")
    Selection.Target target(TargetSpec spec) {
        targets.add(spec);
        return new Selection.Target(targets.size() - 1);
    }

    List<TargetSpec> targets() {
        return List.copyOf(targets);
    }

    void mention(Selection.OfObjects object) {
        objects.add(object);
    }

    void mention(Selection.OfPlayers player) {
        players.add(player);
    }

    /** Returns what "it" is: the only object mentioned, because a guess would be a wrong model. */
    Selection.OfObjects it() {
        return only(objects, "it");
    }

    /** Returns what "that creature" is: the only object mentioned besides the one with the ability. */
    Selection.OfObjects that() {
        return only(
                objects.stream()
                        .filter(object -> !(object instanceof Selection.This))
                        .collect(Collectors.toSet()),
                "that object");
    }

    Selection.OfPlayers thatPlayer() {
        return only(players, "that player");
    }

    private static <T> T only(Set<T> candidates, String words) {
        if (candidates.size() != 1) {
            throw new UnclearTextException(
                    "\"%s\" can refer to %d things: %s".formatted(words, candidates.size(), candidates));
        }
        return candidates.iterator().next();
    }
}
