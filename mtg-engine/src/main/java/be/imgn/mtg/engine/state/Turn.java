package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.TurnPart;
import java.util.Arrays;
import java.util.List;

/**
 * A moment in the game.
 *
 * @param number the number of the turn, from 1, or 0 before the first turn
 * @param activePlayer whose turn it is
 * @param part the current step or phase
 * @param coming the phases of this turn that come after the current one
 */
@Rule({"102.1", "500.1", "500.8"})
public record Turn(int number, PlayerId activePlayer, TurnPart part, List<Phase> coming) {
    public Turn {
        requireNonNull(activePlayer, "activePlayer");
        requireNonNull(part, "part");
        coming = List.copyOf(coming);
    }

    /**
     * Creates a moment in a turn without extra phases.
     *
     * @param number the number of the turn
     * @param activePlayer whose turn it is
     * @param part the current step or phase
     */
    public Turn(int number, PlayerId activePlayer, TurnPart part) {
        this(number, activePlayer, part, after(part.phase()));
    }

    private static List<Phase> after(Phase phase) {
        return Arrays.stream(Phase.values())
                .filter(later -> later.compareTo(phase) > 0)
                .toList();
    }

    /**
     * Returns this turn in another part, with the same phases to come.
     *
     * @param newPart the step or phase
     * @return the changed moment
     */
    public Turn in(TurnPart newPart) {
        return new Turn(number, activePlayer, newPart, coming);
    }

    /**
     * Returns this turn with other phases to come.
     *
     * @param newComing the phases
     * @return the changed moment
     */
    @Rule("500.8")
    public Turn before(List<Phase> newComing) {
        return new Turn(number, activePlayer, part, newComing);
    }
}
