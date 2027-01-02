package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.value.CoinSide;
import java.util.Optional;

/**
 * A coin that a player flipped.
 *
 * @param player who flipped it
 * @param side the side that came up
 * @param call the side that the player called, unless the effect cares only about the side that comes up
 */
@Rule({"705.1", "705.2"})
public record Coin(PlayerId player, CoinSide side, Optional<CoinSide> call) {
    public Coin {
        requireNonNull(player, "player");
        requireNonNull(side, "side");
        requireNonNull(call, "call");
    }

    /**
     * Returns whether the player won the flip.
     *
     * @return whether the call matches the result, or empty if no player wins or loses this flip
     */
    @Rule("705.2")
    public Optional<Boolean> won() {
        return call.map(side::equals);
    }
}
