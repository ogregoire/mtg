package be.imgn.mtg.oracle.value;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Removed;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.select.ObjectSet;
import be.imgn.mtg.oracle.select.Selection;
import java.util.List;

/** A number that an effect or a cost uses. */
@Rule("107.1")
public sealed interface Amount extends Quantity, Removed {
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
     * The number of objects of a kind, or of the objects that words point at.
     *
     * @param objects the objects to count
     */
    @Rule("608.2h")
    record Count(ObjectSet objects) implements Amount {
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
    record Times(Amount factor, Amount amount) implements Amount {
        public Times {
            requireNonNull(factor, "factor");
            requireNonNull(amount, "amount");
        }

        /**
         * A multiple of an amount by a number.
         *
         * @param factor the number
         * @param amount what to multiply
         */
        public Times(int factor, Amount amount) {
            this(Amount.of(factor), amount);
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
     * The number of counters of a kind on objects, as in "for each charge counter on this artifact" and "the number of
     * charge counters on it". The counters of several objects are added.
     *
     * @param objects the objects
     * @param kind the kind of counter
     */
    @Rule({"122.1", "608.2h"})
    record CountersOn(Selection.OfObjects objects, CounterKind kind) implements Amount {
        public CountersOn {
            requireNonNull(objects, "objects");
            requireNonNull(kind, "kind");
        }
    }

    /**
     * The number of coin flips that a player won while these instructions were followed: "if you win two or more
     * flips", "for each flip you won".
     *
     * @param player the player
     */
    @Rule("705.2")
    record FlipsWon(Selection.OfPlayers player) implements Amount {
        public FlipsWon {
            requireNonNull(player, "player");
        }
    }

    /**
     * The mana that players have and did not spend, as in "the amount of unspent mana you have".
     *
     * @param player whose mana
     */
    @Rule("106.4")
    record UnspentMana(Selection.OfPlayers player) implements Amount {
        public UnspentMana {
            requireNonNull(player, "player");
        }
    }

    /** The damage that the prevention effect around it just prevented, as in "the damage prevented this way". */
    @Rule("615.5")
    record PreventedDamage() implements Amount {}

    /**
     * The number of counters that this spell or ability has removed so far, as in "remove all of them from it and
     * create that many tokens".
     */
    @Rule({"122.1", "608.2c", "608.2h"})
    record RemovedCounters() implements Amount {}
}
