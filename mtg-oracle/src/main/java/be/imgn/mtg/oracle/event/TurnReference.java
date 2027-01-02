package be.imgn.mtg.oracle.event;

import be.imgn.mtg.annotations.Rule;

/** A turn that a card names by when it is. */
@Rule({"500.7", "724.1"})
public enum TurnReference {
    /** "This one": the turn during which the words are followed. */
    THIS_TURN,
    /**
     * "That player's next turn", or "their next turn": the next turn that each player of whom it is said actually
     * takes, after the words are followed.
     */
    @Rule({"724.1", "724.1b"})
    THEIR_NEXT_TURN
}
