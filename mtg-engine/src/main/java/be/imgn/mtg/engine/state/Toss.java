package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.List;

/** Coins that were flipped for one effect, before the player has ignored the ones that an effect says to ignore. */
@Rule({"614.6", "705.3"})
public sealed interface Toss {
    /**
     * One coin.
     *
     * @param coin the coin
     */
    record One(Coin coin) implements Toss {
        public One {
            requireNonNull(coin, "coin");
        }
    }

    /**
     * Coins of which a player ignores some, once all the coins of the effect are flipped.
     *
     * @param player who chooses the coins to ignore
     * @param among the coins, some of which may be the result of ignoring others
     * @param ignored how many of them the player ignores
     */
    record Ignoring(PlayerId player, List<Toss> among, int ignored) implements Toss {
        public Ignoring {
            requireNonNull(player, "player");
            among = List.copyOf(among);
        }
    }
}
