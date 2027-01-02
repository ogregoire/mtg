package be.imgn.mtg.oracle.value;

import be.imgn.mtg.annotations.Rule;

/** A characteristic that objects can have in common, or that one object can have of another. */
@Rule("109.3")
public enum Characteristic {
    /** The colors. */
    @Rule("105.2")
    COLOR,
    /** The creature types. */
    @Rule("205.3m")
    CREATURE_TYPE,
    /** The names. */
    @Rule("201.2")
    NAME,
    /** The card types. */
    @Rule("205.2a")
    CARD_TYPE,
    /** The mana value. */
    @Rule("202.3")
    MANA_VALUE,
    /** The power. */
    @Rule("208.1")
    POWER,
    /** The toughness. */
    @Rule("208.1")
    TOUGHNESS
}
