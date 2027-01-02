package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.calling;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.continuing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.guessing;
import static be.imgn.mtg.engine.testing.Answers.ignoring;
import static be.imgn.mtg.engine.testing.Answers.naming;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.stopping;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.BEGINNING_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DRAW;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.Answer;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Player;
import be.imgn.mtg.engine.testing.Scenario;
import be.imgn.mtg.engine.testing.Step;
import be.imgn.mtg.engine.testing.TestGame;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Cards of Mirrodin that leave something to chance or to a guess: coins that are flipped, a card name that an opponent
 * guesses about, a step or phase that an opponent gives up, and the top cards of the libraries that decide who takes
 * the next turn.
 */
class MirrodinChanceTest {
    private static final String HEADS = "heads";
    private static final String TAILS = "tails";
    private static final String GAMBIT = "Fiery Gambit";
    private static final String THUMB = "Krark's Thumb";
    private static final String PENDULUM = "Liar's Pendulum";
    private static final String FATESPINNER = "Fatespinner";
    private static final String TIMESIFTER = "Timesifter";
    private static final String BEARS_REVEALED = "Grizzly Bears is revealed";

    private static Player player(String name) {
        return Player.valueOf(name.toUpperCase(Locale.ROOT));
    }

    private static List<Player> players(String names) {
        return Arrays.stream(names.split(",", -1))
                .map(String::trim)
                .map(MirrodinChanceTest::player)
                .toList();
    }

    /** Checks whose turns come next, one upkeep after the other. */
    private static void assertNextTurns(TestGame game, String names) {
        var turns = new ArrayList<Player>();
        for (var _ : players(names)) {
            game.advanceTo(UPKEEP);
            turns.add(game.activePlayer());
        }
        assertThat(turns).isEqualTo(players(names));
    }

    // ---------------------------------------------------------------- Fiery Gambit

    /**
     * Alice can cast Fiery Gambit with three Mountains. Her other lands and a creature are tapped, and so is a land of
     * Bob. The target is the Craw Wurm of Bob, which survives 3 damage.
     */
    private static TestGame gambit(Scenario scenario, String... coins) {
        var game = scenario.coins(coins)
                .player(
                        ALICE,
                        p -> p.hand(GAMBIT)
                                .battlefield("3 Mountain", "Grizzly Bears")
                                .tapped("2 Forest", "Hill Giant"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Serra Angel").tapped("Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, GAMBIT, paying("3 Mountain"), targeting("Craw Wurm"));
        return game;
    }

    private static void assertGambitDidNothing(TestGame game) {
        assertThat(game.permanent("Craw Wurm")).hasDamage(0);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).hasSize(20);
        assertThat(game.permanent("Mountain")).isTapped();
        assertThat(game.permanent("Forest")).isTapped();
        assertThat(game.graveyard(ALICE)).containsExactly(GAMBIT);
    }

