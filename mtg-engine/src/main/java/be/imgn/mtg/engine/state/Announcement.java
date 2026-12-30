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
 */
@Rule({"601.2b", "603.3d", "400.7d", "400.7j"})
public record Announcement(List<ChosenMode> modes, int x, Optional<GameEvent> event, Map<ObjectId, ObjectId> moved) {
    /** For objects that were not put on the stack. */
    public static final Announcement NONE = new Announcement(List.of(), 0, Optional.empty(), Map.of());

    public Announcement {
        modes = List.copyOf(modes);
        requireNonNull(event, "event");
        moved = mapCopy(moved);
    }

    /**
     * Returns the announcement of an ability that an event triggered.
     *
     * @param event the event, if any
     * @return the announcement, without any choices
     */
    @Rule("603.3")
    public static Announcement of(Optional<GameEvent> event) {
        return new Announcement(List.of(), 0, event, Map.of());
    }

    /**
     * Returns this announcement with another value of X.
     *
     * @param newX the value
     * @return the changed announcement
     */
    @Rule("107.3a")
    public Announcement withX(int newX) {
        return new Announcement(modes, newX, event, moved);
    }

    /**
     * Returns this announcement with other modes and targets.
     *
     * @param newModes the modes
     * @return the changed announcement
     */
    public Announcement withModes(List<ChosenMode> newModes) {
        return new Announcement(newModes, x, event, moved);
    }

    /**
     * Returns this announcement after costs were paid.
     *
     * @param newMoved the objects that this moved to a public zone, with the objects that they became
     * @return the changed announcement
     */
    @Rule("400.7j")
    public Announcement withMoved(Map<ObjectId, ObjectId> newMoved) {
        return new Announcement(modes, x, event, newMoved);
    }
}
