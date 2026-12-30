package be.imgn.mtg.oracle.select;

import be.imgn.mtg.annotations.Rule;

/** Where an object comes from or goes to: a zone, the zone of a player, or anywhere. */
@Rule({"400.1", "603.6c"})
public sealed interface Place permits Location, Place.Anywhere {
    /**
     * Returns whether a zone is meant.
     *
     * @param zone the zone
     * @return true if this is the zone, or if this is anywhere
     */
    boolean includes(Zone zone);

    /** A place that does not matter, which can also be outside of the game. */
    enum Anywhere implements Place {
        /** Anywhere. */
        ANYWHERE;

        @Override
        public boolean includes(Zone zone) {
            return true;
        }
    }
}
