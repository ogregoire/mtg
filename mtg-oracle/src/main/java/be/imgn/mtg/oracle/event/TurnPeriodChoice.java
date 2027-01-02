package be.imgn.mtg.oracle.event;

import be.imgn.mtg.annotations.Rule;

/** A step or phase, or the one that a player chose. */
@Rule({"500.1", "608.2d"})
public sealed interface TurnPeriodChoice permits TurnPeriod, TurnPeriodChoice.ChosenStepOrPhase {
    /** The step or phase that a player chose for this spell or ability: "the chosen step or phase". */
    @Rule("608.2d")
    record ChosenStepOrPhase() implements TurnPeriodChoice {}
}
