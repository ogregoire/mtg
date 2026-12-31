package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Selection;

/** What a card says about how an object enters the battlefield, beyond what the rules say by themselves. */
@Rule({"110.2a", "110.5b"})
public sealed interface Entering {
    /** It enters tapped. */
    @Rule("110.5b")
    record Tapped() implements Entering {}

    /**
     * It enters under the control of a player who is not the one who puts it onto the battlefield.
     *
     * @param player the player
     */
    @Rule("110.2a")
    record UnderControlOf(Selection.OfPlayers player) implements Entering {
        public UnderControlOf {
            requireNonNull(player, "player");
        }
    }
}
