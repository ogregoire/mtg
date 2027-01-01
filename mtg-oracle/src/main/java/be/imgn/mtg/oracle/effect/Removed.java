package be.imgn.mtg.oracle.effect;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.value.Amount;

/** How many counters are removed from an object: an {@link Amount} of them, or all of them. */
@Rule("122.1")
public sealed interface Removed permits Amount, Removed.All {
    /** All of them, as in "remove all fate counters" and "remove all of them". */
    @Rule("122.1")
    record All() implements Removed {}
}
