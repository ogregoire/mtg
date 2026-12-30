package be.imgn.mtg.oracle.event;

import be.imgn.mtg.annotations.Rule;

/** Kinds of damage. */
@Rule("120.2")
public enum DamageKind {
    /** Any damage. */
    ANY,
    /** Combat damage. */
    COMBAT,
    /** Damage that is not combat damage. */
    NONCOMBAT
}
