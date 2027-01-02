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

/** Flips coins. The coins of one effect lie here until the effect has its results. */
@GameScoped
final class Coins {
    private final GameState state;
    private final Asker asker;
    private final List<Toss> tossed = new ArrayList<>();

    @Inject
    Coins(GameState state, Asker asker) {
        this.state = state;
        this.asker = asker;
    }

    /** Flips one coin. The player calls a side before the flip, if the flip is one that a player wins or loses. */
    @Rule({"705.1", "705.2"})
    void flip(PlayerId player, boolean called) {
        var sides = List.of(CoinSide.values());
        Optional<CoinSide> call =
                called ? Optional.of(asker.chooseOne(player, Question.COIN_CALL, sides)) : Optional.empty();
        tossed.add(new Toss.One(new Coin(player, sides.get(state.random(sides.size())), call)));
    }

    /** Adds coins that were flipped instead of one coin, and that are its result. */
    @Rule("614.6")
    void add(List<Toss> coins) {
        tossed.addAll(coins);
    }

    /** Returns how many coins lie here, so that an effect can take the ones that it adds after this. */
    int count() {
        return tossed.size();
    }

    /** Returns the coins that were added after the first ones, and takes them away. */
    List<Toss> takeAfter(int first) {
        var added = tossed.subList(Math.min(first, tossed.size()), tossed.size());
        var taken = List.copyOf(added);
        added.clear();
        return taken;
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
