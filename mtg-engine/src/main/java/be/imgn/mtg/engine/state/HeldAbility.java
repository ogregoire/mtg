package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;

/**
 * An ability that an object has.
 *
 * @param ability the ability
 * @param since the timestamp of the effect that granted it, or 0 if it comes with the object
 */
@Rule("613.7a")
public record HeldAbility(Ability ability, long since) {
    public HeldAbility {
        requireNonNull(ability, "ability");
    }
}
