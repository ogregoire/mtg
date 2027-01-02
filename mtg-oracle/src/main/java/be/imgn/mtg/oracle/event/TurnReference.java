package be.imgn.mtg.oracle.event;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Selection;

/** A turn that a card names by when it is. */
@Rule({"500.7", "724.1"})
public sealed interface TurnReference {
    /** "This one": the turn during which the words are followed. */
    @Rule("500.7")
    record ThisTurn() implements TurnReference {}

    /**
     * The next turn of a player, as in "that player's next turn" and "their next turn": the next turn that the player
     * actually takes, after the words are followed. Of several players, it is the next turn of each.
     *
     * @param player whose turn
     */
    @Rule({"724.1", "724.1b"})
    record NextTurnOf(Selection.OfPlayers player) implements TurnReference {
        public NextTurnOf {
            requireNonNull(player, "player");
        }
    }
}
