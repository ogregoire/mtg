package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Coin;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Toss;
import be.imgn.mtg.oracle.value.CoinSide;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Flips coins. The coins of one effect lie in the state of the game until the effect has its results, so that a return
 * to an earlier state takes them back.
 */
@GameScoped
final class Coins {
    private final GameState state;
    private final Asker asker;

    @Inject
    Coins(GameState state, Asker asker) {
        this.state = state;
        this.asker = asker;
    }

    /** Flips one coin. The player calls a side before the flip, if the flip is one that a player wins or loses. */
    @Rule({"705.1", "705.2"})
    void flip(PlayerId player, boolean called) {
        Optional<CoinSide> call = called
                ? Optional.of(asker.chooseOne(player, Question.COIN_CALL, List.of(CoinSide.values())))
                : Optional.empty();
        state.toss(List.of(new Toss.One(new Coin(player, state.flip(), call))));
    }

    /** Adds coins that were flipped instead of one coin, and that are its result. */
    @Rule("614.6")
    void add(List<Toss> coins) {
        state.toss(coins);
    }

    /** Returns how many coins lie here, so that an effect can take the ones that it adds after this. */
    int count() {
        return state.tossedCount();
    }

    /** Returns the coins that were added after the first ones, and takes them away. */
    List<Toss> takeAfter(int first) {
        return state.takeTossedAfter(first);
    }

    /**
     * Returns the coins that count. Each player who must ignore coins chooses which, and knows the result of every coin
     * of the effect by then.
     */
    @Rule({"614.6", "705.3"})
    List<Coin> results(List<Toss> coins) {
        var results = new ArrayList<Coin>();
        for (var toss : coins) {
            switch (toss) {
                case Toss.One one -> results.add(one.coin());
                case Toss.Ignoring ignoring -> {
                    var among = new ArrayList<>(results(ignoring.among()));
                    var count = Math.min(ignoring.ignored(), among.size());
                    List.copyOf(asker.choose(ignoring.player(), Question.IGNORED_COINS, count, count, among))
                            .forEach(among::remove);
                    results.addAll(among);
                }
            }
        }
        return results;
    }
}
