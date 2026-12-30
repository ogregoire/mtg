package be.imgn.mtg.oracle.card;

import be.imgn.mtg.annotations.Rule;

/** A number printed in the corner of a card. */
@Rule("208.1")
public sealed interface PrintedNumber {
    /**
     * A number.
     *
     * @param value the number
     */
    @Rule("208.1")
    record Fixed(int value) implements PrintedNumber {}

    /** A star, whose value an ability of the card defines. */
    @Rule("208.2")
    record Star() implements PrintedNumber {}

    /** The letter X. */
    @Rule("107.3")
    record Variable() implements PrintedNumber {}

    /**
     * A star plus a number, such as 1+*.
     *
     * @param value the number
     */
    @Rule("208.2")
    record StarPlus(int value) implements PrintedNumber {}
}
