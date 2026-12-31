package be.imgn.mtg.oracle.value;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import java.util.List;

/** A number that an effect or a cost uses. */
@Rule("107.1")
public sealed interface Amount extends Quantity {
    /**
     * Creates an amount that is a number.
     *
     * @param value the number
     * @return the amount
     */
    static Amount of(int value) {
        return new Fixed(value);
    }

    /**
     * A number.
     *
     * @param value the number
     */
    @Rule("107.1")
    record Fixed(int value) implements Amount {}

    /** The value of X for the spell or ability. */
    @Rule("107.3")
    record X() implements Amount {}

    /**
     * The number of objects of a kind.
     *
     * @param objects the objects to count
     */
    @Rule("608.2h")
    record Count(Objects objects) implements Amount {
        public Count {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * A numeric characteristic of an object. The values of several objects are added.
     *
     * @param stat the characteristic
     * @param objects the object
     */
    @Rule("608.2h")
    record StatOf(Stat stat, Selection.OfObjects objects) implements Amount {
        public StatOf {
            requireNonNull(stat, "stat");
            requireNonNull(objects, "objects");
        }
    }

    /** The number in the event that triggered the ability, as in "that much". */
    @Rule("608.2h")
    record EventAmount() implements Amount {}

    /**
     * How often something happened.
     *
     * @param event what happened
     * @param period when
     */
    @Rule("608.2h")
    record Occurrences(EventPattern event, Period period) implements Amount {
        public Occurrences {
            requireNonNull(event, "event");
            requireNonNull(period, "period");
        }
    }

    /**
     * The sum of several amounts.
     *
     * @param amounts what to add
     */
    @Rule("107.1")
    record Sum(List<Amount> amounts) implements Amount {
        public Sum {
            amounts = List.copyOf(amounts);
        }
    }

    /**
     * A multiple of an amount.
     *
     * @param factor the factor, which may be negative
     * @param amount what to multiply
     */
    @Rule("107.1")
    record Times(int factor, Amount amount) implements Amount {
        public Times {
            requireNonNull(amount, "amount");
        }
    }

    /**
     * The life total of a player.
     *
     * @param player the player
     */
    @Rule("119.1")
    record LifeTotal(Selection.OfPlayers player) implements Amount {
        public LifeTotal {
            requireNonNull(player, "player");
        }
    }

    /**
     * Half of an amount.
     *
     * @param amount what to divide
     * @param rounding what to do with a fraction
     */
    @Rule("107.1a")
    record Half(Amount amount, Rounding rounding) implements Amount {
        public Half {
            requireNonNull(amount, "amount");
            requireNonNull(rounding, "rounding");
        }
    }

    /**
     * How many objects there are in a group.
     *
     * @param objects the objects
     */
    @Rule("608.2h")
    record SizeOf(Selection.OfObjects objects) implements Amount {
        public SizeOf {
            requireNonNull(objects, "objects");
        }
    }
}
