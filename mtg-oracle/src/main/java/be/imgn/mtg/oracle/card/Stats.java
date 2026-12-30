package be.imgn.mtg.oracle.card;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/** What is printed in the lower right corner of a card. */
@Rule("200.1")
public sealed interface Stats {
    /** Nothing. */
    record None() implements Stats {}

    /**
     * Power and toughness.
     *
     * @param power the power
     * @param toughness the toughness
     */
    @Rule("208.1")
    record Creature(PrintedNumber power, PrintedNumber toughness) implements Stats {
        public Creature {
            requireNonNull(power, "power");
            requireNonNull(toughness, "toughness");
        }
    }

    /**
     * Loyalty.
     *
     * @param loyalty the loyalty
     */
    @Rule("209.1")
    record Planeswalker(PrintedNumber loyalty) implements Stats {
        public Planeswalker {
            requireNonNull(loyalty, "loyalty");
        }
    }

    /**
     * Defense.
     *
     * @param defense the defense
     */
    @Rule("210.1")
    record Battle(PrintedNumber defense) implements Stats {
        public Battle {
            requireNonNull(defense, "defense");
        }
    }
}
