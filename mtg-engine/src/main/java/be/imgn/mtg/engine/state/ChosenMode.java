package be.imgn.mtg.engine.state;

import be.imgn.mtg.annotations.Rule;
import java.util.List;

/**
 * A mode that a player chose for a spell or ability, with its targets. A spell or ability that is not modal has one.
 *
 * @param index the position of the mode, from 0
 * @param targets the chosen targets, for each target requirement of the mode
 */
@Rule({"601.2b", "601.2c"})
public record ChosenMode(int index, List<List<Subject>> targets) {
    public ChosenMode {
        targets = targets.stream().map(List::copyOf).toList();
    }
}
