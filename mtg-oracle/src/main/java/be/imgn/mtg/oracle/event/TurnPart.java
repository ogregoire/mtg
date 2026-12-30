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
    CLEANUP
}
