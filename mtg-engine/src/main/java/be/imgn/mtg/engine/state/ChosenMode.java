package be.imgn.mtg.engine.state;

import static be.imgn.gaia.core.collect.Maps.mapCopy;

import be.imgn.mtg.annotations.Rule;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A mode that a player chose for a spell or ability, with its targets. A spell or ability that is not modal has one.
 *
 * @param index the position of the mode, from 0
 * @param targets the chosen targets, for each target requirement of the mode
 * @param division how much of something each target gets, if it is divided
 */
@Rule({"601.2b", "601.2c", "601.2d"})
public record ChosenMode(int index, List<List<Subject>> targets, Map<Subject, Integer> division) {
    public ChosenMode {
        targets = targets.stream().map(List::copyOf).toList();
        division = mapCopy(division);
    }

    /**
     * Creates a mode that divides nothing.
     *
     * @param index the position of the mode
     * @param targets the targets for each use of the word "target"
     */
    public ChosenMode(int index, List<List<Subject>> targets) {
        this(index, targets, Map.of());
    }

    /**
     * Returns the mode with another single target, which gets what the old one would get.
     *
     * @param position which use of the word "target"
     * @param target the new target
     * @return the changed mode
     */
    @Rule({"115.7a", "115.7f"})
    public ChosenMode withTarget(int position, Subject target) {
        var changed = new ArrayList<>(targets);
        var old = changed.set(position, List.of(target)).getFirst();
        return new ChosenMode(
                index, changed, division.containsKey(old) ? Map.of(target, division.getOrDefault(old, 0)) : division);
    }
}
