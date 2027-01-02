package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.value.Amount;

/** How much more or less a spell or ability costs: printed mana, or that mana for each of something. */
@Rule({"118.7", "601.2f"})
public sealed interface CostChange permits ManaCost, CostChange.ForEach {
    /**
     * Mana as many times as something is counted, as in "{1} more to cast for each artifact its controller controls".
     *
     * @param count how many times
     * @param mana the mana each time, as the card prints it
     */
    @Rule({"601.2f", "608.2h"})
    record ForEach(Amount count, ManaCost mana) implements CostChange {
        public ForEach {
            requireNonNull(count, "count");
            requireNonNull(mana, "mana");
        }
    }
}
