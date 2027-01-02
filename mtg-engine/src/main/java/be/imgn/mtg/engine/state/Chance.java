package be.imgn.mtg.engine.state;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.value.CoinSide;
import java.util.SplittableRandom;

/**
 * Decides everything random in a game: the order of a shuffled library, what is chosen at random, and how coins land.
 * It keeps nothing of a game: a result depends only on which use it is, so that a game that returns to an earlier state
 * gets the same results again.
 */
@FunctionalInterface
public interface Chance {
    /**
     * Returns a random number.
     *
     * @param use which random result of the game this is, from 1
     * @param bound the number of possible results
     * @return a number from 0 up to, but not including, the bound
     */
    int number(int use, int bound);

    /**
     * Returns the side that a flipped coin shows.
     *
     * @param flip which flip of the game this is, from 1
     * @param use which random result of the game this is, from 1
     * @return the side
     */
    @Rule("705.1")
    default CoinSide coin(int flip, int use) {
        var sides = CoinSide.values();
        return sides[number(use, sides.length)];
    }

    /**
     * Returns results that a seed decides: the same seed always gives the same results.
     *
     * @param seed the seed
     * @return the results
     */
    static Chance seeded(long seed) {
        return (use, bound) -> new SplittableRandom(seed ^ new SplittableRandom(use).nextLong()).nextInt(bound);
    }
}
