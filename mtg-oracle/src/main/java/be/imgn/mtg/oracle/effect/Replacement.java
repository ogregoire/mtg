package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import java.util.List;

/** What happens instead of an event. */
@Rule("614.1")
public sealed interface Replacement {
    /** The permanent enters tapped. */
    @Rule("614.1d")
    record EnterTapped() implements Replacement {}

    /**
     * The permanent enters with counters.
     *
     * @param amount how many
     * @param kind the kind of counter
     */
    @Rule("614.1c")
    record EnterWithCounters(Amount amount, CounterKind kind) implements Replacement {
        public EnterWithCounters {
            requireNonNull(amount, "amount");
            requireNonNull(kind, "kind");
        }
    }

    /**
     * The permanent enters as a copy of another object: it has the copiable values of that object from the moment that
     * it enters.
     *
     * @param original what it copies
     */
    @Rule({"614.1c", "707.2", "707.5"})
    record EnterAsCopy(Selection.OfObjects original) implements Replacement {
        public EnterAsCopy {
            requireNonNull(original, "original");
        }
    }

    /**
     * A player may have something happen instead of the event, as in "you may have this artifact enter as a copy of".
     * If the player does not, the event happens as it would.
     *
     * @param player who decides
     * @param replacement what the player may have happen
     */
    @Rule({"614.1c", "614.12a"})
    record May(Selection.OfPlayers player, Replacement replacement) implements Replacement {
        public May {
            requireNonNull(player, "player");
            requireNonNull(replacement, "replacement");
        }
    }

    /**
     * The object goes to another zone.
     *
     * @param zone the zone
     */
    @Rule("614.1a")
    record MoveTo(Zone zone) implements Replacement {
        public MoveTo {
            requireNonNull(zone, "zone");
        }
    }

    /** The permanent is regenerated instead of being destroyed. */
    @Rule("701.19b")
    record Regenerate() implements Replacement {}

    /**
     * Several times the damage is dealt.
     *
     * @param factor how many times
     */
    @Rule("701.10g")
    record MultiplyDamage(Amount factor) implements Replacement {
        public MultiplyDamage {
            requireNonNull(factor, "factor");
        }
    }

    /**
     * The damage is dealt to another object.
     *
     * @param recipient the object
     */
    @Rule("614.9")
    record RedirectDamage(Selection.OfObjects recipient) implements Replacement {
        public RedirectDamage {
            requireNonNull(recipient, "recipient");
        }
    }

    /**
     * The life total becomes a number instead of a smaller one.
     *
     * @param total the number
     */
    @Rule("614.1a")
    record LowerLifeTo(Amount total) implements Replacement {
        public LowerLifeTo {
            requireNonNull(total, "total");
        }
    }

    /**
     * Effects happen instead of the event.
     *
     * @param effects the effects
     */
    @Rule({"614.1a", "614.6"})
    record DoInstead(List<Effect> effects) implements Replacement {
        public DoInstead {
            effects = List.copyOf(effects);
        }
    }

    /**
     * The event happens, and effects happen as a part of it, such as a choice "as" a permanent enters. For a permanent
     * that enters, "you" is the player under whose control it enters, and the effects happen before it enters.
     *
     * @param effects the effects
     */
    @Rule({"614.1", "614.1c", "614.12a"})
    record DoAlso(List<Effect> effects) implements Replacement {
        public DoAlso {
            effects = List.copyOf(effects);
        }
    }
}
