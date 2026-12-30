package be.imgn.mtg.engine.query;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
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
 */
@Rule({"109.5", "113.7"})
public record Frame(ObjectId source, PlayerId you, List<List<Subject>> targets, Optional<GameEvent> event, int x) {
    public Frame {
        requireNonNull(source, "source");
        requireNonNull(you, "you");
        targets = targets.stream().map(List::copyOf).toList();
        requireNonNull(event, "event");
    }

    /**
     * Returns the frame of a static ability.
     *
     * @param source the object that has the ability
     * @return the frame
     */
    @Rule("109.5")
    public static Frame of(ObjectView source) {
        return new Frame(source.id(), source.controller(), List.of(), Optional.empty(), 0);
    }

    /**
     * Returns this frame for an event.
     *
     * @param newEvent the event
     * @return the changed frame
     */
    public Frame during(GameEvent newEvent) {
        return new Frame(source, you, targets, Optional.of(newEvent), x);
    }
}
