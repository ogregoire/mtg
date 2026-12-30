package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;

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
     */
    @Rule({"401.1", "401.4"})
    record OnTop(PlayerZone.Library zone) implements Destination {
        public OnTop {
            requireNonNull(zone, "zone");
        }
    }

    /**
     * On the bottom of a library.
     *
     * @param zone the library
     */
    @Rule({"401.1", "401.4"})
    record OnBottom(PlayerZone.Library zone) implements Destination {
        public OnBottom {
            requireNonNull(zone, "zone");
        }
    }

    /** The exile zone, which all players share. */
    @Rule("406.1")
    record Exile() implements Destination {}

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
