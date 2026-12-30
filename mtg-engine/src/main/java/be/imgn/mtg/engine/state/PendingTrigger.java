package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;

/**
 * An ability that has triggered and has not been put on the stack yet.
 *
 * @param frame what its words refer to, with its controller and the event
 * @param ability the ability
 */
@Rule({"117.2a", "603.3a"})
public record PendingTrigger(Frame frame, Ability.Triggered ability) {
    public PendingTrigger {
        requireNonNull(frame, "frame");
        requireNonNull(ability, "ability");
    }
}
