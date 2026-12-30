package be.imgn.mtg.oracle.select;

import be.imgn.mtg.annotations.Rule;

/** The part that something has in an event. */
@Rule("603.2")
public enum EventRole {
    /** What the event happens to. */
    SUBJECT,
    /** What causes the event, such as the source of damage. */
    SOURCE,
    /** The creature that blocks or is blocked by the object with the ability. */
    @Rule({"509.3b", "509.3d"})
    OPPONENT
}
