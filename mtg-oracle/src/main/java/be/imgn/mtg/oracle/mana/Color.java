package be.imgn.mtg.oracle.mana;

import be.imgn.mtg.annotations.Rule;

/** The five colors. */
@Rule("105.1")
public enum Color implements ColorChoice {
    /** White. */
    WHITE,
    /** Blue. */
    BLUE,
    /** Black. */
    BLACK,
    /** Red. */
    RED,
    /** Green. */
    GREEN
}
