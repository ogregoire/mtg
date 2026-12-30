package be.imgn.mtg.oracle.value;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/** Power, toughness, or both, which an effect sets or adds. */
@Rule({"208.1", "613.4"})
public sealed interface Size permits Size.Both, Size.Power {
    /**
     * Returns a power and a toughness, which are {@link Each} if they are the same.
     *
     * @param power the power
     * @param toughness the toughness
     * @return both of them
     */
    static Both of(Amount power, Amount toughness) {
        return power.equals(toughness) ? new Each(power) : new PowerAndToughness(power, toughness);
    }

    /** Power and toughness. */
    sealed interface Both extends Size permits Each, PowerAndToughness {}

    /**
     * The same amount for power and for toughness, as in "+3/+3" and "power and toughness are each equal to".
     *
     * @param amount the amount
     */
    record Each(Amount amount) implements Both {
        public Each {
            requireNonNull(amount, "amount");
        }
    }

    /**
     * Different amounts for power and for toughness, as in "+1/+0".
     *
     * @param power the power
     * @param toughness the toughness
     */
    record PowerAndToughness(Amount power, Amount toughness) implements Both {
        public PowerAndToughness {
            requireNonNull(power, "power");
            requireNonNull(toughness, "toughness");
            checkArgument(!power.equals(toughness), "the same amount for both is Each");
        }
    }

    /**
     * Only power, which leaves toughness as it is.
     *
     * @param amount the amount
     */
    record Power(Amount amount) implements Size {
        public Power {
            requireNonNull(amount, "amount");
        }
    }
}
