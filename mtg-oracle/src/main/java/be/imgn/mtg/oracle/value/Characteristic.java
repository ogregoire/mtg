package be.imgn.mtg.oracle.value;

import be.imgn.mtg.annotations.Rule;

/** A characteristic whose value a player can choose. */
@Rule("607.2d")
public enum Characteristic {
    /** One of the five colors. */
    @Rule("105.4")
    COLOR,
    /** One creature type. */
    @Rule("205.3m")
    CREATURE_TYPE,
    /** The name of a card. */
    @Rule("201.4")
    NAME
}
