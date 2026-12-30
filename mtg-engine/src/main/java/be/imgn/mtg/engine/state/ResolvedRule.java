package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Continuous;
import java.util.ArrayList;

/**
 * A continuous effect that changes the rules of the game or replaces events, and that a spell or ability created when
 * it resolved. Unlike an effect on characteristics, it can affect objects that it did not affect at first.
 *
 * @param timestamp when it was created, which also identifies it
 * @param frame what its words refer to
 * @param effect the effect
 * @param remaining how often it can still apply, or how much damage it can still prevent
 * @param lifetime how long it lasts
 */
@Rule({"611.2c", "615.7"})
public record ResolvedRule(long timestamp, Frame frame, Continuous effect, int remaining, Lifetime lifetime) {
    /** For an effect that is not used up. */
    public static final int UNLIMITED = Integer.MAX_VALUE;

    public ResolvedRule {
        requireNonNull(frame, "frame");
        requireNonNull(effect, "effect");
        requireNonNull(lifetime, "lifetime");
    }

    /**
     * Returns this effect after it was used.
     *
     * @param used how much of it was used
     * @return the effect with what remains of it
     */
    public ResolvedRule without(int used) {
        return remaining == UNLIMITED ? this : new ResolvedRule(timestamp, frame, effect, remaining - used, lifetime);
    }

    /** Returns this effect, which also applies to damage from the permanent that a chosen spell becomes. */
    @Rule("609.7a")
    ResolvedRule continuingOn(ObjectId spell, ObjectId permanent) {
        var memory = frame.memory();
        if (!memory.get(Memory.SOURCES).contains(spell)) {
            return this;
        }
        var sources = new ArrayList<>(memory.get(Memory.SOURCES));
        sources.add(permanent);
        return new ResolvedRule(
                timestamp, frame.with(memory.with(Memory.SOURCES, sources)), effect, remaining, lifetime);
    }
}
