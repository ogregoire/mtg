package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.value.Quantity;

/**
 * One use of the word "target": how many targets to choose, and of what kind.
 *
 * @param quantity how many
 * @param kind what they can be
 */
@Rule({"115.1", "115.3"})
public record TargetSpec(Quantity quantity, TargetKind kind) {
    public TargetSpec {
        requireNonNull(quantity, "quantity");
        requireNonNull(kind, "kind");
    }
}
