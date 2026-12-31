package be.imgn.mtg.oracle.select;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.value.Quantity;

/** What a player sacrifices: permanents that the words already point at, or permanents that the player chooses. */
@Rule("701.21a")
public sealed interface Sacrificable permits Selection.OfObjects, Sacrificable.PermanentsOfChoice {
    /**
     * Permanents that the player who sacrifices chooses, as in "sacrifices a creature".
     *
     * @param quantity how many permanents
     * @param permanents which permanents
     */
    @Rule("701.21a")
    record PermanentsOfChoice(Quantity quantity, ObjectFilter permanents) implements Sacrificable {
        public PermanentsOfChoice {
            requireNonNull(quantity, "quantity");
            requireNonNull(permanents, "permanents");
        }
    }
}
