package be.imgn.mtg.oracle.select;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.value.Amount;

/** What a player discards: cards that the words already point at, or a number of cards from the hand. */
@Rule({"701.9a", "701.9b"})
public sealed interface Discarded permits Selection.OfObjects, Discarded.CardsOfChoice, Discarded.CardsAtRandom {
    /**
     * Cards that the player who discards chooses, as in "discards two cards".
     *
     * @param amount how many cards
     */
    @Rule("701.9b")
    record CardsOfChoice(Amount amount) implements Discarded {
        public CardsOfChoice {
            requireNonNull(amount, "amount");
        }
    }

    /**
     * Cards that chance chooses, as in "discards two cards at random".
     *
     * @param amount how many cards
     */
    @Rule("701.9b")
    record CardsAtRandom(Amount amount) implements Discarded {
        public CardsAtRandom {
            requireNonNull(amount, "amount");
        }
    }
}
