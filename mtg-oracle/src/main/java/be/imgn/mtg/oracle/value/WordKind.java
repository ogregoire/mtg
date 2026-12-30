package be.imgn.mtg.oracle.value;

import be.imgn.mtg.annotations.Rule;

/** The words that an effect can replace in the text of an object. */
@Rule("612.2")
public enum WordKind {
    /** One of the five colors. */
    @Rule("105.1")
    COLOR,
    /** One of the five basic land types. */
    @Rule("305.6")
    BASIC_LAND_TYPE
}
