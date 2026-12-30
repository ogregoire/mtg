package be.imgn.mtg.oracle.value;

import be.imgn.mtg.annotations.Rule;

/** What to do with a fraction. */
@Rule("107.1a")
public enum Rounding {
    /** Round it up. */
    UP,
    /** Round it down. */
    DOWN
}
