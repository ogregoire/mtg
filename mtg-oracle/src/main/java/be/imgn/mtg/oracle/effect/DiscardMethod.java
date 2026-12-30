package be.imgn.mtg.oracle.effect;

import be.imgn.mtg.annotations.Rule;

/** Who or what decides which cards are discarded. */
@Rule("701.9b")
public enum DiscardMethod {
    /** The player who discards. */
    CHOICE,
    /** Chance. */
    RANDOM
}