    /**
     * Alice wins every flip, calling heads and tails in turn, and stops after the last one. The results add up: 3
     * damage to the target from one win, 6 damage to each opponent from two, nine cards and her lands from three. A
     * fourth win adds nothing.
     */
    @CardTest(table = """
            Fiery Gambit | 1 | 20 | 0
            Fiery Gambit | 2 | 14 | 0
            Fiery Gambit | 3 | 14 | 9
            Fiery Gambit | 4 | 14 | 9
            """)
    @Rule({"705.2", "608.2c"})
    void fieryGambitAddsUpTheWins(Scenario scenario, String card, int wins, int lifeOfBob, int drawn) {
        var coins = new String[wins];
        var answers = new ArrayList<Answer>();
        for (var flip = 0; flip < wins; flip++) {
            coins[flip] = flip % 2 == 0 ? HEADS : TAILS;
            answers.add(calling(coins[flip]));
            answers.add(flip < wins - 1 ? continuing() : stopping());
        }
        var game = gambit(scenario, coins);

        game.resolve(answers.toArray(Answer[]::new));

        assertThat(game.permanent("Craw Wurm")).hasDamage(3);
        assertThat(game.permanent("Serra Angel")).hasDamage(0);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.life(BOB)).isEqualTo(lifeOfBob);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.hand(ALICE)).hasSize(drawn);
        assertThat(game.library(ALICE)).hasSize(20 - drawn);
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly(card);
        if (drawn > 0) {
            assertThat(game.permanent("Mountain")).isUntapped();
            assertThat(game.permanent("Forest")).isUntapped();
        } else {
            assertThat(game.permanent("Mountain")).isTapped();
            assertThat(game.permanent("Forest")).isTapped();
        }
        assertThat(game.permanent("Hill Giant")).isTapped();
        assertThat(game.permanent("Island")).isTapped();
    }

    /** A flip that is lost ends the flipping: Alice is not asked whether she goes on, and nothing happens. */
    @CardTest(GAMBIT)
    @Rule("705.2")
    void fieryGambitDoesNothingAfterALostFirstFlip(Scenario scenario) {
        var game = gambit(scenario, TAILS);

        game.resolve(calling(HEADS));

        assertGambitDidNothing(game);
    }

    /**
     * The choice to stop comes after a flip, and not before the first one. The only coin of this game must be flipped,
     * and an answer that nobody asks for fails the test: so Alice is asked once whether she stops, after her flip.
     */
    @CardTest(GAMBIT)
    @Rule({"705.2", "608.2c"})
    void fieryGambitAsksWhetherToStopOnlyAfterAFlip(Scenario scenario) {
        var game = gambit(scenario, HEADS);

        game.resolve(calling(HEADS), stopping());

        assertThat(game.permanent("Craw Wurm")).hasDamage(3);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.hand(ALICE)).isEmpty();
    }

    /** The wins before the lost flip are worth nothing: not even the 3 damage of the first win. */
    @CardTest(table = """
            Fiery Gambit | 1
            Fiery Gambit | 2
            Fiery Gambit | 3
            """)
    @Rule("705.2")
    void fieryGambitDoesNothingAfterWinsAndALostFlip(Scenario scenario, String card, int wins) {
        var coins = new String[wins + 1];
        var answers = new ArrayList<Answer>();
        for (var flip = 0; flip < wins; flip++) {
            coins[flip] = HEADS;
            answers.add(calling(HEADS));
            answers.add(continuing());
        }
        coins[wins] = HEADS;
        answers.add(calling(TAILS));
        var game = gambit(scenario, coins);

        game.resolve(answers.toArray(Answer[]::new));

        assertGambitDidNothing(game);
        assertThat(game.graveyard(ALICE)).containsExactly(card);
    }

    /** Each opponent takes the 6 damage, and the player who cast Fiery Gambit does not. */
    @CardTest(GAMBIT)
    @Rule("102.2")
    void fieryGambitDamagesEachOpponent(Scenario scenario) {
        var game = scenario.coins(HEADS, HEADS)
                .player(ALICE, p -> p.hand(GAMBIT).battlefield("3 Mountain", "Craw Wurm"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .player(CAROL, p -> p.battlefield("Serra Angel"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, GAMBIT, paying("3 Mountain"), targeting("Craw Wurm"));
        game.resolve(calling(HEADS), continuing(), calling(HEADS), stopping());

        assertThat(game.permanent("Craw Wurm")).hasDamage(3);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.permanent("Serra Angel")).hasDamage(0);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(14);
        assertThat(game.life(CAROL)).isEqualTo(14);
        assertThat(game.events())
                .contains("Fiery Gambit deals 6 damage to Bob", "Fiery Gambit deals 6 damage to Carol");
    }

    /** The 3 damage destroys a creature with toughness 3. */
    @CardTest(GAMBIT)
    @Rule("704.5g")
    void fieryGambitKillsASmallCreature(Scenario scenario) {
        var game = scenario.coins(TAILS)
                .player(ALICE, p -> p.hand(GAMBIT).battlefield("3 Mountain"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, GAMBIT, paying("3 Mountain"), targeting("Hill Giant"));
        game.resolve(calling(TAILS), stopping());

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /**
     * The target is chosen when the spell is cast, whatever the coins will say: without a creature there is no spell.
     */
    @CardTest(GAMBIT)
    @Rule({"601.2c", "115.1"})
    void fieryGambitNeedsATargetToBeCast(Scenario scenario) {
        var game = scenario.coins()
                .player(ALICE, p -> p.hand(GAMBIT).battlefield("3 Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("no legal targets", () -> game.cast(ALICE, GAMBIT, paying("3 Mountain")));
        game.assertIllegal("no legal targets", () -> game.cast(ALICE, GAMBIT, paying("3 Mountain"), targeting(BOB)));
        assertThat(game.hand(ALICE)).containsExactly(GAMBIT);
    }

    /** The target is gone when the spell would resolve: it does not resolve, and no coin is flipped. */
    @CardTest(GAMBIT)
    @Rule("608.2b")
    void fieryGambitFlipsNothingWithoutItsTarget(Scenario scenario) {
        var game = scenario.coins()
                .player(ALICE, p -> p.hand(GAMBIT).battlefield("3 Mountain"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, GAMBIT, paying("3 Mountain"), targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(BOB)).contains("Grizzly Bears");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly(GAMBIT);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.hand(ALICE)).isEmpty();
    }

    // ---------------------------------------------------------------- Krark's Thumb

    private static TestGame gambitWithThumb(Scenario scenario, Player thumb, String... coins) {
        var game = scenario.coins(coins)
                .player(ALICE, p -> {
                    p.hand(GAMBIT).battlefield("3 Mountain");
                    if (thumb == ALICE) {
                        p.battlefield(THUMB);
                    }
                })
                .player(BOB, p -> {
                    p.battlefield("Craw Wurm");
                    if (thumb == BOB) {
                        p.battlefield(THUMB);
                    }
                })
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, GAMBIT, paying("3 Mountain"), targeting("Craw Wurm"));
        return game;
    }

    /** Two coins for one flip: Alice called heads, keeps the coin that shows heads, and wins the flip. */
    @CardTest(THUMB)
    @Rule({"614.1a", "705.2"})
    void krarksThumbFlipsTwoCoinsAndIgnoresTheLostOne(Scenario scenario) {
        var game = gambitWithThumb(scenario, ALICE, HEADS, TAILS);

        game.resolve(calling(HEADS), calling(HEADS), ignoring(TAILS), stopping());

        assertThat(game.permanent("Craw Wurm")).hasDamage(3);
    }

    /** The order of the coins does not matter: the second one may be the one that counts. */
    @CardTest(THUMB)
    @Rule({"614.1a", "705.2"})
    void krarksThumbKeepsTheSecondCoin(Scenario scenario) {
        var game = gambitWithThumb(scenario, ALICE, TAILS, HEADS);

        game.resolve(calling(HEADS), calling(HEADS), ignoring(TAILS), stopping());

        assertThat(game.permanent("Craw Wurm")).hasDamage(3);
    }

    /** The player chooses which coin to ignore, and may ignore the one that wins: the flip is lost. */
    @CardTest(THUMB)
    @Rule({"614.1a", "705.2"})
    void krarksThumbLetsThePlayerIgnoreTheWinningCoin(Scenario scenario) {
        var game = gambitWithThumb(scenario, ALICE, HEADS, TAILS);

        game.resolve(calling(HEADS), calling(HEADS), ignoring(HEADS));

        assertThat(game.permanent("Craw Wurm")).hasDamage(0);
        assertThat(game.graveyard(ALICE)).containsExactly(GAMBIT);
    }

    /** Two coins that both miss the call: the flip is lost whichever coin is ignored. */
    @CardTest(THUMB)
    @Rule({"614.1a", "705.2"})
    void krarksThumbCannotSaveTwoLostCoins(Scenario scenario) {
        var game = gambitWithThumb(scenario, ALICE, TAILS, TAILS);

        game.resolve(calling(HEADS), calling(HEADS), ignoring(TAILS));

        assertThat(game.permanent("Craw Wurm")).hasDamage(0);
    }

    /** Every flip of the spell is replaced, not only the first one: three wins take six coins. */
    @CardTest(THUMB)
    @Rule({"614.1a", "705.2"})
    void krarksThumbReplacesEachFlipOfARepeatedFlip(Scenario scenario) {
        var game = gambitWithThumb(scenario, ALICE, HEADS, TAILS, TAILS, HEADS, TAILS, HEADS);

        game.resolve(
                calling(HEADS),
                calling(HEADS),
                ignoring(TAILS),
                continuing(),
                calling(HEADS),
                calling(HEADS),
                ignoring(TAILS),
                continuing(),
                calling(HEADS),
                calling(HEADS),
                ignoring(TAILS),
                stopping());

        assertThat(game.permanent("Craw Wurm")).hasDamage(3);
        assertThat(game.life(BOB)).isEqualTo(14);
        assertThat(game.hand(ALICE)).hasSize(9);
    }

    /**
     * Each of the two coins is a flip that Alice calls. She calls heads for one and tails for the other, and both show
     * heads: one is won and one is lost, and the one that she does not ignore decides.
     */
    @CardTest(table = """
            Krark's Thumb | heads, lost | 3
            Krark's Thumb | heads, won  | 0
            """)
    @Rule({"614.1a", "705.2"})
    void krarksThumbKeepsTheResultOfTheCoinThatIsNotIgnored(
            Scenario scenario, String card, String ignored, int damage) {
        var game = gambitWithThumb(scenario, ALICE, HEADS, HEADS);

        if (damage > 0) {
            game.resolve(calling(HEADS), calling(TAILS), ignoring(ignored), stopping());
        } else {
            game.resolve(calling(HEADS), calling(TAILS), ignoring(ignored));
        }

        assertThat(game.permanent("Craw Wurm")).hasDamage(damage);
        assertThat(game.battlefield(ALICE)).contains(card);
    }

    /** The Thumb of an opponent changes nothing for Alice: she flips one coin, and it is lost. */
    @CardTest(THUMB)
    @Rule("614.1a")
    void krarksThumbOnlyHelpsItsController(Scenario scenario) {
        var game = gambitWithThumb(scenario, BOB, TAILS);

        game.resolve(calling(HEADS));

        assertThat(game.permanent("Craw Wurm")).hasDamage(0);
    }

    private static TestGame manaClash(Scenario scenario, Player thumb, String... coins) {
        var game = scenario.coins(coins)
                .player(ALICE, p -> {
                    p.hand("Mana Clash").battlefield("Mountain");
                    if (thumb == ALICE) {
                        p.battlefield(THUMB);
                    }
                })
                .player(BOB, p -> {
                    if (thumb == BOB) {
                        p.battlefield(THUMB);
                    }
                })
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, "Mana Clash", paying("Mountain"), targeting(BOB));
        return game;
    }

    /**
     * A flip that nobody wins or loses is replaced as well. Whoever flips first, Alice has a coin that shows heads and
     * one that shows tails, and Bob has one that shows heads: she ignores tails, and Mana Clash ends without damage.
     */
    @CardTest(THUMB)
    @Rule({"614.1a", "705.2"})
    void krarksThumbReplacesAFlipWithoutAWinner(Scenario scenario) {
        var game = manaClash(scenario, ALICE, HEADS, TAILS, HEADS);

        game.resolve(ignoring(TAILS));

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).containsExactly("Mana Clash");
    }

    /** She ignores heads instead: her coin comes up tails, she is dealt 1 damage, and the process is repeated. */
    @CardTest(THUMB)
    @Rule({"614.1a", "705.2"})
    void krarksThumbIgnoresAnyCoinOfAFlipWithoutAWinner(Scenario scenario) {
        var game = manaClash(scenario, ALICE, HEADS, TAILS, HEADS, HEADS, HEADS, HEADS);

        game.resolve(ignoring(HEADS), ignoring(HEADS));

        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** The Thumb of Bob replaces the flip that a spell of Alice makes him do, and not the flip of Alice. */
    @CardTest(THUMB)
    @Rule({"614.1a", "705.2"})
    void krarksThumbReplacesTheFlipOfItsControllerInASpellOfAnotherPlayer(Scenario scenario) {
        var game = manaClash(scenario, BOB, HEADS, TAILS, HEADS);

        game.resolve(by(BOB, ignoring(TAILS)));

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Liar's Pendulum

    private static TestGame pendulum(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Grizzly Bears")
                                .battlefield(PENDULUM, "2 Island", "Craw Wurm")
                                .graveyard("Craw Wurm"))
                .player(BOB, p -> p.hand("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, PENDULUM, paying("2 Island"), targeting(BOB));
        return game;
    }

    /**
     * Alice holds Grizzly Bears and reveals her hand. She draws only when Bob guessed wrong, about a card that she
     * holds as about one that she does not hold. Hill Giant is in the hand of Bob, and Craw Wurm is on the battlefield
     * and in the graveyard of Alice: neither is in her hand. Serra Angel is in no deck.
     */
    @CardTest(table = """
            Liar's Pendulum | Grizzly Bears | no  | 1
            Liar's Pendulum | Grizzly Bears | yes | 0
            Liar's Pendulum | Hill Giant    | yes | 1
            Liar's Pendulum | Hill Giant    | no  | 0
            Liar's Pendulum | Craw Wurm     | yes | 1
            Liar's Pendulum | Craw Wurm     | no  | 0
            Liar's Pendulum | Serra Angel   | yes | 1
            Liar's Pendulum | Serra Angel   | no  | 0
            """)
    @Rule({"201.4", "701.20a"})
    void liarsPendulumDrawsForAWrongGuess(Scenario scenario, String card, String named, String guess, int drawn) {
        var game = pendulum(scenario);

        game.resolve(naming(named), by(BOB, guessing("yes".equals(guess))), accepting());

        assertThat(game.events()).contains(BEARS_REVEALED);
        assertThat(game.hand(ALICE)).hasSize(1 + drawn).contains("Grizzly Bears");
        assertThat(game.library(ALICE)).hasSize(20 - drawn);
        assertThat(game.hand(BOB)).containsExactly("Hill Giant");
        assertThat(game.library(BOB)).hasSize(20);
        assertThat(game.permanent(card)).isTapped();
    }

    /** Alice keeps her hand hidden: she draws nothing, whether Bob guessed wrong or right. */
    @CardTest(table = """
            Liar's Pendulum | Grizzly Bears | no
            Liar's Pendulum | Grizzly Bears | yes
            Liar's Pendulum | Hill Giant    | yes
            Liar's Pendulum | Hill Giant    | no
            """)
    @Rule("701.20a")
    void liarsPendulumDrawsNothingWithoutRevealing(Scenario scenario, String card, String named, String guess) {
        var game = pendulum(scenario);

        game.resolve(naming(named), by(BOB, guessing("yes".equals(guess))), declining());

        assertThat(game.events()).doesNotContain(BEARS_REVEALED);
        assertThat(game.canSee(BOB, ALICE, "Grizzly Bears")).isFalse();
        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.library(ALICE)).hasSize(20);
        assertThat(game.permanent(card)).isTapped();
    }

    /** The cost is {2} and tapping the Pendulum: it cannot be used twice, and not without the mana. */
    @CardTest(PENDULUM)
    @Rule({"602.2b", "107.5"})
    void liarsPendulumCostsTwoManaAndTaps(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(PENDULUM, "3 Island"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, PENDULUM, paying("Island"), targeting(BOB)));
        game.activate(ALICE, PENDULUM, paying("2 Island"), targeting(BOB));
        assertThat(game.permanent(PENDULUM)).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        game.assertIllegal("already tapped", () -> game.activate(ALICE, PENDULUM, targeting(BOB)));
    }

    /** The opponent who guesses is the target: the chosen one of two opponents, and never the controller. */
    @CardTest(PENDULUM)
    @Rule("115.1")
    void liarsPendulumTargetsAnOpponentWhoGuesses(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Grizzly Bears").battlefield(PENDULUM, "2 Island"))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Alice", () -> game.activate(ALICE, PENDULUM, paying("2 Island"), targeting(ALICE)));
        game.activate(ALICE, PENDULUM, paying("2 Island"), targeting(CAROL));
        game.resolve(naming("Grizzly Bears"), by(CAROL, guessing(false)), accepting());

        assertThat(game.hand(ALICE)).hasSize(2);
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.hand(CAROL)).isEmpty();
    }

    // ---------------------------------------------------------------- Fatespinner

    /** Alice controls Fatespinner, and the ability is on the stack in the upkeep of Bob. */
    private static TestGame fatespinner(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FATESPINNER))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, END);
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).hasSize(1);
        return game;
    }

    /**
     * Bob chooses, and the next time that a step begins is in his turn if he kept it, and in the turn of Alice if he
     * skips it. The draw step is one step; the main phase is both main phases; the combat phase is all its steps.
     */
    @CardTest(table = """
            Fatespinner | draw step    | DRAW                | Alice
            Fatespinner | draw step    | PRECOMBAT_MAIN      | Bob
            Fatespinner | draw step    | BEGINNING_OF_COMBAT | Bob
            Fatespinner | draw step    | END_OF_COMBAT       | Bob
            Fatespinner | draw step    | POSTCOMBAT_MAIN     | Bob
            Fatespinner | draw step    | END                 | Bob
            Fatespinner | main phase   | DRAW                | Bob
            Fatespinner | main phase   | PRECOMBAT_MAIN      | Alice
            Fatespinner | main phase   | BEGINNING_OF_COMBAT | Bob
            Fatespinner | main phase   | END_OF_COMBAT       | Bob
            Fatespinner | main phase   | POSTCOMBAT_MAIN     | Alice
            Fatespinner | main phase   | END                 | Bob
            Fatespinner | combat phase | DRAW                | Bob
            Fatespinner | combat phase | PRECOMBAT_MAIN      | Bob
            Fatespinner | combat phase | BEGINNING_OF_COMBAT | Alice
            Fatespinner | combat phase | END_OF_COMBAT       | Alice
            Fatespinner | combat phase | POSTCOMBAT_MAIN     | Bob
            Fatespinner | combat phase | END                 | Bob
            """)
    @Rule({"500.11", "505.1", "505.1a", "614.10", "614.10a"})
    void fatespinnerSkipsEachInstanceOfTheChoice(
            Scenario scenario, String card, String choice, String step, String turnOf) {
        var game = fatespinner(scenario);

        game.resolve(by(BOB, choosing(choice)));
        game.advanceTo(Step.valueOf(step));

        assertThat(game.activePlayer()).isEqualTo(player(turnOf));
        assertThat(game.battlefield(ALICE)).contains(card);
    }

    /** Without a draw step, Bob draws no card that turn. Alice, in her own turn, draws as usual. */
    @CardTest(FATESPINNER)
    @Rule({"504.1", "614.10a"})
    void fatespinnerTakesTheDrawOfTheSkippedDrawStep(Scenario scenario) {
        var game = fatespinner(scenario);

        game.resolve(choosing("draw step"));
        game.advanceTo(BOB, END);

        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.library(BOB)).hasSize(20);
    }

    /** Only the chosen phase is skipped: without main phases, Bob still draws and still attacks. */
    @CardTest(FATESPINNER)
    @Rule({"500.11", "614.10"})
    void fatespinnerLeavesTheOtherStepsAndPhases(Scenario scenario) {
        var game = fatespinner(scenario);

        game.resolve(choosing("main phase"));
        game.advanceTo(BOB, DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(BOB, END);

        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.hand(BOB)).hasSize(1);
    }

    /** It is the upkeep of an opponent that triggers: nothing happens in the upkeep of its controller, who draws. */
    @CardTest(FATESPINNER)
    @Rule("603.2b")
    void fatespinnerLeavesItsControllerAlone(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FATESPINNER))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).isEmpty();
        game.advanceTo(DRAW);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        assertThat(game.hand(ALICE)).hasSize(1);
        game.advanceTo(PRECOMBAT_MAIN);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
    }

    /** The choice lasts for that turn: in his next turn Bob chooses again, and the draw step is back. */
    @CardTest(FATESPINNER)
    @Rule({"611.2a", "614.10"})
    void fatespinnerAsksAgainEachTurn(Scenario scenario) {
        var game = fatespinner(scenario);
        game.resolve(choosing("draw step"));

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.stack()).hasSize(1);
        game.resolve(choosing("combat phase"));
        game.advanceTo(DRAW);

        assertThat(game.activePlayer()).isEqualTo(BOB);
        assertThat(game.hand(BOB)).hasSize(1);
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
    }

    /** Each opponent chooses for their own turn: Bob gives up his draw step, and Carol her combat phase. */
    @CardTest(FATESPINNER)
    @Rule({"102.2", "614.10"})
    void fatespinnerAsksEachOpponentInTheirOwnUpkeep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FATESPINNER))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, END);

        game.advanceTo(UPKEEP);
        assertThat(game.activePlayer()).isEqualTo(BOB);
        game.resolve(by(BOB, choosing("draw step")));
        game.advanceTo(UPKEEP);
        assertThat(game.activePlayer()).isEqualTo(CAROL);
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.stack()).hasSize(1);
        game.resolve(by(CAROL, choosing("combat phase")));
        game.advanceTo(DRAW);
        assertThat(game.activePlayer()).isEqualTo(CAROL);
        assertThat(game.hand(CAROL)).hasSize(1);
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        assertThat(game.hand(ALICE)).hasSize(1);
    }

    /** Two Fatespinners ask twice, and Bob may give two different answers: he skips both. */
    @CardTest(FATESPINNER)
    @Rule({"603.2b", "614.10"})
    void fatespinnerTwiceSkipsTwoDifferentChoices(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("2 Fatespinner"))
                .player(BOB)
                .startAt(ALICE, END);
        game.advanceTo(BOB, UPKEEP, ordering(FATESPINNER, FATESPINNER));
        assertThat(game.stack()).hasSize(2);

        game.resolve(choosing("draw step"));
        game.resolve(choosing("combat phase"));
        game.advanceTo(PRECOMBAT_MAIN);

        assertThat(game.activePlayer()).isEqualTo(BOB);
        assertThat(game.hand(BOB)).isEmpty();
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
    }

    /** He may also give the same answer twice, and then skips nothing else. */
    @CardTest(FATESPINNER)
    @Rule({"603.2b", "614.10"})
    void fatespinnerTwiceAcceptsTheSameChoice(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("2 Fatespinner"))
                .player(BOB)
                .startAt(ALICE, END);
        game.advanceTo(BOB, UPKEEP, ordering(FATESPINNER, FATESPINNER));

        game.resolve(choosing("draw step"));
        game.resolve(choosing("draw step"));
        game.advanceTo(PRECOMBAT_MAIN);

        assertThat(game.activePlayer()).isEqualTo(BOB);
        assertThat(game.hand(BOB)).isEmpty();
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(BOB);
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.activePlayer()).isEqualTo(BOB);
    }

    /**
     * A phase that is added after the choice is skipped as well. Bob gave up his combat phase and casts Relentless
     * Assault: the additional combat phase does not happen, and the additional main phase does.
     */
    @CardTest(FATESPINNER)
    @Rule({"500.8", "505.1a", "614.10"})
    void fatespinnerSkipsACombatPhaseThatIsAddedLater(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FATESPINNER))
                .player(BOB, p -> p.hand("Relentless Assault").battlefield("4 Mountain"))
                .startAt(ALICE, END);
        game.advanceTo(BOB, UPKEEP);
        game.resolve(choosing("combat phase"));
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Relentless Assault", paying("4 Mountain"));
        game.resolve();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.activePlayer()).isEqualTo(BOB);
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
    }

    /** The ability is on the stack when Fatespinner dies: it still resolves, and Bob still chooses and skips. */
    @CardTest(FATESPINNER)
    @Rule("113.7a")
    void fatespinnerAbilityOutlivesItsSource(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FATESPINNER))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(ALICE, END);
        game.advanceTo(BOB, UPKEEP);

        game.cast(BOB, "Shock", paying("Mountain"), targeting(FATESPINNER));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly(FATESPINNER);
        game.resolve(choosing("draw step"));
        game.advanceTo(DRAW);

        assertThat(game.activePlayer()).isEqualTo(ALICE);
        assertThat(game.hand(BOB)).isEmpty();
    }

    // ---------------------------------------------------------------- Timesifter

    /**
     * Alice controls Timesifter and can destroy it with Shatter, so that the turns that follow show who takes them. The
     * ability is on the stack in her upkeep.
     */
    private static TestGame timesifter(Scenario scenario, int sifters, String[] ofAlice, String[] ofBob) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(sifters + " Shatter")
                                .battlefield(sifters + " Timesifter", 2 * sifters + " Mountain")
                                .library(ofAlice))
                .player(BOB, p -> p.library(ofBob))
                .startAt(BOB, END);
        if (sifters == 1) {
            game.advanceTo(ALICE, UPKEEP);
        } else {
            game.advanceTo(ALICE, UPKEEP, ordering(TIMESIFTER, TIMESIFTER));
        }
        assertThat(game.stack()).hasSize(sifters);
        return game;
    }

    private static String[] library(String... top) {
        var cards = new ArrayList<>(List.of(top));
        cards.add("10 Plains");
        return cards.toArray(String[]::new);
    }

    private static void shatter(TestGame game) {
        game.cast(ALICE, "Shatter", paying("2 Mountain"), targeting(TIMESIFTER));
        game.resolve();
    }

    /**
     * Each player exiles their top card, and the greatest mana value takes a turn after this one. Once Timesifter is
     * gone, the turns show it: Alice takes two turns in a row, or Bob takes the extra turn and then his own. A land has
     * mana value 0, which is less than 1.
     */
    @CardTest(table = """
            Timesifter | Hill Giant    | Grizzly Bears | Alice, Bob, Alice
            Timesifter | Grizzly Bears | Hill Giant    | Bob, Bob, Alice
            Timesifter | Craw Wurm     | Serra Angel   | Alice, Bob, Alice
            Timesifter | Forest        | Eager Cadet   | Bob, Bob, Alice
            Timesifter | Eager Cadet   | Forest        | Alice, Bob, Alice
            Timesifter | Ornithopter   | Eager Cadet   | Bob, Bob, Alice
            """)
    @Rule({"500.7", "202.3", "202.3a"})
    void timesifterGivesAnExtraTurnToTheGreatestManaValue(
            Scenario scenario, String card, String ofAlice, String ofBob, String turns) {
        var game = timesifter(scenario, 1, library(ofAlice), library(ofBob));

        game.resolve();
        assertThat(game.exile(ALICE)).containsExactly(ofAlice);
        assertThat(game.exile(BOB)).containsExactly(ofBob);
        assertThat(game.library(ALICE)).hasSize(10);
        assertThat(game.library(BOB)).hasSize(10);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        shatter(game);
        assertThat(game.graveyard(ALICE)).contains(card);

        assertNextTurns(game, turns);
    }

    /**
     * A tie: the tied players exile their next card, and that one decides, even with a smaller mana value than the
     * cards that tied. Two lands tie at 0.
     */
    @CardTest(table = """
            Timesifter | Hill Giant | Lightning Elemental | Grizzly Bears | Eager Cadet   | Alice, Bob, Alice
            Timesifter | Hill Giant | Lightning Elemental | Eager Cadet   | Grizzly Bears | Bob, Bob, Alice
            Timesifter | Forest     | Mountain            | Eager Cadet   | Island        | Alice, Bob, Alice
            Timesifter | Forest     | Ornithopter         | Swamp         | Eager Cadet   | Bob, Bob, Alice
            """)
    @Rule({"500.7", "202.3a"})
    void timesifterRepeatsATie(
            Scenario scenario,
            String card,
            String ofAlice,
            String ofBob,
            String nextOfAlice,
            String nextOfBob,
            String turns) {
        var game = timesifter(scenario, 1, library(ofAlice, nextOfAlice), library(ofBob, nextOfBob));

        game.resolve();
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder(ofAlice, nextOfAlice);
        assertThat(game.exile(BOB)).containsExactlyInAnyOrder(ofBob, nextOfBob);
        assertThat(game.library(ALICE)).hasSize(10);
        assertThat(game.library(BOB)).hasSize(10);
        shatter(game);
        assertThat(game.battlefield(ALICE)).doesNotContain(card);

        assertNextTurns(game, turns);
    }

    /** Two ties in a row: the process is repeated until the tie is broken. */
    @CardTest(TIMESIFTER)
    @Rule("500.7")
    void timesifterRepeatsUntilTheTieIsBroken(Scenario scenario) {
        var game = timesifter(
                scenario,
                1,
                library("Hill Giant", "Grizzly Bears", "Forest"),
                library("Lightning Elemental", "Grizzly Bears", "Eager Cadet"));

        game.resolve();
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder("Hill Giant", "Grizzly Bears", "Forest");
        assertThat(game.exile(BOB)).containsExactlyInAnyOrder("Lightning Elemental", "Grizzly Bears", "Eager Cadet");
        shatter(game);

        assertNextTurns(game, "Bob, Bob, Alice");
    }

    /**
     * Three players, in the turn of Alice. With a tie between two of them, only those two go on: the third player keeps
     * the next card of their library, however great it is. The winner takes the turn after this one, and then the turns
     * go on where they were: Bob, Carol, Alice.
     */
    @CardTest(table = """
            Timesifter | Serra Angel, Forest   | Air Elemental, Shock  | Hill Giant, Craw Wurm | Bob   | Carol
            Timesifter | Serra Angel, Forest   | Hill Giant, Craw Wurm | Air Elemental, Shock  | Carol | Bob
            Timesifter | Hill Giant, Craw Wurm | Serra Angel, Forest   | Air Elemental, Shock  | Carol | Alice
            """)
    @Rule({"500.7", "101.4"})
    void timesifterOnlyRepeatsAmongTheTiedPlayers(
            Scenario scenario, String card, String ofAlice, String ofBob, String ofCarol, String winner, String out) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shatter")
                                .battlefield(card, "2 Mountain")
                                .library(library(ofAlice.split(", ", -1))))
                .player(BOB, p -> p.library(library(ofBob.split(", ", -1))))
                .player(CAROL, p -> p.library(library(ofCarol.split(", ", -1))))
                .startAt(CAROL, END);
        game.advanceTo(ALICE, UPKEEP);

        game.resolve();
        var cards = switch (player(out)) {
            case ALICE -> ofAlice;
            case BOB -> ofBob;
            default -> ofCarol;
        };
        var kept = cards.split(", ", -1);
        assertThat(game.exile(player(out))).containsExactly(kept[0]);
        assertThat(game.library(player(out))).hasSize(11).startsWith(kept[1]);
        assertThat(game.exile(player(winner))).hasSize(2);
        shatter(game);

        assertNextTurns(game, winner + ", Bob, Carol, Alice");
    }

    /** Three players without a tie: Carol takes the turn after this one, before Bob, and takes her own turn later. */
    @CardTest(TIMESIFTER)
    @Rule("500.7")
    void timesifterInsertsTheExtraTurnBeforeTheNextPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shatter")
                                .battlefield(TIMESIFTER, "2 Mountain")
                                .library(library("Grizzly Bears")))
                .player(BOB, p -> p.library(library("Eager Cadet")))
                .player(CAROL, p -> p.library(library("Hill Giant")))
                .startAt(CAROL, END);
        game.advanceTo(ALICE, UPKEEP);

        game.resolve();
        assertThat(game.exile(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.exile(BOB)).containsExactly("Eager Cadet");
        assertThat(game.exile(CAROL)).containsExactly("Hill Giant");
        shatter(game);

        assertNextTurns(game, "Carol, Bob, Carol, Alice");
    }

    /** A player without a library exiles nothing and cannot take the turn: a land is enough for Alice. */
    @CardTest(TIMESIFTER)
    @Rule({"500.7", "202.3a"})
    void timesifterPassesOverAPlayerWithoutLibrary(Scenario scenario) {
        var game = timesifter(scenario, 1, library("Forest"), new String[0]);

        game.resolve();
        assertThat(game.exile(ALICE)).containsExactly("Forest");
        assertThat(game.exile(BOB)).isEmpty();
        assertThat(game.winner()).isEmpty();
        shatter(game);

        game.advanceTo(UPKEEP);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
    }

    /**
     * Nobody has a library, so nobody exiles a card and nobody takes an extra turn: the turns go on in their order.
     * Each player has a Platinum Angel, so that drawing from an empty library does not end the game.
     */
    @CardTest(TIMESIFTER)
    @Rule({"500.7", "609.3"})
    void timesifterGivesNoExtraTurnWhenNobodyExilesACard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shatter")
                                .battlefield(TIMESIFTER, "Platinum Angel", "2 Mountain")
                                .library())
                .player(BOB, p -> p.battlefield("Platinum Angel").library())
                .startAt(BOB, END);
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Timesifter");

        game.resolve();
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.exile(BOB)).isEmpty();
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        shatter(game);

        assertNextTurns(game, "Bob, Alice, Bob");
        assertThat(game.winner()).isEmpty();
    }

    /** The cards of a library from the top, exactly as written: "none" is an empty library. */
    private static String[] exactly(String cards) {
        return "none".equals(cards) ? new String[0] : cards.split(", ", -1);
    }

    /** Checks how many cards each player exiled from the top, in the order of the turns: "1, 2" for Alice and Bob. */
    private static void assertEachExiledFromTheTop(TestGame game, String exiled, String... libraries) {
        var counts = exiled.split(", ", -1);
        assertThat(counts).hasSameSizeAs(libraries);
        for (var i = 0; i < counts.length; i++) {
            assertExiledFromTheTop(game, List.of(ALICE, BOB, CAROL).get(i), libraries[i], Integer.parseInt(counts[i]));
        }
    }

    /**
     * The upkeep of Alice, with the ability of her Timesifter on the stack and the libraries exactly as written. Every
     * player has a Platinum Angel, so that drawing from an empty library does not end the game.
     */
    private static TestGame timesifterWithLibraries(
            Scenario scenario, String ofAlice, String ofBob, String... ofCarol) {
        var setup = scenario.player(
                        ALICE,
                        p -> p.hand("Shatter")
                                .battlefield(TIMESIFTER, "Platinum Angel", "2 Mountain")
                                .library(exactly(ofAlice)))
                .player(BOB, p -> p.battlefield("Platinum Angel").library(exactly(ofBob)));
        var last = BOB;
        for (var cards : ofCarol) {
            setup = setup.player(CAROL, p -> p.battlefield("Platinum Angel").library(exactly(cards)));
            last = CAROL;
        }
        var game = setup.startAt(last, END);
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Timesifter");
        return game;
    }

    /** Checks that a player exiled that many cards from the top of the library as written, and kept the others. */
    private static void assertExiledFromTheTop(TestGame game, Player player, String cards, int exiled) {
        var all = List.of(exactly(cards));
        assertThat(game.exile(player)).containsExactlyInAnyOrderElementsOf(all.subList(0, exiled));
        assertThat(game.library(player)).containsExactlyElementsOf(all.subList(exiled, all.size()));
    }

    /**
     * Two players tie, and only one of them has a card left for the repeat. The other one exiles nothing and cannot
     * take the turn, so the one who exiled a card takes it, even when that card is a land.
     */
    @CardTest(table = """
            Timesifter | Hill Giant | Lightning Elemental, Grizzly Bears, Plains | 1, 2 | Bob, Bob, Alice
            Timesifter | Hill Giant | Lightning Elemental, Forest, Plains | 1, 2 | Bob, Bob, Alice
            Timesifter | Hill Giant, Forest, Plains | Lightning Elemental | 2, 1 | Alice, Bob, Alice
            Timesifter | Forest | Mountain, Island | 1, 2 | Bob, Bob, Alice
            """)
    @Rule({"500.7", "101.3", "609.3", "202.3a"})
    void timesifterGivesTheTurnToTheOnlyTiedPlayerWhoStillExiles(
            Scenario scenario, String card, String ofAlice, String ofBob, String exiled, String turns) {
        var game = timesifterWithLibraries(scenario, ofAlice, ofBob);

        game.resolve();
        assertEachExiledFromTheTop(game, exiled, ofAlice, ofBob);
        assertThat(game.stack()).isEmpty();
        shatter(game);
        assertThat(game.graveyard(ALICE)).contains(card);

        assertNextTurns(game, turns);
        assertThat(game.winner()).isEmpty();
    }

    /**
     * Two players tie and neither has a card left for the repeat: nobody exiles a card, so nobody takes an extra turn
     * and the tie is over. The ability finishes, and the turns go on in their order.
     */
    @CardTest(table = """
            Timesifter | Hill Giant                | Lightning Elemental
            Timesifter | Forest                    | Mountain
            Timesifter | Grizzly Bears, Hill Giant | Grizzly Bears, Lightning Elemental
            """)
    @Rule({"500.7", "101.3", "609.3"})
    void timesifterEndsATieWhenNoTiedPlayerHasACardLeft(Scenario scenario, String card, String ofAlice, String ofBob) {
        var game = timesifterWithLibraries(scenario, ofAlice, ofBob);

        game.resolve();
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder(exactly(ofAlice));
        assertThat(game.exile(BOB)).containsExactlyInAnyOrder(exactly(ofBob));
        assertThat(game.library(ALICE)).isEmpty();
        assertThat(game.library(BOB)).isEmpty();
        assertThat(game.stack()).isEmpty();
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        shatter(game);
        assertThat(game.graveyard(ALICE)).contains(card);

        assertNextTurns(game, "Bob, Alice, Bob");
        assertThat(game.winner()).isEmpty();
    }

    /**
     * Three players, and some of them have no library. They exile nothing and cannot take the turn; the others compare
     * their cards as usual. A player without a card is not tied with a player who exiled a land, so the only player who
     * exiles takes the turn without a repeat, and two lands tie between their two players only.
     */
    @CardTest(table = """
            Timesifter | Grizzly Bears, Plains | Hill Giant, Plains | none | 1, 1, 0 | Bob, Bob, Carol, Alice
            Timesifter | none | Forest, Plains | Eager Cadet, Plains | 0, 1, 1 | Carol, Bob, Carol, Alice
            Timesifter | Hill Giant, Plains | none | none | 1, 0, 0 | Alice, Bob, Carol, Alice
            Timesifter | none | none | Forest, Plains | 0, 0, 1 | Carol, Bob, Carol, Alice
            Timesifter | Forest, Eager Cadet | Mountain, Island | none | 2, 2, 0 | Alice, Bob, Carol, Alice
            """)
    @Rule({"500.7", "101.3", "609.3", "202.3a"})
    void timesifterComparesThePlayersWhoExiledACardAmongThree(
            Scenario scenario, String card, String ofAlice, String ofBob, String ofCarol, String exiled, String turns) {
        var game = timesifterWithLibraries(scenario, ofAlice, ofBob, ofCarol);

        game.resolve();
        assertEachExiledFromTheTop(game, exiled, ofAlice, ofBob, ofCarol);
        shatter(game);
        assertThat(game.graveyard(ALICE)).contains(card);

        assertNextTurns(game, turns);
        assertThat(game.winner()).isEmpty();
    }

    /**
     * Three players, and Alice and Bob tie above Carol. Carol takes no part in what follows: she keeps her next card,
     * and she takes no extra turn when the tied players have no card left, although she is the only one who could exile
     * one. When only Bob has a card left, he takes the turn with a land. After a tie between all three, the repeat
     * leaves Carol out with the smallest card, and the third round decides between Alice and Bob: one extra turn in
     * all, for Bob.
     */
    @CardTest(table = """
            Timesifter | Serra Angel | Air Elemental         | Hill Giant, Craw Wurm | 1, 1, 1 | Bob, Carol, Alice, Bob
            Timesifter | Serra Angel | Air Elemental, Forest | Hill Giant, Craw Wurm | 1, 2, 1 | Bob, Bob, Carol, Alice
            Timesifter | Serra Angel, Forest | Air Elemental | Hill Giant, Craw Wurm | 2, 1, 1 | Alice, Bob, Carol
            """)
    @Rule({"500.7", "101.3", "609.3"})
    void timesifterLeavesTheLowerPlayerOutWhenTheTiedPlayersRunOut(
            Scenario scenario, String card, String ofAlice, String ofBob, String ofCarol, String exiled, String turns) {
        var game = timesifterWithLibraries(scenario, ofAlice, ofBob, ofCarol);

        game.resolve();
        assertEachExiledFromTheTop(game, exiled, ofAlice, ofBob, ofCarol);
        assertThat(game.stack()).isEmpty();
        shatter(game);
        assertThat(game.graveyard(ALICE)).contains(card);

        assertNextTurns(game, turns);
        assertThat(game.winner()).isEmpty();
    }

    /**
     * One ability gives one extra turn, however many rounds it takes. All three players tie at 4; in the repeat Alice
     * and Bob tie at 2 and Carol is out with 1, keeping her next card; the third round gives the turn to Bob, or to
     * Alice. Then the turns go on in their order, with no second extra turn for a player who tied on the way.
     */
    @CardTest(table = """
            Timesifter | Forest      | Eager Cadet | Bob, Bob, Carol, Alice, Bob
            Timesifter | Eager Cadet | Forest      | Alice, Bob, Carol, Alice, Bob
            """)
    @Rule({"500.7", "608.2c"})
    void timesifterGivesOneExtraTurnAfterSeveralTies(
            Scenario scenario, String card, String lastOfAlice, String lastOfBob, String turns) {
        var ofAlice = "Hill Giant, Grizzly Bears, " + lastOfAlice + ", Plains";
        var ofBob = "Lightning Elemental, Grizzly Bears, " + lastOfBob + ", Plains";
        var ofCarol = "Hill Giant, Eager Cadet, Craw Wurm, Plains";
        var game = timesifterWithLibraries(scenario, ofAlice, ofBob, ofCarol);

        game.resolve();
        assertExiledFromTheTop(game, ALICE, ofAlice, 3);
        assertExiledFromTheTop(game, BOB, ofBob, 3);
        assertExiledFromTheTop(game, CAROL, ofCarol, 2);
        shatter(game);
        assertThat(game.graveyard(ALICE)).contains(card);

        assertNextTurns(game, turns);
    }

    /**
     * It triggers in each upkeep, whoever controls it. Alice wins her own upkeep and takes the next turn, in whose
     * upkeep Bob wins: the third turn is his. The second card of Alice is the one that she drew.
     */
    @CardTest(TIMESIFTER)
    @Rule({"500.7", "603.2b"})
    void timesifterTriggersInEachUpkeep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.library(library("Hill Giant", "Serra Angel", "Forest")))
                .player(BOB, p -> p.battlefield(TIMESIFTER).library(library("Grizzly Bears", "Eager Cadet")))
                .startAt(BOB, END);

        game.advanceTo(UPKEEP);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        assertThat(game.stack()).containsExactly("ability of Timesifter");
        game.resolve();
        game.advanceTo(UPKEEP);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        assertThat(game.hand(ALICE)).containsExactly("Serra Angel");
        assertThat(game.stack()).containsExactly("ability of Timesifter");
        game.resolve();
        assertThat(game.exile(ALICE)).containsExactly("Hill Giant", "Forest");
        assertThat(game.exile(BOB)).containsExactly("Grizzly Bears", "Eager Cadet");
        game.advanceTo(UPKEEP);
        assertThat(game.activePlayer()).isEqualTo(BOB);
        assertThat(game.stack()).containsExactly("ability of Timesifter");
    }

    /**
     * Two Timesifters give two extra turns for one turn, and the one that was created last is taken first. The first
     * ability to resolve compares the first cards, the second one the second cards.
     */
    @CardTest(table = """
            Timesifter | Hill Giant, Forest      | Grizzly Bears, Eager Cadet | Bob, Alice, Bob, Alice
            Timesifter | Forest, Hill Giant      | Eager Cadet, Grizzly Bears | Alice, Bob, Bob, Alice
            Timesifter | Hill Giant, Eager Cadet | Grizzly Bears, Forest      | Alice, Alice, Bob, Alice
            Timesifter | Forest, Forest          | Eager Cadet, Eager Cadet   | Bob, Bob, Bob, Alice
            """)
    @Rule("500.7")
    void timesifterTwiceGivesTwoExtraTurnsMostRecentFirst(
            Scenario scenario, String card, String ofAlice, String ofBob, String turns) {
        var game = timesifter(scenario, 2, library(ofAlice.split(", ", -1)), library(ofBob.split(", ", -1)));

        game.resolve();
        game.resolve();
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder(ofAlice.split(", ", -1));
        assertThat(game.exile(BOB)).containsExactlyInAnyOrder(ofBob.split(", ", -1));
        shatter(game);
        shatter(game);
        assertThat(game.battlefield(ALICE)).doesNotContain(card);

        assertNextTurns(game, turns);
    }
}
