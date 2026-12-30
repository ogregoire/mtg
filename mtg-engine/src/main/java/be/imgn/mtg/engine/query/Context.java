package be.imgn.mtg.engine.query;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.Subject;

/**
 * Everything needed to find out what a phrase refers to.
 *
 * @param queries answers questions about nested phrases
 * @param board the objects
 * @param frame what the words of the spell or ability refer to
 * @param choices makes choices
 */
public record Context(Queries queries, Board board, Frame frame, Choices choices) {
    public Context {
        requireNonNull(queries, "queries");
        requireNonNull(board, "board");
        requireNonNull(frame, "frame");
        requireNonNull(choices, "choices");
    }

    /**
     * Returns the event that the spell or ability refers to.
     *
     * @return the event
     * @throws IllegalStateException if no event caused it
     */
    public GameEvent event() {
        return frame.event().orElseThrow(() -> new IllegalStateException("no event caused this"));
    }

    /**
     * Returns the same context about one of several objects or players.
     *
     * @param subject the object or player
     * @return the context
     */
    @Rule("608.2f")
    public Context about(Subject subject) {
        return new Context(queries, board, frame.about(subject), choices);
    }
}
