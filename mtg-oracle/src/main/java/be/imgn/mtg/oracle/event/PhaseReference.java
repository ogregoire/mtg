package be.imgn.mtg.oracle.event;

import be.imgn.mtg.annotations.Rule;

/** A phase that a card names by when it is, not by what it is. */
@Rule("500.8")
public enum PhaseReference {
    /** "This main phase": the main phase during which the words are followed. */
    @Rule("505.1")
    THIS_MAIN_PHASE
}
