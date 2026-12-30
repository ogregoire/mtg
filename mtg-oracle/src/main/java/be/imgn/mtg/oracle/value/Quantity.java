package be.imgn.mtg.oracle.value;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/** How many things a player chooses. */
@Rule("107.1c")
public sealed interface Quantity {
    /**
     * Creates a quantity that is a certain number.
     *
     * @param value the number
     * @return the quantity
     */
    static Quantity exactly(int value) {
        return new Exactly(Amount.of(value));
    }

    /**
     * A certain number.
     *
     * @param amount the number
     */
    @Rule("107.1")
    record Exactly(Amount amount) implements Quantity {
        public Exactly {
            requireNonNull(amount, "amount");
        }
    }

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
