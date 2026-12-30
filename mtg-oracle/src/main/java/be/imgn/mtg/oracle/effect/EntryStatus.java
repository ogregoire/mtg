package be.imgn.mtg.oracle.effect;

import be.imgn.mtg.annotations.Rule;

/** Whether a permanent enters tapped. */
@Rule("110.5b")
public enum EntryStatus {
    /** It enters untapped. */
    UNTAPPED,
    /** It enters tapped. */
    TAPPED
}
