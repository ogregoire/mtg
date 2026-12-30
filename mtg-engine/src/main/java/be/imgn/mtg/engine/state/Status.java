package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.Optional;

/**
 * The physical state of an object on the battlefield. Objects elsewhere have {@link #INITIAL}.
 *
 * @param tapped whether it is tapped
 * @param damage the damage marked on it
 * @param attachedTo what it is attached to, if anything
 * @param combat what it does in combat, if anything
 */
@Rule({"110.5", "120.6"})
public record Status(boolean tapped, int damage, Optional<Subject> attachedTo, Optional<CombatRole> combat) {
    /** An untapped permanent, without damage, not attached and not in combat. */
    @Rule("110.5b")
    public static final Status INITIAL = new Status(false, 0, Optional.empty(), Optional.empty());

    public Status {
        requireNonNull(attachedTo, "attachedTo");
        requireNonNull(combat, "combat");
    }

    /**
     * Returns this state, but tapped or untapped.
     *
     * @param newTapped whether it is tapped
     * @return the changed state
     */
    public Status withTapped(boolean newTapped) {
        return new Status(newTapped, damage, attachedTo, combat);
    }

    /**
     * Returns this state with another amount of damage.
     *
     * @param newDamage the damage
     * @return the changed state
     */
    public Status withDamage(int newDamage) {
        return new Status(tapped, newDamage, attachedTo, combat);
    }

    /**
     * Returns this state, but attached to something else.
     *
     * @param newAttachedTo what it is attached to, if anything
     * @return the changed state
     */
    public Status withAttachedTo(Optional<Subject> newAttachedTo) {
        return new Status(tapped, damage, newAttachedTo, combat);
    }

    /**
     * Returns this state with another role in combat.
     *
     * @param newCombat the role, if any
     * @return the changed state
     */
    public Status withCombat(Optional<CombatRole> newCombat) {
        return new Status(tapped, damage, attachedTo, newCombat);
    }
}
