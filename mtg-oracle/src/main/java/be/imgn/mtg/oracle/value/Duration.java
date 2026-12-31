package be.imgn.mtg.oracle.value;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/** How long a continuous effect lasts. */
@Rule("611.2a")
public sealed interface Duration {
    /** No duration is stated. A delayed triggered ability without one triggers only once. */
    @Rule("603.7b")
    record None() implements Duration {}

    /** Durations without parameters. */
    @Rule("611.2a")
    enum Fixed implements Duration {
        /** Until the end of the turn, or this turn. */
        @Rule("514.2")
        UNTIL_END_OF_TURN,
        /** Until the end of the game. */
        @Rule("611.2a")
        INDEFINITE
    }

    /**
     * As long as a condition is true.
     *
     * @param condition the condition
     */
    @Rule("611.2b")
    record AsLongAs(Condition condition) implements Duration {
        public AsLongAs {
            requireNonNull(condition, "condition");
        }
    }
}
