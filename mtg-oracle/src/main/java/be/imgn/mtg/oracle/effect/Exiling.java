package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Selection;

/** What a card says about how an object is exiled, beyond what the rules say by themselves. */
@Rule({"406.2", "406.3"})
public sealed interface Exiling {
    /**
     * It is exiled face down: it has no characteristics there, and no player can look at it unless an effect allows it.
     */
    @Rule({"406.3", "406.3a"})
    record FaceDown() implements Exiling {}

    /**
     * A player who is named exiles it, as in "that player exiles the top card of": later words can refer to the cards
     * that the player exiled.
     *
     * @param player the player
     */
    @Rule({"406.2", "701.13a"})
    record By(Selection.OfPlayers player) implements Exiling {
        public By {
            requireNonNull(player, "player");
        }
    }
}
