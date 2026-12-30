package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;

/**
 * A part of the damage that an effect deals at once.
 *
 * @param amount how much damage each of the recipients is dealt
 * @param recipients the objects and players
 */
@Rule("120.1")
public record DamagePortion(Amount amount, Selection recipients) {
    public DamagePortion {
        requireNonNull(amount, "amount");
        requireNonNull(recipients, "recipients");
    }
}
