package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** The card of Mirrodin that lets a player control another player: Mindslaver. */
class MirrodinPlayerControlTest {
    private static final String MINDSLAVER = "Mindslaver";
    private static final String LANDS = "4 Forest";
    private static final String FIRST = "Mindslaver#first";
    private static final String SECOND = "Mindslaver#second";
    private static final String ISLANDS = "4 Island";
    private static final String NO_PRIORITY = "does not have priority";

    @CardTest(MINDSLAVER)
    @Rule({"602.2b", "724.1", "724.3", "724.5", "724.5a"})
    void mindslaverLetsItsControllerDecideForTheTargetDuringThatPlayersNextTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Shock").battlefield(MINDSLAVER, LANDS, "Mountain"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, MINDSLAVER, paying(LANDS), targeting(BOB));
        assertThat(game.graveyard(ALICE)).containsExactly(MINDSLAVER);
        game.resolve();
        assertThat(game.decider(BOB)).isEqualTo(BOB);

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.activePlayer()).isEqualTo(BOB);
        assertThat(game.decider(BOB)).isEqualTo(ALICE);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB);
        // Alice has Bob cast his Shock, paid with his Mountain, at his own creature.
        game.assertIllegal(NO_PRIORITY, () -> game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB)));
        game.cast(BOB, "Shock", by(ALICE, BOB, paying("Mountain")), by(ALICE, BOB, targeting("Grizzly Bears")));
        assertThat(game.onStack("Shock")).isControlledBy(BOB);
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Shock", "Grizzly Bears");
        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.battlefield(ALICE)).doesNotContain("Grizzly Bears");

        // The effect is over when the next turn begins, and it does not come back.
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.decider(BOB)).isEqualTo(BOB);
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.decider(BOB)).isEqualTo(BOB);
    }

    /** Activated in the turn of the target: that turn goes on as it was, and the next one of that player is the one. */
    @CardTest(MINDSLAVER)
    @Rule("724.1")
    void mindslaverActivatedInTheTurnOfTheTargetWorksInTheirNextTurnOnly(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(MINDSLAVER, LANDS))
                .player(BOB)
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.activate(ALICE, MINDSLAVER, paying(LANDS), targeting(BOB));
        game.resolve();
        assertThat(game.activePlayer()).isEqualTo(BOB);
        assertThat(game.decider(BOB)).isEqualTo(BOB);
        game.advanceTo(BOB, END);
        assertThat(game.decider(BOB)).isEqualTo(BOB);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.decider(BOB)).isEqualTo(BOB);
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.decider(BOB)).isEqualTo(ALICE);
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.decider(BOB)).isEqualTo(BOB);
    }

    /**
     * Each player's costs are paid with that player's resources: Alice cannot tap her Mountain for the Shock of Bob,
     * nor his Mountain for her own Shock.
     */
    @CardTest(MINDSLAVER)
    @Rule({"724.3", "724.5", "601.2h"})
    void mindslaverDoesNotLetItsControllerPayForTheOtherPlayerNorWithTheirLands(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Shock").battlefield(MINDSLAVER, LANDS, "Mountain#hers"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain#his"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, MINDSLAVER, paying(LANDS), targeting(BOB));
        game.resolve();
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.decider(BOB)).isEqualTo(ALICE);

        game.assertIllegal(
                "cannot choose #hers for MANA_ABILITY",
                () -> game.cast(BOB, "Shock", by(ALICE, BOB, paying("#hers")), by(ALICE, BOB, targeting(ALICE))));
        assertThat(game.permanent("#hers")).isUntapped();
        assertThat(game.hand(BOB)).contains("Shock");
        game.cast(BOB, "Shock", by(ALICE, BOB, paying("#his")), by(ALICE, BOB, targeting(BOB)));
        assertThat(game.permanent("#his")).isTapped();
        assertThat(game.permanent("#hers")).isUntapped();
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);

        // Alice has priority after Bob passes, and her own spell needs her own mana.
        game.advanceTo(BOB, POSTCOMBAT_MAIN);
        game.pass();
        game.assertIllegal(
                "cannot choose #his for MANA_ABILITY",
                () -> game.cast(ALICE, "Shock", by(ALICE, paying("#his")), by(ALICE, targeting(BOB))));
        game.cast(ALICE, "Shock", by(ALICE, paying("#hers")), by(ALICE, targeting(BOB)));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest(MINDSLAVER)
    @Rule({"400.2", "724.4"})
    void mindslaverShowsTheHandOfTheControlledPlayerDuringThatTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Hill Giant").battlefield(MINDSLAVER, LANDS))
                .player(BOB, p -> p.hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, MINDSLAVER, paying(LANDS), targeting(BOB));
        game.resolve();
        assertThat(game.canSee(ALICE, BOB, "Shock")).isFalse();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.canSee(ALICE, BOB, "Shock")).isTrue();
        assertThat(game.canSee(BOB, BOB, "Shock")).isTrue();
        assertThat(game.canSee(BOB, ALICE, "Hill Giant")).isFalse();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.canSee(ALICE, BOB, "Shock")).isFalse();
    }

    @CardTest(MINDSLAVER)
    @Rule({"508.1", "509.1", "724.5", "724.8"})
    void mindslaverLetsItsControllerDeclareTheAttackAndStillBlockForThemselves(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(MINDSLAVER, LANDS, "Hill Giant"))
                .player(BOB, p -> p.battlefield("2 Grizzly Bears"))
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, MINDSLAVER, paying(LANDS), targeting(BOB));
        game.resolve();

        // Alice sends one of Bob's creatures at Carol and the other one into her own blocker.
        game.advanceTo(
                BOB,
                COMBAT_DAMAGE,
                by(ALICE, BOB, attacking(CAROL, "Grizzly Bears")),
                by(ALICE, BOB, attacking(ALICE, "Grizzly Bears")),
                by(ALICE, ALICE, blocking("Hill Giant", "Grizzly Bears")));

        assertThat(game.life(CAROL)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
    }

    @CardTest(MINDSLAVER)
    @Rule({"514.1", "724.1"})
    void mindslaverLastsThroughTheCleanupStep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(MINDSLAVER, LANDS))
                .player(BOB, p -> p.hand("6 Grizzly Bears", "Hill Giant").library("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, MINDSLAVER, paying(LANDS), targeting(BOB));
        game.resolve();

        // Bob draws an eighth card, and Alice chooses what he discards at the end of his turn.
        game.advanceTo(ALICE, UPKEEP, by(ALICE, BOB, discarding("Hill Giant")));

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.hand(BOB)).contains("Shock").hasSize(7);
    }

    @CardTest(MINDSLAVER)
    @Rule({"104.3a", "724.6"})
    void mindslaverDoesNotKeepTheControlledPlayerFromConceding(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(MINDSLAVER, LANDS))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, MINDSLAVER, paying(LANDS), targeting(BOB));
        game.resolve();
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.decider(BOB)).isEqualTo(ALICE);

        game.concede(BOB);

        assertThat(game.winner()).contains(ALICE);
    }

    @CardTest(MINDSLAVER)
    @Rule("724.1a")
    void mindslaverThatResolvesLastIsTheOneThatWorks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FIRST, LANDS))
                .player(BOB)
                .player(CAROL, p -> p.battlefield(SECOND, ISLANDS))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, FIRST, paying(LANDS), targeting(BOB));
        game.resolve();
        game.pass();
        game.pass();
        game.activate(CAROL, SECOND, paying(ISLANDS), targeting(BOB));
        game.resolve();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.decider(BOB)).isEqualTo(CAROL);
        game.advanceTo(CAROL, UPKEEP);
        assertThat(game.decider(BOB)).isEqualTo(BOB);
        assertThat(game.decider(CAROL)).isEqualTo(CAROL);
    }

    @CardTest(MINDSLAVER)
    @Rule({"724.1a", "724.9"})
    void mindslaverCanTargetItsControllerWhoThenDecidesAsNormal(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FIRST, LANDS))
                .player(BOB, p -> p.hand("Shock").battlefield(SECOND, ISLANDS, "Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, FIRST, paying(LANDS), targeting(BOB));
        game.resolve();
        game.pass();
        // Bob's own effect on himself is the last one, so it replaces that of Alice.
        game.activate(BOB, SECOND, paying(ISLANDS), targeting(BOB));
        game.resolve();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.decider(BOB)).isEqualTo(BOB);
        game.cast(BOB, "Shock", by(BOB, paying("Mountain")), by(BOB, targeting(ALICE)));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);
    }
}
