package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/**
 * An event and when it happened.
 *
 * @param turn the number of the turn
 * @param event the event
 */
@Rule("608.2i")
public record PastEvent(int turn, GameEvent event) {
    public PastEvent {
        requireNonNull(event, "event");
    }
}
