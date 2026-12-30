package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.List;
import java.util.Optional;

/**
 * What the words of a spell or ability refer to.
 *
 * @param source the object that the spell or ability comes from
 * @param you its controller
 * @param targets the chosen targets, for each target requirement
 * @param event the event that triggered it, if any
 * @param x the value of X, or 0
 * @param memory what else it refers to
 */
@Rule({"109.5", "113.7"})
public record Frame(
        ObjectId source, PlayerId you, List<List<Subject>> targets, Optional<GameEvent> event, int x, Memory memory) {
    public Frame {
        requireNonNull(source, "source");
        requireNonNull(you, "you");
        targets = targets.stream().map(List::copyOf).toList();
        requireNonNull(event, "event");
        requireNonNull(memory, "memory");
    }

    /**
     * Creates a frame with nothing to remember.
     *
     * @param source the object that the spell or ability comes from
     * @param you its controller
     * @param targets the chosen targets, for each target requirement
     * @param event the event that triggered it, if any
     * @param x the value of X, or 0
     */
    public Frame(ObjectId source, PlayerId you, List<List<Subject>> targets, Optional<GameEvent> event, int x) {
        this(source, you, targets, event, x, Memory.NONE);
    }

    /**
     * Returns the frame of a static or activated ability.
     *
     * @param source the object that has the ability
     * @return the frame
     */
    @Rule("109.5")
    public static Frame of(ObjectView source) {
        return new Frame(
                source.id(),
                source.controller(),
                List.of(),
                Optional.empty(),
                0,
                source.object().announcement().memory());
    }

    /**
     * Returns this frame for the event of a delayed triggered ability.
     *
     * @param newEvent the event
     * @return the changed frame
     */
    @Rule("603.7c")
    public Frame during(GameEvent newEvent) {
        return new Frame(source, you, targets, Optional.of(newEvent), x, memory.with(Memory.EARLIER, event));
    }

    /**
     * Returns the frame of the ability that created this delayed triggered ability.
     *
     * @return the frame
     */
    @Rule("603.7c")
    public Frame earlier() {
        return new Frame(
                source, you, targets, memory.get(Memory.EARLIER), x, memory.with(Memory.EARLIER, Optional.empty()));
    }

    /**
     * Returns this frame for another player.
     *
     * @param newYou the player
     * @return the changed frame
     */
    @Rule("109.5")
    public Frame by(PlayerId newYou) {
        return new Frame(source, newYou, targets, event, x, memory);
    }

    /**
     * Returns this frame with something else to remember.
     *
     * @param newMemory what to remember
     * @return the changed frame
     */
    public Frame with(Memory newMemory) {
        return new Frame(source, you, targets, event, x, newMemory);
    }

    /**
     * Returns the same words about one of several objects or players.
     *
     * @param subject the object or player
     * @return the frame
     */
    @Rule("608.2f")
    public Frame about(Subject subject) {
        return with(memory.with(Memory.CURRENT, Optional.of(subject)));
    }
}
