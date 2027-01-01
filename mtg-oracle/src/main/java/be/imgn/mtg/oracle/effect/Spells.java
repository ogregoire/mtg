package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.value.Amount;

/** Which spells players can't cast: the words after "can't cast". */
@Rule({"101.2", "601.3"})
public sealed interface Spells {
    /**
     * Spells of a kind, as in "creature spells".
     *
     * @param filter which spells
     */
    record Matching(ObjectFilter filter) implements Spells {
        public Matching {
            requireNonNull(filter, "filter");
        }
    }

    /**
     * More spells than a number in the same turn, as in "more than one spell each turn".
     *
     * @param amount how many spells each player can still cast each turn
     */
    record MoreThanEachTurn(Amount amount) implements Spells {
        public MoreThanEachTurn {
            requireNonNull(amount, "amount");
        }
    }
}
