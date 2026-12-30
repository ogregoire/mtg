package be.imgn.mtg.engine.state;

import static be.imgn.gaia.core.collect.Maps.mapCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What was chosen when a spell or ability was put on the stack. A permanent keeps what was chosen for its spell.
 *
 * @param modes the chosen modes
 * @param x the value of X, or 0
 * @param event the event that triggered the ability, if any
 * @param moved the objects that paying the costs moved to a public zone, with the objects that they became
 * @param memory what else it refers to
 */
@Rule({"601.2b", "603.3d", "400.7d", "400.7j"})
public record Announcement(
        List<ChosenMode> modes, int x, Optional<GameEvent> event, Map<ObjectId, ObjectId> moved, Memory memory) {
    /** For objects that were not put on the stack. */
    public static final Announcement NONE = new Announcement(List.of(), 0, Optional.empty(), Map.of(), Memory.NONE);

    public Announcement {
        modes = List.copyOf(modes);
        requireNonNull(event, "event");
        moved = mapCopy(moved);
        requireNonNull(memory, "memory");
    }

    /**
     * Returns the announcement of a triggered ability.
     *
     * @param frame what the ability refers to
     * @return the announcement, without choices
     */
    @Rule("603.3")
    public static Announcement of(Frame frame) {
        return new Announcement(List.of(), frame.x(), frame.event(), Map.of(), frame.memory());
    }

    /**
     * Returns this announcement with another value of X.
     *
     * @param newX the value
     * @return the changed announcement
     */
    @Rule("107.3a")
    public Announcement withX(int newX) {
        return new Announcement(modes, newX, event, moved, memory);
    }

    /**
     * Returns this announcement with other modes and targets.
     *
     * @param newModes the modes
     * @return the changed announcement
     */
    public Announcement withModes(List<ChosenMode> newModes) {
        return new Announcement(newModes, x, event, moved, memory);
    }

    /**
     * Returns this announcement after costs were paid.
     *
     * @param newMoved the objects that this moved to a public zone, with the objects that they became
     * @return the changed announcement
     */
    @Rule("400.7j")
    public Announcement withMoved(Map<ObjectId, ObjectId> newMoved) {
        return new Announcement(modes, x, event, newMoved, memory);
    }

    /**
     * Returns the announcement with something else to remember.
     *
     * @param newMemory what to remember
     * @return the changed announcement
     */
    public Announcement with(Memory newMemory) {
        return new Announcement(modes, x, event, moved, newMemory);
    }
}
