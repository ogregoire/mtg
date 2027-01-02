package be.imgn.mtg.oracle.value;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.List;

/**
 * How many things a player chooses. An {@link Amount} is exactly that many, and the others let the player choose how
 * many too.
 */
@Rule({"107.1", "107.1c"})
public sealed interface Quantity permits Amount, Quantity.UpTo, Quantity.AnyNumber, Quantity.OneOf {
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

    /**
     * One of the numbers that the text lists, as in "one, two, or three target creatures".
     *
     * @param amounts the numbers, in the order of the text
     */
    @Rule("107.1c")
    record OneOf(List<Amount> amounts) implements Quantity {
        public OneOf {
            amounts = List.copyOf(amounts);
            checkArgument(amounts.size() > 1, "one number is an amount");
        }
    }
}
