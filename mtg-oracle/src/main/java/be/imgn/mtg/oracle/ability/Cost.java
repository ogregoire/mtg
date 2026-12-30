package be.imgn.mtg.oracle.ability;

import be.imgn.mtg.annotations.Rule;
import java.util.List;

/**
 * A cost: everything that has to be paid.
 *
 * @param components what to pay, in printed order
 */
@Rule("118.1")
public record Cost(List<CostComponent> components) {
    public Cost {
        components = List.copyOf(components);
    }
}
