package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.sorcery;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Chance;
import be.imgn.mtg.engine.state.Coin;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.CoinSide;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Coins that players call, win, lose and ignore. */
class CoinsTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.OfPlayers YOU = new Selection.You();
    private static final int RUNS = 24;

    /** "If you would flip a coin, instead flip two coins and ignore one." */
    private static Ability thumb() {
        return new Ability.Static(
                new Condition.Always(),
                List.of(new Continuous.Replace(
                        new EventPattern.CoinFlip(YOU),
                        new Replacement.DoInstead(List.of(
                                new Effect.FlipCoins(YOU, Amount.of(2)), new Effect.IgnoreCoins(YOU, Amount.of(1)))),
                        Uses.ALWAYS)));
    }

    /** "Flip a coin. If you lose the flip, you lose 1 life." with "you gain 1 life" for each flip that is won. */
    private static Effect[] flip() {
        return new Effect[] {
            new Effect.FlipCoins(YOU),
            new Effect.If(new Condition.LostFlip(YOU), List.of(new Effect.LoseLife(YOU, Amount.of(1))), List.of()),
            new Effect.GainLife(YOU, new Amount.FlipsWon(YOU))
        };
    }

    /** Returns a game in which the coins fall differently for each number. */
    private static Scenario scenario(int run) {
        var scenario = new Scenario();
        for (var i = 0; i < run; i++) {
            scenario.state().random(2);
        }
        return scenario;
    }

    private static List<GameEvent.CoinFlip> flips(Scenario scenario) {
        return scenario.state().history().stream()
                .flatMap(past -> past.event() instanceof GameEvent.CoinFlip flip ? Stream.of(flip) : Stream.empty())
                .toList();
    }

    private static long count(Scenario scenario, Question question) {
        return scenario.asked().stream().filter(question::equals).count();
    }

    /** Ignores a coin that was lost if there is one, and remembers the coins that there were to choose from. */
    private static void keepWins(Scenario scenario, List<List<Coin>> seen) {
        scenario.answer(Question.IGNORED_COINS, choice -> {
            var coins = choice.options().stream().map(Coin.class::cast).toList();
            seen.add(coins);
            return List.of(coins.stream()
                    .filter(coin -> !coin.won().orElseThrow())
                    .findFirst()
                    .orElse(coins.getFirst()));
        });
    }

    @Test
    @Rule({"705.1", "734.1"})
    void theChanceOfTheGameDecidesHowEachCoinLandsAlsoAfterAReturnToAnEarlierState() {
        var sides = List.of(CoinSide.TAILS, CoinSide.TAILS, CoinSide.HEADS);
        Chance fixed = new Chance() {
            @Override
            public int number(int use, int bound) {
                return 0;
            }

            @Override
            public CoinSide coin(int flip, int use) {
                return sides.get(flip - 1);
            }
        };
        var scenario = new Scenario(List.of(ALICE, BOB), fixed);
        var state = scenario.state();
        assertThat(state.flip()).isEqualTo(CoinSide.TAILS);
        var snapshot = state.snapshot();
        assertThat(List.of(state.flip(), state.flip())).containsExactly(CoinSide.TAILS, CoinSide.HEADS);
        assertThat(state.coinFlips()).isEqualTo(3);
        snapshot.restore();
        assertThat(state.coinFlips()).isEqualTo(1);

        scenario.answer(Question.COIN_CALL, CoinSide.TAILS);
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(flip())));
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(flip())));
        assertThat(flips(scenario))
                .extracting(GameEvent.CoinFlip::side)
                .containsExactly(CoinSide.TAILS, CoinSide.HEADS);
        assertThat(scenario.life(ALICE)).isEqualTo(20 + 1 - 1);
    }

    @Test
    @Rule("705.2")
    void thePlayerWhoFlipsCallsASideAndWinsOrLoses() {
        var lives = new LinkedHashSet<Integer>();
        for (var run = 0; run < RUNS; run++) {
            var scenario = scenario(run);
            scenario.answer(Question.COIN_CALL, CoinSide.TAILS);
            scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(flip())));

            var flip = flips(scenario).getLast();
            assertThat(flips(scenario)).hasSize(1);
            assertThat(flip.won()).contains(flip.side() == CoinSide.TAILS);
            assertThat(scenario.life(ALICE)).isEqualTo(flip.side() == CoinSide.TAILS ? 21 : 19);
            assertThat(scenario.life(BOB)).isEqualTo(20);
            lives.add(scenario.life(ALICE));
        }
        assertThat(lives).containsExactlyInAnyOrder(19, 21);
    }

    @Test
    @Rule({"614.6", "705.3"})
    void twoCoinsAreFlippedInsteadOfOneAndOneIsIgnored() {
        var lives = new LinkedHashSet<Integer>();
        for (var run = 0; run < RUNS; run++) {
            var scenario = scenario(run);
            scenario.permanent(ALICE, artifact(thumb()));
            var seen = new ArrayList<List<Coin>>();
            keepWins(scenario, seen);
            scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(flip())));

            assertThat(count(scenario, Question.COIN_CALL)).isEqualTo(2);
            assertThat(seen).hasSize(1);
            assertThat(seen.getFirst()).hasSize(2);
            // The ignored coin has no result: only one flip happened, and it is lost only if both coins were.
            assertThat(flips(scenario)).hasSize(1);
            var bothLost = seen.getFirst().stream().noneMatch(coin -> coin.won().orElseThrow());
            assertThat(flips(scenario).getFirst().won()).contains(!bothLost);
            assertThat(scenario.life(ALICE)).isEqualTo(bothLost ? 19 : 21);
            lives.add(scenario.life(ALICE));
        }
        assertThat(lives).containsExactlyInAnyOrder(19, 21);
    }

    @Test
    @Rule({"614.5", "616.1", "705.3"})
    void twoSuchEffectsFlipFourCoinsAndIgnoreThree() {
        var scenario = new Scenario();
        scenario.permanent(ALICE, artifact(thumb()));
        scenario.permanent(ALICE, artifact(thumb()));
        var seen = new ArrayList<List<Coin>>();
        keepWins(scenario, seen);
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(flip())));

        assertThat(count(scenario, Question.COIN_CALL)).isEqualTo(4);
        assertThat(seen).hasSize(3);
        assertThat(flips(scenario)).hasSize(1);
    }

    @Test
    @Rule({"614.1", "705.3"})
    void onlyTheCoinsOfThatPlayerAreReplaced() {
        var scenario = new Scenario();
        scenario.permanent(BOB, artifact(thumb()));
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(flip())));

        assertThat(count(scenario, Question.COIN_CALL)).isEqualTo(1);
        assertThat(scenario.asked()).doesNotContain(Question.IGNORED_COINS);
    }

    /** "You and target opponent each flip a coin" cares only about heads and tails, so nobody calls. */
    @Test
    @Rule({"705.2", "705.3"})
    void aCoinThatNobodyCallsIsReplacedTooAndAllCoinsAreKnownBeforeOneIsIgnored() {
        var scenario = new Scenario();
        scenario.permanent(ALICE, artifact(thumb()));
        var seen = new ArrayList<List<Coin>>();
        scenario.answer(Question.IGNORED_COINS, choice -> {
            seen.add(choice.options().stream().map(Coin.class::cast).toList());
            return List.of(choice.options().getFirst());
        });
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        sorcery(
                                new Effect.FlipCoins(new Selection.EachPlayer(PlayerGroup.ALL)),
                                new Effect.LoseLife(new Selection.WhoFlipped(CoinSide.TAILS), Amount.of(1)))));

        assertThat(scenario.asked()).doesNotContain(Question.COIN_CALL);
        assertThat(seen).hasSize(1);
        assertThat(seen.getFirst()).hasSize(2).allMatch(coin -> coin.player().equals(ALICE));
        var flips = flips(scenario);
        assertThat(flips).hasSize(2).allMatch(flip -> flip.won().isEmpty());
        assertThat(flips.getFirst().side()).isEqualTo(seen.getFirst().getLast().side());
        for (var flip : flips) {
            assertThat(scenario.life(flip.player())).isEqualTo(flip.side() == CoinSide.TAILS ? 19 : 20);
        }
    }

    /** "Flip a coin until you lose a flip or choose to stop flipping. If you lose a flip, this has no effect." */
    private static Effect[] gambit() {
        return new Effect[] {
            new Effect.Repeat(
                    List.of(new Effect.FlipCoins(YOU)),
                    new Condition.AnyOf(List.of(new Condition.LostFlip(YOU), new Condition.ChoosesToStop(YOU)))),
            new Effect.If(new Condition.LostFlip(YOU), List.of(new Effect.HasNoEffect()), List.of()),
            new Effect.If(
                    new Condition.Compare(new Amount.FlipsWon(YOU), Comparison.AT_LEAST, Amount.of(1)),
                    List.of(new Effect.GainLife(YOU, Amount.of(1))),
                    List.of()),
            new Effect.If(
                    new Condition.Compare(new Amount.FlipsWon(YOU), Comparison.AT_LEAST, Amount.of(2)),
                    List.of(new Effect.GainLife(YOU, Amount.of(10))),
                    List.of())
        };
    }

    @Test
    @Rule({"608.2c", "608.2d", "705.2"})
    void flipsGoOnUntilOneIsLostOrThePlayerStops() {
        var lives = new LinkedHashSet<Integer>();
        for (var run = 0; run < RUNS; run++) {
            var scenario = scenario(run);
            var calls = new ArrayList<CoinSide>();
            scenario.answer(Question.COIN_CALL, _ -> {
                calls.add(CoinSide.HEADS);
                if (calls.size() == 2) {
                    scenario.agree(Question.STOP);
                }
                return List.of(CoinSide.HEADS);
            });
            scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(gambit())));

            var flips = flips(scenario);
            var lost = flips.stream().anyMatch(flip -> !flip.won().orElseThrow());
            // The player is asked after each flip that is won, and never after one that is lost.
            assertThat(count(scenario, Question.STOP)).isEqualTo(lost ? flips.size() - 1 : flips.size());
            if (lost) {
                assertThat(flips.getLast().won()).contains(false);
                assertThat(scenario.life(ALICE)).isEqualTo(20);
            } else {
                assertThat(flips).hasSize(2);
                assertThat(scenario.life(ALICE)).isEqualTo(31);
            }
            lives.add(scenario.life(ALICE));
        }
        assertThat(lives).containsExactlyInAnyOrder(20, 31);
    }

    @Test
    @Rule("608.2d")
    void aPlayerWhoStopsAfterOneFlipThatIsWonHasWonOne() {
        var lives = new LinkedHashSet<Integer>();
        for (var run = 0; run < RUNS; run++) {
            var scenario = scenario(run);
            scenario.agree(Question.STOP);
            scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(gambit())));

            assertThat(flips(scenario)).hasSize(1);
            assertThat(scenario.life(ALICE))
                    .isEqualTo(flips(scenario).getFirst().won().orElseThrow() ? 21 : 20);
            lives.add(scenario.life(ALICE));
        }
        assertThat(lives).containsExactlyInAnyOrder(20, 21);
    }

    @Test
    @Rule("705.3")
    void coinsAreOnlyIgnoredInsteadOfAFlip() {
        var scenario = new Scenario();
        var card = scenario.hand(
                ALICE, sorcery(new Effect.FlipCoins(YOU, Amount.of(2)), new Effect.IgnoreCoins(YOU, Amount.of(1))));

        assertThatThrownBy(() -> scenario.resolve(ALICE, card)).isInstanceOf(UnsupportedElementException.class);
    }
}
