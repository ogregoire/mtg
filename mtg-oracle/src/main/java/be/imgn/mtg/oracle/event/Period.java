package be.imgn.mtg.oracle.event;

/** A stretch of the past. */
public enum Period {
    /** Since this turn began. */
    THIS_TURN,
    /** During the previous turn. */
    LAST_TURN,
    /** Since the game began. */
    THIS_GAME,
    /** While this spell or ability is resolving, and because of it: "this way". */
    THIS_WAY
}
