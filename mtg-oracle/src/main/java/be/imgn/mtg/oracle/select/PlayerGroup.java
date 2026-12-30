package be.imgn.mtg.oracle.select;

import be.imgn.mtg.annotations.Rule;

/** A set of players, seen from the controller of an ability. */
@Rule("102.1")
public enum PlayerGroup {
    /** Every player. */
    ALL,
    /** The opponents of the controller. */
    OPPONENTS,
    /** Every player but the controller. */
    OTHERS
}
