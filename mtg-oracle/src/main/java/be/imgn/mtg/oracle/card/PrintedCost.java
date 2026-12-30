package be.imgn.mtg.oracle.card;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.mana.ManaCost;

/** The mana cost printed on a card, or its absence. */
@Rule("202.1")
public sealed interface PrintedCost {
    /**
     * A mana cost, which may be {@code {0}}.
     *
     * @param cost the cost
     */
    @Rule("202.1a")
    record Mana(ManaCost cost) implements PrintedCost {
        public Mana {
            requireNonNull(cost, "cost");
        }
    }

    /** No mana cost, which is a cost that cannot be paid. */
    @Rule("202.1b")
    record None() implements PrintedCost {}
}
