package be.imgn.mtg.oracle.value;

import be.imgn.mtg.annotations.Rule;

/** A characteristic that objects can have in common. */
@Rule("109.3")
public enum Characteristic {
    /** The colors. */
    @Rule("105.2")
    COLOR,
    /** The creature types. */
    @Rule("205.3m")
    CREATURE_TYPE,
    /** The card types. */
    @Rule("205.2a")
    CARD_TYPE,
    /** The names. */
    @Rule("201.2")
    NAME
}
