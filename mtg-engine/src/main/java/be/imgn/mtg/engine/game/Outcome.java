package be.imgn.mtg.engine.game;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.PlayerId;

/** How a game ended. */
@Rule("104.1")
public sealed interface Outcome {
    /**
     * A player won.
     *
     * @param player the winner
     */
    @Rule("104.2a")
    record Won(PlayerId player) implements Outcome {
        public Won {
            requireNonNull(player, "player");
        }
    }

    /** All remaining players lost at the same time. */
    @Rule("104.4a")
    record Draw() implements Outcome {}
}
