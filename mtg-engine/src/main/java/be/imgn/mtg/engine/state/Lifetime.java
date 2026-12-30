package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.value.Duration;

/**
 * How long a continuous effect of a resolved spell or ability lasts.
 *
 * @param duration the duration
 * @param frame what the duration refers to
 */
@Rule("611.2a")
public record Lifetime(Duration duration, Frame frame) {
    public Lifetime {
        requireNonNull(duration, "duration");
        requireNonNull(frame, "frame");
    }
}
