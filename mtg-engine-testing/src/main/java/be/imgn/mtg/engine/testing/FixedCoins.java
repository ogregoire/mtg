package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.Chance;
import be.imgn.mtg.oracle.value.CoinSide;
import java.util.List;
import java.util.Locale;

/**
 * What is random in the game of a test: the coins land as the test says, in that order, and the rest follows a seed. A
 * test that says nothing about coins gets coins that follow the seed too.
 */
final class FixedCoins implements Chance {
    private static final Chance SEEDED = Chance.seeded(1);

    private final List<CoinSide> sides;

    FixedCoins(List<String> sides) {
        this.sides = sides.stream().map(FixedCoins::side).toList();
    }

    private static CoinSide side(String word) {
        return List.of(CoinSide.values()).stream()
                .filter(side -> Labels.word(side).equals(word.toLowerCase(Locale.ROOT)))
                .findFirst()
                .orElseThrow(
                        () -> new AssertionError("\"%s\" is not a side of a coin: heads or tails".formatted(word)));
    }

    @Override
    public int number(int use, int bound) {
        return SEEDED.number(use, bound);
    }

    @Rule("705.1")
    @Override
    public CoinSide coin(int flip, int use) {
        if (sides.isEmpty()) {
            return SEEDED.coin(flip, use);
        }
        if (flip > sides.size()) {
            throw new AssertionError("The test says how %d coins land, with coins(...), and this is flip %d"
                    .formatted(sides.size(), flip));
        }
        return sides.get(flip - 1);
    }

    /** Fails if the test said how more coins land than were flipped. */
    void checkAllFlipped(int flips) {
        if (flips < sides.size()) {
            throw new AssertionError("The test says how %d coins land, with coins(...), but only %d were flipped"
                    .formatted(sides.size(), flips));
        }
    }
}
