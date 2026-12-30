package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.effect.Uses;

/**
 * A delayed triggered ability that was created and waits for its event.
 *
 * @param frame what its words refer to
 * @param ability the ability
 * @param uses whether it triggers once, or every time this turn
 */
@Rule({"603.7a", "603.7b"})
public record DelayedTrigger(Frame frame, Ability.Triggered ability, Uses uses) {
    public DelayedTrigger {
        requireNonNull(frame, "frame");
        requireNonNull(ability, "ability");
        requireNonNull(uses, "uses");
    }
}
