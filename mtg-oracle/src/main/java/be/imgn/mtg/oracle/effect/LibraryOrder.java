package be.imgn.mtg.oracle.effect;

import be.imgn.mtg.annotations.Rule;

/** In which order several cards are put on top or on the bottom of a library. */
@Rule("401.4")
public enum LibraryOrder {
    /** In any order, which the owner of the cards chooses. It is also the order when the card names none. */
    @Rule("401.4")
    ANY,
    /** In a random order, which nobody chooses. */
    @Rule("401.4")
    RANDOM
}
