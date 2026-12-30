package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.Optional;

/**
 * The physical state of an object on the battlefield. Objects elsewhere have {@link #INITIAL}.
 *
 * @param tapped whether it is tapped
 * @param damage the damage marked on it
 * @param deathtouched whether a source with deathtouch dealt damage to it since state-based actions were last checked
 * @param attachedTo what it is attached to, if anything
 * @param combat what it does in combat, if anything
 */
@Rule({"110.5", "120.6", "704.5h"})
public record Status(
        boolean tapped, int damage, boolean deathtouched, Optional<Subject> attachedTo, Optional<CombatRole> combat) {
    /** An untapped permanent, without damage, not attached and not in combat. */
    @Rule("110.5b")
    public static final Status INITIAL = new Status(false, 0, false, Optional.empty(), Optional.empty());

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
        return new Status(newTapped, damage, deathtouched, attachedTo, combat);
    }

    /**
     * Returns this state with another amount of damage.
     *
     * @param newDamage the damage
     * @return the changed state
     */
    public Status withDamage(int newDamage) {
        return new Status(tapped, newDamage, deathtouched, attachedTo, combat);
    }

    /**
     * Returns this state, but dealt damage by a source with deathtouch, or not.
     *
     * @param newDeathtouched whether it was
     * @return the changed state
     */
    public Status withDeathtouched(boolean newDeathtouched) {
        return new Status(tapped, damage, newDeathtouched, attachedTo, combat);
    }

    /**
     * Returns this state, but attached to something else.
     *
     * @param newAttachedTo what it is attached to, if anything
     * @return the changed state
     */
    public Status withAttachedTo(Optional<Subject> newAttachedTo) {
        return new Status(tapped, damage, deathtouched, newAttachedTo, combat);
    }

    /**
     * Returns this state with another role in combat.
     *
     * @param newCombat the role, if any
     * @return the changed state
     */
    public Status withCombat(Optional<CombatRole> newCombat) {
        return new Status(tapped, damage, deathtouched, attachedTo, newCombat);
    }
}
