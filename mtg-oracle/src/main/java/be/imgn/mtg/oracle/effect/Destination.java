package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;

/** Where an effect moves an object to. */
@Rule("400.1")
public sealed interface Destination {
    /**
     * The hand, the graveyard or the exile zone, or a similar zone.
     *
     * @param zone the zone
     */
    @Rule("400.3")
    record OwnersZone(Zone zone) implements Destination {
        public OwnersZone {
            requireNonNull(zone, "zone");
        }
    }

    /** A position in the library of the owner. */
    @Rule("401.1")
    enum Library implements Destination {
        /** On top. */
        @Rule("401.4")
        TOP,
        /** On the bottom. */
        @Rule("401.4")
        BOTTOM
    }

    /**
     * The battlefield.
     *
     * @param controller under whose control
     * @param status its status
     */
    @Rule("110.2")
    record Battlefield(Selection.OfPlayers controller, EntryStatus status) implements Destination {
        public Battlefield {
            requireNonNull(controller, "controller");
            requireNonNull(status, "status");
        }
    }
}
