package be.imgn.mtg.oracle.event;

import be.imgn.mtg.annotations.Rule;

/** A turn that a card names by when it is. */
@Rule("500.7")
public enum TurnReference {
    /** "This one": the turn during which the words are followed. */
    THIS_TURN
}
