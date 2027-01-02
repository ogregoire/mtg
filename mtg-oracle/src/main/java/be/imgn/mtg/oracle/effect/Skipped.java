package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.event.TurnPeriodChoice;

/** What a player skips. */
@Rule({"500.11", "614.10"})
public sealed interface Skipped {
    /**
     * The next step or phase of a kind that the player would have, as in "their next combat phase". Each such effect
     * skips one of its own.
     *
     * @param part the step or phase
     */
    @Rule("614.10a")
    record Next(TurnPeriod part) implements Skipped {
        public Next {
            requireNonNull(part, "part");
        }
    }

    /**
     * Every step or phase of a kind that has not started yet in this turn, as in "each instance of the chosen step or
     * phase this turn".
     *
     * @param part the step or phase
     */
    @Rule("614.10")
    record EachThisTurn(TurnPeriodChoice part) implements Skipped {
        public EachThisTurn {
            requireNonNull(part, "part");
        }
    }
}
