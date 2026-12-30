package be.imgn.mtg.oracle.select;

import be.imgn.mtg.annotations.Rule;

/** Where objects are: a zone, whichever player it belongs to, or the zone of a player. */
@Rule({"400.1", "109.2a"})
public sealed interface Location extends Place permits Zone, PlayerZone {
    /**
     * Returns which zone this is.
     *
     * @return the zone
     */
    Zone zone();

    @Override
    default boolean includes(Zone zone) {
        return zone() == zone;
    }
}
