package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;

/** A subtype, or the one that a player chose. */
@Rule({"205.3", "607.2d"})
public sealed interface SubtypeChoice permits Subtype, SubtypeChoice.ChosenCreatureType {
    /** The creature type that a player chose for this object, spell or ability. */
    @Rule({"205.3m", "607.2d"})
    record ChosenCreatureType() implements SubtypeChoice {}
}
