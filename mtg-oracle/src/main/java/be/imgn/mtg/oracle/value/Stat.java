package be.imgn.mtg.oracle.value;

import be.imgn.mtg.annotations.Rule;

/** A numeric characteristic that effects can refer to. */
@Rule("109.3")
public enum Stat {
    /** Power. */
    POWER,
    /** Toughness. */
    TOUGHNESS,
    /** Mana value. */
    MANA_VALUE
}
