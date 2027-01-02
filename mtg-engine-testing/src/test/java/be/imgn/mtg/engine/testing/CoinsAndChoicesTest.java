package be.imgn.mtg.engine.testing;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.calling;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.continuing;
import static be.imgn.mtg.engine.testing.Answers.guessing;
import static be.imgn.mtg.engine.testing.Answers.ignoring;
import static be.imgn.mtg.engine.testing.Answers.naming;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.stopping;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.DRAW;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.testkit.engine.EventConditions.displayName;
import static org.junit.platform.testkit.engine.EventConditions.event;
import static org.junit.platform.testkit.engine.EventConditions.finishedSuccessfully;
import static org.junit.platform.testkit.engine.EventConditions.finishedWithFailure;
import static org.junit.platform.testkit.engine.TestExecutionResultConditions.message;

import be.imgn.mtg.annotations.Rule;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.platform.testkit.engine.EngineTestKit;

/** Coins that land as a test says, and the answers to what only some cards ask. */
class CoinsAndChoicesTest {
    private static final String GAMBIT = "Fiery Gambit";
    private static final String GIANT = "Hill Giant";
    private static final String THUMB = "Krark's Thumb";
    private static final String PENDULUM = "Liar's Pendulum";

    private final Scenario scenario = new Scenario();

    private static void assertFails(String message, ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOf(AssertionError.class).hasMessageContaining(message);
    }

