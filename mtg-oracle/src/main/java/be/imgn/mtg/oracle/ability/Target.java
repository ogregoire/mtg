package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Mention;
import be.imgn.mtg.oracle.value.Quantity;

/**
 * One use of the word "target": how many targets to choose, and of what kind.
 *
 * @param quantity how many
 * @param kind what they can be
 */
@Rule({"115.1", "115.3"})
public record Target(Quantity quantity, TargetKind kind) implements Mention {
    public Target {
        requireNonNull(quantity, "quantity");
        requireNonNull(kind, "kind");
    }
}
