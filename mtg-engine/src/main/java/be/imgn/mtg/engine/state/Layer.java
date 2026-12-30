package be.imgn.mtg.engine.state;

import be.imgn.mtg.annotations.Rule;

/** The layers and sublayers in which continuous effects apply, in that order. */
@Rule({"613.1", "613.4"})
public enum Layer {
    /** Copy effects. */
    @Rule("613.2a")
    COPY,
    /** Changes of control. */
    @Rule("613.1b")
    CONTROL,
    /** Layer 3: changes of text. */
    @Rule("613.1c")
    TEXT,
    /** Changes to card types, subtypes and supertypes. */
    @Rule("613.1d")
    TYPE,
    /** Changes to colors. */
    @Rule("613.1e")
    COLOR,
    /** Added and removed abilities, and keyword counters. */
    @Rule("613.1f")
    ABILITY,
    /** Characteristic-defining abilities that define power or toughness. */
    @Rule("613.4a")
    DEFINED_POWER_TOUGHNESS,
    /** Effects that set power and toughness. */
    @Rule("613.4b")
    SET_POWER_TOUGHNESS,
    /** Effects and counters that add to or subtract from power and toughness. */
    @Rule("613.4c")
    MODIFY_POWER_TOUGHNESS,
    /** Effects that switch power and toughness. */
    @Rule("613.4d")
    SWITCH_POWER_TOUGHNESS
}
