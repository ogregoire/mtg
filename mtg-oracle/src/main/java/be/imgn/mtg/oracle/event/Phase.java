package be.imgn.mtg.oracle.event;

import be.imgn.mtg.annotations.Rule;

/** The phases of a turn, in order. */
@Rule("500.1")
public enum Phase {
    /** The beginning phase. */
    BEGINNING,
    /** The first main phase. */
    @Rule("505.1a")
    PRECOMBAT_MAIN,
    /** The combat phase. */
    COMBAT,
    /** Every other main phase. */
    @Rule("505.1a")
    POSTCOMBAT_MAIN,
    /** The ending phase. */
    ENDING
}
