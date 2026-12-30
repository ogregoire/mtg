package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.TurnPart;

/** The steps, and the phases without steps, in which players normally get priority. */
@Rule("117.3a")
public enum Step {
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
    END;

    TurnPart part() {
        return TurnPart.valueOf(name());
    }
}
