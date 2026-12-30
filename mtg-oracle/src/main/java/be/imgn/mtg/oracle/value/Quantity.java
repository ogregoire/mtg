package be.imgn.mtg.oracle.value;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/**
 * How many things a player chooses. An {@link Amount} is exactly that many, and the others let the player choose how
 * many too.
 */
@Rule({"107.1", "107.1c"})
public sealed interface Quantity permits Amount, Quantity.UpTo, Quantity.AnyNumber {
    /**
     * Any number up to a maximum.
     *
     * @param amount the maximum
     */
    @Rule("107.1c")
    record UpTo(Amount amount) implements Quantity {
        public UpTo {
            requireNonNull(amount, "amount");
        }
    }

    /** Any number, including zero. */
    @Rule("107.1c")
    record AnyNumber() implements Quantity {}
}
