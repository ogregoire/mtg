package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.PlayerZone;
import java.util.List;

/**
 * Where an effect moves an object to. The players are the ones that the text names: a card that would go to the hand,
 * the graveyard or the library of another player goes to the one of its owner.
 */
@Rule({"400.1", "400.3"})
public sealed interface Destination
        permits PlayerZone.Hand,
                PlayerZone.Graveyard,
                Destination.OnTop,
                Destination.OnBottom,
                Destination.Exile,
                Destination.Battlefield {
    /**
     * On top of a library.
     *
     * @param zone the library
     * @param order the order of several cards, as in "in any order" and "in a random order"
     */
    @Rule({"401.1", "401.4"})
    record OnTop(PlayerZone.Library zone, LibraryOrder order) implements Destination {
        public OnTop {
            requireNonNull(zone, "zone");
            requireNonNull(order, "order");
        }

        /**
         * Creates the destination for cards in any order.
         *
         * @param zone the library
         */
        public OnTop(PlayerZone.Library zone) {
            this(zone, LibraryOrder.ANY);
        }
    }

    /**
     * On the bottom of a library.
     *
     * @param zone the library
     * @param order the order of several cards, as in "in any order" and "in a random order"
     */
    @Rule({"401.1", "401.4"})
    record OnBottom(PlayerZone.Library zone, LibraryOrder order) implements Destination {
        public OnBottom {
            requireNonNull(zone, "zone");
            requireNonNull(order, "order");
        }

        /**
         * Creates the destination for cards in any order.
         *
         * @param zone the library
         */
        public OnBottom(PlayerZone.Library zone) {
            this(zone, LibraryOrder.ANY);
        }
    }

    /**
     * The exile zone, which all players share. Unless the card says otherwise, the object is exiled face up.
     *
     * @param exiling what the card says about how it is exiled
     */
    @Rule({"406.1", "406.3"})
    record Exile(List<Exiling> exiling) implements Destination {
        public Exile {
            exiling = List.copyOf(exiling);
        }

        /** Creates the exile zone for an object that is exiled as the rules say. */
        public Exile() {
            this(List.of());
        }
    }

    /**
     * The battlefield. Unless the card says otherwise, the object enters untapped and under the control of the player
     * who puts it there.
     *
     * @param entering what the card says about how it enters
     */
    @Rule({"110.2a", "110.5b"})
    record Battlefield(List<Entering> entering) implements Destination {
        public Battlefield {
            entering = List.copyOf(entering);
        }

        /** Creates the battlefield for an object that enters as the rules say. */
        public Battlefield() {
            this(List.of());
        }
    }
}
