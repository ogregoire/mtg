package be.imgn.mtg.oracle.mana;

import be.imgn.mtg.annotations.Rule;

/** A color, or the one that a player chose. */
@Rule({"105.1", "607.2d"})
public sealed interface ColorChoice permits Color, ColorChoice.ChosenColor {
    /** The color that a player chose for this object, spell or ability. */
    @Rule({"105.4", "607.2d"})
    record ChosenColor() implements ColorChoice {}
}
