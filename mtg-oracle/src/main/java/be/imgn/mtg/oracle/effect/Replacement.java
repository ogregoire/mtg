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

    /** All the damage is prevented. */
    @Rule("615.1a")
    record PreventDamage() implements Replacement {}

    /**
     * A certain amount of damage is prevented, however many times it is dealt.
     *
     * @param amount how much
     */
    @Rule("615.7")
    record PreventNextDamage(Amount amount) implements Replacement {
        public PreventNextDamage {
            requireNonNull(amount, "amount");
        }
    }

    /** The permanent is regenerated instead of being destroyed. */
    @Rule("701.19b")
    record Regenerate() implements Replacement {}

    /**
     * A part of the damage is prevented, each time that it would be dealt.
     *
     * @param amount how much
     */
    @Rule("615.10")
    record PreventSomeDamage(Amount amount) implements Replacement {
        public PreventSomeDamage {
            requireNonNull(amount, "amount");
        }
    }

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
