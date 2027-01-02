package be.imgn.mtg.engine.testing;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.spending;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/** What the framework does, and above all when it fails. */
class ScenarioTest {
    private static final String GROWTH = "Giant Growth";
    private static final String BEARS = "Grizzly Bears";
    private static final String GIANT = "Hill Giant";
    private static final String SHOCK = "Shock";

    private final Scenario scenario = new Scenario();

    private static void assertFails(String message, ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOf(AssertionError.class).hasMessageContaining(message);
    }

    private TestGame growth() {
        return scenario.player(ALICE, p -> p.hand(GROWTH).battlefield("Forest", BEARS))
                .player(BOB, p -> p.battlefield(GIANT))
                .startAt(ALICE, PRECOMBAT_MAIN);
    }

    @Test
    void playsWhatTheTestSays() {
        var game = growth();

        game.cast(ALICE, GROWTH, paying("Forest"), targeting(BEARS));
        assertThat(game.stack()).containsExactly(GROWTH);
        assertThat(game.permanent("Forest")).isTapped();
        game.resolve();

        assertThat(game.permanent(BEARS)).hasPowerToughness(5, 5).isUntapped().isControlledBy(ALICE);
        assertThat(game.graveyard(ALICE)).containsExactly(GROWTH);
        assertThat(game.events()).contains(GROWTH + " is cast", "Forest is tapped for mana");
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent(BEARS)).hasPowerToughness(2, 2);
    }

    @Test
    void failsWithoutAnAnswer() {
        var game = growth();
        assertFails(
                "does not say what Alice decides for TARGETS: [Grizzly Bears, Hill Giant]",
                () -> game.cast(ALICE, GROWTH, paying("Forest")));
        assertThat(game.hand(ALICE)).containsExactly(GROWTH);
    }

    @Test
    void failsWithAnAnswerThatNobodyNeeds() {
        var game = growth();
        assertFails(
                "Nobody had to decide this: [discarding(Forest)]",
                () -> game.cast(ALICE, GROWTH, paying("Forest"), targeting(BEARS), discarding("Forest")));
    }

    @Test
    void failsForAnIllegalAction() {
        var game = growth();
        assertThatThrownBy(() -> game.cast(ALICE, GROWTH, targeting(BEARS))).hasMessageContaining("pay");
        assertFails("no Shock in the hand of Alice", () -> game.cast(ALICE, SHOCK));
        assertFails("The stack is empty", game::resolve);
    }

    @Test
    void checksThatSomethingIsIllegal() {
        var game = growth();
        game.assertIllegal(
                "cannot choose Forest for TARGETS",
                () -> game.cast(ALICE, GROWTH, paying("Forest"), targeting("Forest")));
        assertFails(
                "another reason",
                () -> game.assertIllegal(
                        "priority", () -> game.cast(ALICE, GROWTH, paying("Forest"), targeting("Forest"))));
        assertFails(
                "There is no Forrest in the game",
                () -> game.assertIllegal(
                        "cannot choose", () -> game.cast(ALICE, GROWTH, paying("Forest"), targeting("Forrest"))));
        assertFails(
                "It is legal",
                () -> game.assertIllegal(
                        "cannot choose", () -> game.cast(ALICE, GROWTH, paying("Forest"), targeting(BEARS))));
    }

    @Test
    void acceptsAnAnswerToAQuestionWithOneAnswer() {
        var game = scenario.player(ALICE, p -> p.hand(GROWTH).mana("{G}").battlefield(BEARS))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.assertIllegal("cannot choose Bob for TARGETS", () -> game.cast(ALICE, GROWTH, targeting(BOB)));
        game.cast(ALICE, GROWTH, targeting(BEARS));
        assertThat(game.mana(ALICE)).isEmpty();
    }

    @Test
    void tellsCopiesApart() {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(GROWTH)
                                .battlefield("Forest", BEARS + "#big", BEARS + "#small")
                                .counters("#big", 1, "+1/+1"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertFails(
                "can mean several different objects",
                () -> game.cast(ALICE, GROWTH, paying("Forest"), targeting(BEARS)));
        game.cast(ALICE, GROWTH, paying("Forest"), targeting("#small"));
        game.resolve();
        assertThat(game.permanent("#small")).hasPowerToughness(5, 5);
        assertThat(game.permanent("#big")).hasPowerToughness(3, 3).hasCounters(1, "+1/+1");
    }

    @Test
    @Rule({"508.1", "509.1", "510.1"})
    void playsCombat() {
        var game = scenario.player(ALICE, p -> p.battlefield("2 " + BEARS))
                .player(BOB, p -> p.battlefield(GIANT).life(5))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.advanceTo(DECLARE_ATTACKERS, attacking("2 " + BEARS));
        assertThat(game.permanent(BEARS)).isAttacking().isTapped();
        game.advanceTo(COMBAT_DAMAGE, blocking(GIANT, BEARS));
        assertThat(game.life(BOB)).isEqualTo(3);
        assertThat(game.battlefield(ALICE)).containsExactly(BEARS);
        assertThat(game.permanent(GIANT)).hasDamage(2);
        assertFails("Nobody had to decide this", () -> game.advanceTo(UPKEEP, attacking(GIANT)));
    }

    @Test
    void findsTheWinner() {
        var game = scenario.player(ALICE, p -> p.hand(SHOCK).mana("{R}{G}"))
                .player(BOB, p -> p.life(2))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, SHOCK, targeting(BOB));
        game.resolve();
        assertThat(game.winner()).contains(ALICE);
        assertFails("The game is over", game::pass);
    }

    @Test
    void playsWithMorePlayers() {
        var game = scenario.player(ALICE).player(BOB).player(CAROL).startAt(BOB, PRECOMBAT_MAIN);
        game.advanceTo(PRECOMBAT_MAIN);
        assertThat(game.activePlayer()).isEqualTo(CAROL);
        assertThat(game.hand(CAROL)).containsExactly("Plains");
        game.concede(BOB);
        assertThat(game.winner()).isEmpty();
    }

    @Test
    void describesTheGame() {
        var game = growth();
        game.cast(ALICE, GROWTH, paying("Forest"), targeting(BEARS));
        game.resolve();
        assertThat(scenario.describe())
                .contains(
                        "Turn 3 of Alice, precombat main; priority: Alice",
                        "Alice: 20 life",
                        "Grizzly Bears 5/5",
                        "Forest, tapped",
                        "Hill Giant 3/3",
                        "Giant Growth moves from stack to graveyard");
    }

    @Test
    void describesASpellThatWasCountered() {
        var game = scenario.player(ALICE, p -> p.hand(BEARS).mana("{G}{G}"))
                .player(BOB, p -> p.hand("Remove Soul").mana("{U}{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, BEARS);
        game.pass();
        game.cast(BOB, "Remove Soul", targeting(BEARS));
        game.resolve();
        assertThat(game.events()).contains(BEARS + " is countered");
        assertThat(scenario.describe()).contains(BEARS + " is countered");
    }

    @Test
    void explainsWhatAReferenceMayBe() {
        assertThat(Reference.parse("3 Forest").toString()).isEqualTo("Forest");
        assertThat(Reference.parse("Circle of Protection: Red#one: 2"))
                .isEqualTo(new Reference(1, "Circle of Protection: Red", "one", 2));
        assertFails("refers to nothing", () -> Reference.parse(" "));
        assertFails("is not mana", () -> Labels.parseMana("{G}{2}"));
        assertThat(choosing("blue").toString()).isEqualTo("choosing(blue)");
        assertThat(accepting().toString()).isEqualTo("accepting()");
        assertThat(spending("{G}").toString()).isEqualTo("spending({G})");
    }

    private TestGame control() {
        var game = scenario.player(ALICE, p -> p.battlefield("Mindslaver", "4 Forest"))
                .player(BOB, p -> p.hand(SHOCK).battlefield("Mountain", BEARS, GIANT))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, "Mindslaver", paying("4 Forest"), targeting(BOB));
        game.resolve();
        return game;
    }

    @Test
    @Rule({"724.1", "724.3", "724.4", "724.5"})
    void letsAPlayerDecideForAPlayerWhomTheyControl() {
        var game = control();
        assertThat(game.decider(BOB)).isEqualTo(BOB);
        assertThat(game.canSee(ALICE, BOB, SHOCK)).isFalse();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.activePlayer()).isEqualTo(BOB);
        assertThat(game.decider(BOB)).isEqualTo(ALICE);
        assertThat(game.decider(ALICE)).isEqualTo(ALICE);
        assertThat(game.canSee(ALICE, BOB, SHOCK)).isTrue();
        assertThat(scenario.describe()).contains("controlled by Alice");

        game.cast(BOB, SHOCK, by(ALICE, BOB, paying("Mountain")), by(ALICE, BOB, targeting(BEARS)));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly(SHOCK, BEARS);
        game.advanceTo(COMBAT_DAMAGE, by(ALICE, attacking(GIANT)));
        assertThat(game.life(ALICE)).isEqualTo(17);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.decider(BOB)).isEqualTo(BOB);
        assertThat(game.canSee(ALICE, BOB, "Plains")).isFalse();
    }

    @Test
    @Rule("724.5")
    void failsWhenAnAnswerIsFromAPlayerWhoDoesNotDecide() {
        var game = control();
        game.advanceTo(BOB, PRECOMBAT_MAIN);

        assertFails(
                "what Alice, who controls Bob, decides for TARGETS",
                () -> game.cast(BOB, SHOCK, by(ALICE, BOB, paying("Mountain")), by(BOB, targeting(BEARS))));
        assertFails(
                "what Alice, who controls Bob, decides for TARGETS",
                () -> game.cast(BOB, SHOCK, by(ALICE, BOB, paying("Mountain")), by(ALICE, ALICE, targeting(BEARS))));
        assertFails("Nobody had to decide this", () -> game.advanceTo(ALICE, UPKEEP, by(BOB, attacking(GIANT))));
        assertThat(game.hand(BOB)).contains(SHOCK);
    }
}
