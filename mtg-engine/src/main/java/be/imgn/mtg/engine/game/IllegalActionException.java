package be.imgn.mtg.engine.game;

import be.imgn.mtg.annotations.Rule;

/** A player did something that the rules do not allow. The game is as it was before. */
@Rule("734.1")
public final class IllegalActionException extends RuntimeException {
    private static final long serialVersionUID = 1;

    /**
     * Creates the exception.
     *
     * @param message what is not allowed, and why
     */
    public IllegalActionException(String message) {
        super(message);
    }
}
