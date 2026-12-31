package be.imgn.mtg.oracle.card;

import be.imgn.mtg.annotations.Rule;

/** A name, or the one that a player chose. */
@Rule({"201.2", "607.2d"})
public sealed interface NameChoice permits Named, NameChoice.ChosenCardName {
    /** The card name that a player chose for this object, spell or ability. */
    @Rule({"201.4", "607.2d"})
    record ChosenCardName() implements NameChoice {}
}
