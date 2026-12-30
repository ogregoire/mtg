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
    private final List<TargetSpec> targets;
    private final Set<Selection.OfObjects> objects = new LinkedHashSet<>();
    private final Set<Selection.OfPlayers> players = new LinkedHashSet<>();

    Scope() {
        this(new ArrayList<>());
    }

    private Scope(List<TargetSpec> targets) {
        this.targets = targets;
    }

    /** Returns the scope of a mode, which knows what was mentioned before the modes, and has targets of its own. */
    @Rule("700.2")
    Scope mode() {
        var mode = new Scope();
        mode.objects.addAll(objects);
        mode.players.addAll(players);
        return mode;
    }

    /**
     * Returns the scope of a delayed triggered ability. It shares the targets, but its own event is not the one that
     * the words before it are about.
     */
    @Rule("603.7c")
    Scope later() {
        var later = new Scope(targets);
        objects.stream().map(Scope::earlier).forEach(later::mention);
        players.stream().map(Scope::earlier).forEach(later::mention);
        return later;
    }

    private static Selection.OfObjects earlier(Selection.OfObjects object) {
        return object instanceof Selection.FromEvent event ? new Selection.Earlier(event) : object;
    }

    private static Selection.OfPlayers earlier(Selection.OfPlayers player) {
        return switch (player) {
            case Selection.FromEvent event -> new Selection.Earlier(event);
            case Selection.OwnerOf owner -> new Selection.OwnerOf(earlier(owner.objects()));
            case Selection.ControllerOf controller -> new Selection.ControllerOf(earlier(controller.objects()));
            default -> player;
        };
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

    /** Mentions an object or cards. "Those cards" are always the last ones. */
    void mention(Selection.OfObjects object) {
        if (isCards(object)) {
            objects.removeIf(Scope::isCards);
        }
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

    /** Returns the cards that were last found, revealed, looked at or chosen, such as "that card" after a search. */
    Selection.OfObjects cards() {
        return objects.stream()
                .filter(Scope::isCards)
                .findFirst()
                .orElseThrow(() -> new UnclearTextException("No cards were mentioned"));
    }

    /** Returns the cards that were "revealed this way". */
    @Rule("701.20a")
    Selection.OfObjects revealed() {
        if (!objects.contains(new Selection.Revealed())) {
            throw new UnclearTextException("Nothing was revealed");
        }
        return new Selection.Revealed();
    }

    private static boolean isCards(Selection.OfObjects object) {
        return switch (object) {
            case Selection.Found _, Selection.Revealed _, Selection.LookedAt _, Selection.ChosenCards _ -> true;
            default -> false;
        };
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
