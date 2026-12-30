package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.List;
import java.util.Optional;

/**
 * What a spell or ability refers to besides its targets and its event.
 *
 * @param earlier for a delayed triggered ability, the event of the ability that created it, if any
 * @param found what the last search found
 */
@Rule({"603.7c", "701.23a"})
public record Memory(Optional<GameEvent> earlier, List<ObjectId> found) {
    /** Nothing to remember. */
    public static final Memory NONE = new Memory(Optional.empty(), List.of());

    public Memory {
        requireNonNull(earlier, "earlier");
        found = List.copyOf(found);
    }
}