    /** Alice casts Fiery Gambit on the Hill Giant of Bob. */
    private TestGame gambit(String... permanents) {
        var game = scenario.player(ALICE, p -> p.hand(GAMBIT).mana("{C}{C}{R}").battlefield(permanents))
                .player(BOB, p -> p.battlefield(GIANT))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, GAMBIT, targeting(GIANT));
        return game;
    }

    @Test
    @Rule({"705.1", "705.2"})
    void coinsLandAsTheTestSaysAndThePlayerCallsAndStops() {
        scenario.coins("tails", "tails");
        var game = gambit();

        game.resolve(calling("tails"), continuing(), calling("tails"), stopping());

        assertThat(game.events()).containsSubsequence("Alice flips tails", "Alice flips tails");
        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(14);
        scenario.checkCoins();
    }

    @Test
    @Rule({"705.2", "724.5"})
    void aPlayerCallsAndStopsForAPlayerWhomTheyControl() {
        scenario.coins("tails");
        var game = scenario.player(ALICE, p -> p.battlefield("Mindslaver", "4 Forest", GIANT))
                .player(BOB, p -> p.hand(GAMBIT).battlefield("3 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, "Mindslaver", paying("4 Forest"), targeting(BOB));
        game.resolve();
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, GAMBIT, by(ALICE, BOB, paying("3 Mountain")), by(ALICE, BOB, targeting(GIANT)));

        assertFails(
                "does not say what Alice, who controls Bob, decides for COIN_CALL: [heads, tails]",
                () -> game.resolve(by(BOB, calling("tails")), by(BOB, stopping())));
        game.resolve(by(ALICE, BOB, calling("tails")), by(ALICE, BOB, stopping()));

        assertThat(game.events()).contains("Bob flips tails");
        assertThat(game.battlefield(ALICE)).doesNotContain(GIANT);
        scenario.checkCoins();
    }

    @Test
    @Rule("705.2")
    void aFlipThatIsLostEndsTheFlipping() {
        scenario.coins("heads");
        var game = gambit();

        game.resolve(calling("tails"));

        assertThat(game.events()).contains("Alice flips heads");
        assertThat(game.battlefield(BOB)).containsExactly(GIANT);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @Test
    void failsForACoinThatTheTestDidNotFix() {
        scenario.coins("heads");
        var game = gambit();

        assertFails(
                "The test says how 1 coins land, with coins(...), and this is flip 2",
                () -> game.resolve(calling("heads"), continuing(), calling("heads"), stopping()));
        assertThat(game.stack()).containsExactly(GAMBIT);
    }

    @Test
    void failsForAFixedCoinThatNobodyFlips() {
        scenario.coins("heads", "heads", "tails");
        var game = gambit();
        game.resolve(calling("heads"), stopping());

        assertFails("The test says how 3 coins land, with coins(...), but only 1 were flipped", scenario::checkCoins);
        assertFails("\"edge\" is not a side of a coin", () -> new Scenario().coins("heads", "edge"));
    }

    @Test
    void coinsFollowTheSeedWithoutFixedOnes() {
        var game = gambit();
        assertFails("does not say what Alice decides for COIN_CALL: [heads, tails]", game::resolve);
        assertFails(
                "does not say what Alice decides for STOP: stopping() or continuing()",
                () -> game.resolve(calling("heads"), calling("tails")));
        scenario.checkCoins();
    }

    @Test
    @Rule({"614.6", "705.2"})
    void aPlayerIgnoresACoinByItsSide() {
        scenario.coins("tails", "heads");
        var game = gambit(THUMB);

        game.resolve(calling("heads"), calling("heads"), ignoring("tails"), stopping());

        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @Test
    @Rule({"614.6", "705.2"})
    void twoCoinsWithTheSameSideAreToldApartByWhetherTheyWereWon() {
        scenario.coins("heads", "heads");
        var game = gambit(THUMB);

        assertFails(
                "heads can mean several different coins of [heads, won, heads, lost]. Say which, as in \"heads, won\"",
                () -> game.resolve(calling("heads"), calling("tails"), ignoring("heads")));
        game.assertIllegal(
                "cannot choose tails for IGNORED_COINS",
                () -> game.resolve(calling("heads"), calling("tails"), ignoring("tails")));
        game.resolve(calling("heads"), calling("tails"), ignoring("heads, won"));

        assertThat(game.battlefield(BOB)).containsExactly(GIANT);
    }

    @Test
    @Rule("608.2d")
    void aPlayerGuesses() {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(PENDULUM).hand("Shock").mana("{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, PENDULUM, targeting(BOB));
        assertFails(
                "does not say what Bob decides for GUESS: guessing(true) or guessing(false)",
                () -> game.resolve(naming("Shock")));

        game.resolve(naming("Shock"), guessing(false), accepting());

        assertThat(game.hand(ALICE)).containsExactly("Shock", "Plains");
    }

    @Test
    @Rule("614.10")
    void aPlayerChoosesAStepOrPhaseByTheWordsOfTheCard() {
        var game = scenario.player(ALICE)
                .player(BOB, p -> p.battlefield("Fatespinner"))
                .startAt(BOB, END);
        game.advanceTo(ALICE, UPKEEP);
        assertFails(
                "does not say what Alice decides for STEP_OR_PHASE: [draw step, main phase, combat phase]",
                game::resolve);

        game.resolve(choosing("draw step"));
        game.advanceTo(PRECOMBAT_MAIN);

        assertThat(game.hand(ALICE)).isEmpty();
    }

    @Test
    @Rule("608.2d")
    void aPlayerChoosesAPlayer() {
        var game = scenario.player(ALICE, p -> p.battlefield("Loxodon Peacekeeper"))
                .player(BOB)
                .startAt(BOB, END);
        game.advanceTo(ALICE, UPKEEP);
        assertFails("does not say what Alice decides for PLAYER: [Alice, Bob]", game::resolve);

        game.resolve(choosing(BOB));

        assertThat(game.permanent("Loxodon Peacekeeper")).isControlledBy(BOB);
    }

    @Test
    @Rule("734.1")
    void theGameReturnsToWhereItWasAfterSeveralStepsOfWhichTheLastIsIllegal() {
        var game = scenario.player(ALICE, p -> p.battlefield("Grizzly Bears"))
                .player(BOB, p -> p.battlefield(GIANT))
                .startAt(ALICE, UPKEEP);

        game.assertIllegal(
                "Alice cannot attack: Hill Giant is not among [Grizzly Bears]",
                () -> game.advanceTo(DECLARE_BLOCKERS, by(ALICE, attacking(GIANT))));

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.events()).isEmpty();
        game.advanceTo(DRAW);
        assertThat(game.hand(ALICE)).containsExactly("Plains");
    }

    @Test
    void aCardTestFailsForAFixedCoinThatNobodyFlips() {
        EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(Examples.class))
                .execute()
                .testEvents()
                .assertThatEvents()
                .haveExactly(1, event(displayName("Fiery Gambit"), finishedSuccessfully()))
                .haveExactly(
                        1,
                        event(
                                displayName("Hill Giant"),
                                finishedWithFailure(message(text -> text.contains("but only 0 were flipped")))));
    }

    /** Tests that only the test above runs. The second one flips no coin. */
    @Tag("example")
    static class Examples {
        @CardTest({"Fiery Gambit", "Hill Giant"})
        void flipsTheCoinThatItFixes(Scenario scenario, String card) {
            var game = scenario.coins("heads")
                    .player(ALICE, p -> p.hand(GAMBIT).mana("{C}{C}{R}"))
                    .player(BOB, p -> p.battlefield(GIANT))
                    .startAt(ALICE, PRECOMBAT_MAIN);
            if (card.equals(GAMBIT)) {
                game.cast(ALICE, GAMBIT, targeting(GIANT));
                game.resolve(calling("heads"), stopping());
            }
            assertThat(game.life(BOB)).isEqualTo(20);
        }
    }
}
