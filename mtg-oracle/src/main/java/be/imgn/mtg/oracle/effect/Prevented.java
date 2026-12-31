package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.value.Amount;

/** How much of the damage an effect prevents. */
@Rule("615.1a")
public sealed interface Prevented {
    /** All of it, as in "prevent all combat damage" and "prevent that damage". */
    @Rule("615.1a")
    record All() implements Prevented {}

    /**
     * A part of it, each time that damage would be dealt, as in "prevent 1 of that damage".
     *
     * @param amount how much each time
     */
    @Rule("615.10")
    record Part(Amount amount) implements Prevented {
        public Part {
            requireNonNull(amount, "amount");
        }
    }

    /**
     * An amount in total, however many times damage would be dealt, as in "prevent the next 3 damage". The effect ends
     * when it prevented that much.
     *
     * @param amount how much in total
     */
    @Rule("615.7")
    record Total(Amount amount) implements Prevented {
        public Total {
            requireNonNull(amount, "amount");
        }
    }
}
