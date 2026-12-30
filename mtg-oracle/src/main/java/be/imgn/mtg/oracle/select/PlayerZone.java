package be.imgn.mtg.oracle.select;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Destination;

/** A zone that each player has for themselves. */
@Rule("400.1")
public sealed interface PlayerZone extends Location {
    /**
     * Returns whose zone it is.
     *
     * @return the player
     */
    Selection.OfPlayers player();

    /**
     * A hand.
     *
     * @param player whose hand
     */
    @Rule("402.1")
    record Hand(Selection.OfPlayers player) implements PlayerZone, Destination {
        public Hand {
            requireNonNull(player, "player");
        }

        @Override
        public Zone zone() {
            return Zone.HAND;
        }
    }

    /**
     * A graveyard.
     *
     * @param player whose graveyard
     */
    @Rule("404.1")
    record Graveyard(Selection.OfPlayers player) implements PlayerZone, Destination {
        public Graveyard {
            requireNonNull(player, "player");
        }

        @Override
        public Zone zone() {
            return Zone.GRAVEYARD;
        }
    }

    /**
     * A library.
     *
     * @param player whose library
     */
    @Rule("401.1")
    record Library(Selection.OfPlayers player) implements PlayerZone {
        public Library {
            requireNonNull(player, "player");
        }

        @Override
        public Zone zone() {
            return Zone.LIBRARY;
        }
    }
}
