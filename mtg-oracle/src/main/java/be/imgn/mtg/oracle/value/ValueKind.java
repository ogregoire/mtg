package be.imgn.mtg.oracle.value;

import be.imgn.mtg.annotations.Rule;

/** What a player can be told to choose a value of. It does not need to be a characteristic of an object. */
@Rule("607.2d")
public enum ValueKind {
    /** One of the five colors. */
    @Rule("105.4")
    COLOR,
    /** One creature type. */
    @Rule("205.3m")
    CREATURE_TYPE,
    /** The name of a card. */
    @Rule("201.4")
    CARD_NAME
}
