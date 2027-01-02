package be.imgn.mtg.oracle.select;

import be.imgn.mtg.annotations.Rule;

/** The part that something has in an event. */
@Rule("603.2")
public enum EventRole {
    /** The object that the event is about, such as the creature that dies. */
    OBJECT,
    /** The player that the event is about, such as the one who is dealt damage or who casts a spell. */
    PLAYER,
    /** The source of damage. */
    @Rule("120.1")
    SOURCE,
    /** The creature that blocks or is blocked by the object with the ability. */
    @Rule({"509.3b", "509.3d"})
    OTHER_CREATURE,
    /** The spell or ability that the object becomes the target of. */
    @Rule("115.1")
    SPELL_OR_ABILITY
}
