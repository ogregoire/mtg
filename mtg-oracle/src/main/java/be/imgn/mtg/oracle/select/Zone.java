package be.imgn.mtg.oracle.select;

import be.imgn.mtg.annotations.Rule;

/** The zones. */
@Rule("400.1")
public enum Zone implements Place {
    /** The libraries. */
    LIBRARY,
    /** The hands. */
    HAND,
    /** The battlefield. */
    BATTLEFIELD,
    /** The graveyards. */
    GRAVEYARD,
    /** The stack. */
    STACK,
    /** Exile. */
    EXILE,
    /** The command zone. */
    COMMAND;

    @Override
    public boolean includes(Zone zone) {
        return this == zone;
    }
}
