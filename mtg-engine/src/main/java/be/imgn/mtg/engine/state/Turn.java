package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.TurnPart;

/**
 * A moment in the course of the game.
 *
 * @param number the number of the turn, from 1
 * @param activePlayer whose turn it is
 * @param part the current step or phase
 */
@Rule({"102.1", "500.1"})
public record Turn(int number, PlayerId activePlayer, TurnPart part) {
    public Turn {
        requireNonNull(activePlayer, "activePlayer");
        requireNonNull(part, "part");
    }
}
