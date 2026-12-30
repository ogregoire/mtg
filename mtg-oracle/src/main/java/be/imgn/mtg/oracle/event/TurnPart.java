package be.imgn.mtg.oracle.event;

import be.imgn.mtg.annotations.Rule;

/** A step, or a phase that has no steps. */
@Rule("500.1")
public enum TurnPart {
    /** The untap step. */
    UNTAP,
    /** The upkeep step. */
    UPKEEP,
    /** The draw step. */
    DRAW,
    /** The precombat main phase. */
    PRECOMBAT_MAIN,
    /** The beginning of combat step. */
    BEGINNING_OF_COMBAT,
    /** The declare attackers step. */
    DECLARE_ATTACKERS,
    /** The declare blockers step. */
    DECLARE_BLOCKERS,
    /** The combat damage step. */
    COMBAT_DAMAGE,
    /** The end of combat step. */
    END_OF_COMBAT,
    /** The postcombat main phase. */
    POSTCOMBAT_MAIN,
    /** The end step. */
    END,
    /** The cleanup step. */
    CLEANUP;

    /**
     * Returns the phase that this step belongs to, or that it is.
     *
     * @return the phase
     */
    public Phase phase() {
        return switch (this) {
            case UNTAP, UPKEEP, DRAW -> Phase.BEGINNING;
            case PRECOMBAT_MAIN -> Phase.PRECOMBAT_MAIN;
            case BEGINNING_OF_COMBAT, DECLARE_ATTACKERS, DECLARE_BLOCKERS, COMBAT_DAMAGE, END_OF_COMBAT -> Phase.COMBAT;
            case POSTCOMBAT_MAIN -> Phase.POSTCOMBAT_MAIN;
            case END, CLEANUP -> Phase.ENDING;
        };
    }
}
