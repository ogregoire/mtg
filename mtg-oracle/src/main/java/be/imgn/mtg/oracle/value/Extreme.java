package be.imgn.mtg.oracle.value;

/** Which end of a range of numbers, as in "the lowest mana value". */
public enum Extreme {
    /** No other is lower. */
    LOWEST,
    /** No other is greater. */
    GREATEST
}
