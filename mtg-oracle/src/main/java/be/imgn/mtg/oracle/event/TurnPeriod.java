package be.imgn.mtg.oracle.event;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/**
 * A stretch of a turn that a card names: a step, as in "untap step", or a phase, as in "combat phase" and "main phase".
 */
@Rule("500.1")
public sealed interface TurnPeriod extends TurnPeriodChoice {
    /**
     * A step.
     *
     * @param step the step, which is not a main phase
     */
    @Rule("500.1")
    record Step(TurnPart step) implements TurnPeriod {
        public Step {
            requireNonNull(step, "step");
            checkArgument(
                    step != TurnPart.PRECOMBAT_MAIN && step != TurnPart.POSTCOMBAT_MAIN, "%s is not a step", step);
        }
    }

    /**
     * A phase, with all its steps.
     *
     * @param phase the phase
     */
    @Rule("500.1")
    record Phase(be.imgn.mtg.oracle.event.Phase phase) implements TurnPeriod {
        public Phase {
            requireNonNull(phase, "phase");
        }
    }

    /** The main phase: each main phase of a turn, the precombat one and every postcombat one. */
    @Rule("505.1")
    record MainPhase() implements TurnPeriod {}
}
