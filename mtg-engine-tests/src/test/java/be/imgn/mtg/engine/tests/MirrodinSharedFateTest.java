package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.DRAW;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** Shared Fate: cards that are exiled face down instead of drawn, and played from exile. */
class MirrodinSharedFateTest {
    private static final String TOO_EARLY = "cannot do this now";

    @CardTest("Shared Fate")
    @Rule({"406.3", "607.2b", "614.1a"})
    void sharedFateExilesTheTopCardOfAnOpponentFaceDownInsteadOfADraw(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Shared Fate").library("Plains", "Island"))
                .player(BOB, p -> p.library("Shock", "Forest"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(DRAW);

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactly("Plains", "Island");
        assertThat(game.library(BOB)).containsExactly("Forest");
        assertThat(game.exile(BOB)).containsExactly("Shock");
        assertThat(game.events()).doesNotContain("Alice draws a card");
        // Only the player who exiled the card may look at it, not even its owner.
        assertThat(game.canSeeInExile(ALICE, "Shock")).isTrue();
        assertThat(game.canSeeInExile(BOB, "Shock")).isFalse();
    }

    @CardTest("Shared Fate")
    @Rule({"614.1a", "607.2b"})
    void sharedFateReplacesTheDrawsOfEveryPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Shared Fate").library("Plains", "Island"))
                .player(BOB, p -> p.library("Shock", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(BOB, DRAW);

        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.library(BOB)).containsExactly("Shock", "Forest");
        assertThat(game.exile(ALICE)).containsExactly("Plains");
        assertThat(game.canSeeInExile(BOB, "Plains")).isTrue();
        assertThat(game.canSeeInExile(ALICE, "Plains")).isFalse();
        // Each player plays only the cards that they exiled.
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.playFromExile(BOB, "Plains");
        assertThat(game.battlefield(BOB)).containsExactly("Plains");
    }

    @CardTest("Shared Fate")
    @Rule({"305.1", "305.2b", "406.3a"})
    void sharedFateLetsThePlayerPlayAnExiledLandAsTheirLandOfTheTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Shared Fate").hand("Plains").library("Island"))
                .player(BOB, p -> p.library("Forest", "Shock"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(DRAW);
        // A land is played during a main phase only, from exile as from the hand.
        game.assertIllegal(TOO_EARLY, () -> game.playFromExile(ALICE, "Forest"));
        game.advanceTo(PRECOMBAT_MAIN);
        game.playFromExile(ALICE, "Forest");

        assertThat(game.battlefield(ALICE)).containsExactly("Shared Fate", "Forest");
        assertThat(game.exile(BOB)).isEmpty();
        // It was the land of this turn.
        game.assertIllegal(TOO_EARLY, () -> game.play(ALICE, "Plains"));
    }

    @CardTest("Shared Fate")
    @Rule({"406.3a", "601.2a", "601.2h", "601.3"})
    void sharedFateLetsThePlayerCastAnExiledSpellForItsCost(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Shared Fate", "Mountain"))
                .player(BOB, p -> p.library("Shock", "Forest"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(DRAW);
        game.castFromExile(ALICE, "Shock", paying("Mountain"), targeting(BOB));

        assertThat(game.stack()).containsExactly("Shock");
        assertThat(game.permanent("Mountain")).isTapped();
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);
        // The card goes to the graveyard of its owner.
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    @CardTest("Shared Fate")
    @Rule({"117.1a", "110.2a", "601.3"})
    void sharedFateKeepsTheTimingOfTheExiledCard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Shared Fate", "Forest#1", "Forest#2"))
                .player(BOB, p -> p.library("Grizzly Bears", "Shock"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(DRAW);
        game.assertIllegal(TOO_EARLY, () -> game.castFromExile(ALICE, "Grizzly Bears", paying("#1", "#2")));
        game.advanceTo(PRECOMBAT_MAIN);
        game.castFromExile(ALICE, "Grizzly Bears", paying("#1", "#2"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE);
        assertThat(game.exile(BOB)).isEmpty();
    }

    @CardTest("Shared Fate")
    @Rule({"406.3b", "607.2b"})
    void sharedFateLetsNobodyPlayWhatAnotherPlayerExiled(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Shared Fate").library("Island", "Swamp"))
                .player(BOB, p -> p.library("Forest", "Shock"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(BOB, PRECOMBAT_MAIN);

        assertThat(game.exile(BOB)).containsExactly("Forest");
        assertThat(game.exile(ALICE)).containsExactly("Island");
        // The Forest is Bob's own card, but Alice exiled it.
        game.assertIllegal(TOO_EARLY, () -> game.playFromExile(BOB, "Forest"));
        game.playFromExile(BOB, "Island");
        assertThat(game.battlefield(BOB)).containsExactly("Island");
    }

    @CardTest("Shared Fate")
    @Rule({"102.2", "608.2d"})
    void sharedFateLetsThePlayerChooseWhichOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Shared Fate").library("Plains"))
                .player(BOB, p -> p.library("Shock", "Forest"))
                .player(CAROL, p -> p.library("Swamp", "Island"))
                .startAt(ALICE, UPKEEP);

        game.assertIllegal("cannot choose", () -> game.advanceTo(DRAW, choosing("Plains")));
        game.advanceTo(DRAW, choosing("Swamp"));

        assertThat(game.exile(CAROL)).containsExactly("Swamp");
        assertThat(game.library(BOB)).containsExactly("Shock", "Forest");
        assertThat(game.library(ALICE)).containsExactly("Plains");
        assertThat(game.canSeeInExile(ALICE, "Swamp")).isTrue();
        assertThat(game.canSeeInExile(BOB, "Swamp")).isFalse();
        assertThat(game.canSeeInExile(CAROL, "Swamp")).isFalse();
    }

    @CardTest("Shared Fate")
    @Rule({"614.6", "614.11"})
    void sharedFateReplacesTheDrawEvenWhenNoOpponentHasACard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Shared Fate").library("Plains"))
                .player(BOB, p -> p.library())
                .startAt(ALICE, UPKEEP);

        game.advanceTo(PRECOMBAT_MAIN);

        // The draw is replaced although nothing can be exiled: Alice does not draw from her own library.
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactly("Plains");
        assertThat(game.exile(BOB)).isEmpty();
    }

    @CardTest("Shared Fate")
    @Rule({"104.3c", "614.11", "704.5b"})
    void sharedFateKeepsAPlayerWithAnEmptyLibraryFromLosing(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Shared Fate").library())
                .player(BOB, p -> p.library("Forest"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(PRECOMBAT_MAIN);

        assertThat(game.exile(BOB)).containsExactly("Forest");
        assertThat(game.winner()).isEmpty();
        // Bob has no card left either, and exiles nothing instead of drawing.
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.winner()).isEmpty();
    }

    @CardTest("Shared Fate")
    @Rule({"121.2", "614.11a"})
    void sharedFateReplacesEachDrawOfSeveral(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Shared Fate").hand("Inspiration").mana("{U}{U}{U}{U}"))
                .player(BOB, p -> p.library("Shock", "Forest", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Inspiration", targeting(ALICE));
        game.resolve();

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.exile(BOB)).containsExactly("Shock", "Forest");
        assertThat(game.library(BOB)).containsExactly("Swamp");
    }

    @CardTest("Shared Fate")
    @Rule({"406.3", "607.2b"})
    void sharedFateThatLeftLetsThePlayerLookButNotPlay(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Shared Fate").library("Island", "Swamp"))
                .player(BOB, p -> p.hand("Demystify").battlefield("Plains").library("Forest", "Shock"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(DRAW);
        game.pass();
        game.cast(BOB, "Demystify", paying("Plains"), targeting("Shared Fate"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Shared Fate");
        // A player who was allowed to look at a card exiled face down may go on looking at it.
        assertThat(game.canSeeInExile(ALICE, "Forest")).isTrue();
        assertThat(game.canSeeInExile(BOB, "Forest")).isFalse();
        game.advanceTo(PRECOMBAT_MAIN);
        game.assertIllegal(TOO_EARLY, () -> game.playFromExile(ALICE, "Forest"));
        assertThat(game.exile(BOB)).containsExactly("Forest");
        // Cards are drawn again.
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.hand(BOB)).containsExactly("Shock");
    }

    @CardTest("Shared Fate")
    @Rule({"400.7", "607.2b"})
    void sharedFateDoesNotLetPlayWhatAnotherSharedFateExiled(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(
                                        "Shared Fate#old", "Island#1", "Island#2", "Island#3", "Island#4", "Island#5")
                                .hand("Shared Fate#new"))
                .player(BOB, p -> p.hand("Demystify").battlefield("Plains").library("Forest", "Shock"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(DRAW);
        game.pass();
        game.cast(BOB, "Demystify", paying("Plains"), targeting("#old"));
        game.resolve();
        game.advanceTo(PRECOMBAT_MAIN);
        game.cast(ALICE, "#new", paying("#1", "#2", "#3", "#4", "#5"));
        game.resolve();

        assertThat(game.battlefield(ALICE)).contains("Shared Fate#new");
        game.assertIllegal(TOO_EARLY, () -> game.playFromExile(ALICE, "Forest"));
        assertThat(game.canSeeInExile(ALICE, "Forest")).isTrue();
    }

    @CardTest("Shared Fate")
    @Rule({"607.2b", "616.1", "616.1f"})
    void sharedFateReplacesADrawOnlyOnceWhenThereAreTwo(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Shared Fate#one", "Shared Fate#two", "Mountain"))
                .player(BOB, p -> p.hand("Demystify").battlefield("Plains").library("Shock", "Forest"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(DRAW, choosing("#one"));

        assertThat(game.exile(BOB)).containsExactly("Shock");
        assertThat(game.library(BOB)).containsExactly("Forest");
        // Each Shared Fate tracks only the cards that it exiled.
        game.pass();
        game.cast(BOB, "Demystify", paying("Plains"), targeting("#one"));
        game.resolve();
        game.assertIllegal(TOO_EARLY, () -> game.castFromExile(ALICE, "Shock", paying("Mountain"), targeting(BOB)));
    }
}
