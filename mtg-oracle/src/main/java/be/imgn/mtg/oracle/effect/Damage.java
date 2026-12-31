package be.imgn.mtg.oracle.effect;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import java.util.List;

/** What damage a source deals: how much, and to what. */
@Rule("120.1")
public sealed interface Damage {
    /**
     * An amount to each recipient, as in "2 damage to any target".
     *
     * @param amount how much damage each of the recipients is dealt
     * @param recipients the objects and players
     */
    @Rule("120.1")
    record To(Amount amount, Selection recipients) implements Damage {
        public To {
            requireNonNull(amount, "amount");
            requireNonNull(recipients, "recipients");
        }
    }

    /**
     * An amount that the controller of the source divided among the targets, as in "5 damage divided as you choose
     * among any number of targets".
     *
     * @param total the damage to divide
     * @param among the targets
     */
    @Rule("601.2d")
    record Divided(Amount total, Selection.Subject among) implements Damage {
        public Divided {
            requireNonNull(total, "total");
            requireNonNull(among, "among");
        }
    }

    /**
     * Several amounts that are dealt at the same time, as in "2 damage to any target and 3 damage to you".
     *
     * @param damages each amount with its recipients
     */
    @Rule("120.1")
    record AllOf(List<To> damages) implements Damage {
        public AllOf {
            damages = List.copyOf(damages);
            checkArgument(damages.size() > 1, "one amount is To");
        }
    }
}
