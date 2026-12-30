package be.imgn.mtg.engine.query;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.ResolvedRule;
import be.imgn.mtg.oracle.effect.Continuous;
import java.util.Optional;

/**
 * A continuous effect that changes the rules of the game or replaces events, and that applies now.
 *
 * @param key identifies the effect
 * @param frame what its words refer to
 * @param effect the effect
 * @param resolved the effect of a resolved spell or ability, or empty if it comes from a static ability
 */
@Rule({"613.11", "614.1"})
public record ActiveRule(Object key, Frame frame, Continuous effect, Optional<ResolvedRule> resolved) {
    public ActiveRule {
        requireNonNull(key, "key");
        requireNonNull(frame, "frame");
        requireNonNull(effect, "effect");
        requireNonNull(resolved, "resolved");
    }
}
