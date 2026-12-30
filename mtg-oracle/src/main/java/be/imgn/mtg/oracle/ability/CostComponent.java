package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Quantity;

/** One thing to do to pay a cost. */
@Rule("118.1")
public sealed interface CostComponent {
    /**
     * Mana to pay.
     *
     * @param cost the mana
     */
    @Rule("118.3a")
    record Mana(ManaCost cost) implements CostComponent {
        public Mana {
            requireNonNull(cost, "cost");
        }
    }

    /**
     * Life to pay.
     *
     * @param amount how much
     */
    @Rule("119.4")
    record PayLife(Amount amount) implements CostComponent {
        public PayLife {
            requireNonNull(amount, "amount");
        }
    }

    /**
     * Permanents to sacrifice.
     *
     * @param quantity how many
     * @param permanents which permanents
     */
    @Rule("701.21a")
    record Sacrifice(Quantity quantity, ObjectFilter permanents) implements CostComponent {
        public Sacrifice {
            requireNonNull(quantity, "quantity");
            requireNonNull(permanents, "permanents");
        }
    }

    /**
     * Cards to discard.
     *
     * @param quantity how many
     * @param cards which cards
     */
    @Rule("701.9a")
    record Discard(Quantity quantity, ObjectFilter cards) implements CostComponent {
        public Discard {
            requireNonNull(quantity, "quantity");
            requireNonNull(cards, "cards");
        }
    }

    /**
     * Untapped permanents to tap. The tap symbol means "Tap this permanent". No card says that in words, so a cost that
     * taps {@link Selection.This} always comes from the symbol, which a creature cannot use at once.
     *
     * @param objects the permanents: this one, or others that the player chooses
     */
    @Rule({"107.5", "302.6", "701.26a"})
    record Tap(Selection.OfObjects objects) implements CostComponent {
        public Tap {
            requireNonNull(objects, "objects");
        }
    }
}
