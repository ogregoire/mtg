package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.finding;
import static be.imgn.mtg.engine.testing.Answers.naming;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.BEGINNING_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DRAW;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

class PermanentsCardFlowTest {
    @CardTest(table = """
            Jayemdae Tome  | {C}{C}{C}{C}
            Treasure Trove | {U}{U}{U}{U}
            """)
    @Rule("121.1")
    void drawsACard(Scenario scenario, String card, String mana) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card).library("Forest", "Island").mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.library(ALICE)).containsExactly("Island");
        assertThat(game.hand(BOB)).isEmpty();
    }

    @CardTest("Jayemdae Tome")
    @Rule("118.3")
    void jayemdaeTomeTaps(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Jayemdae Tome").mana("{C}{C}{C}{C}{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Jayemdae Tome");
        assertThat(game.permanent("Jayemdae Tome")).isTapped();
        game.assertIllegal("already tapped", () -> game.activate(ALICE, "Jayemdae Tome"));
    }

    @CardTest("Treasure Trove")
    void treasureTroveWorksRepeatedly(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Treasure Trove").mana("{U}{U}{U}{U}{U}{U}{U}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Treasure Trove");
        game.activate(ALICE, "Treasure Trove");
        assertThat(game.permanent("Treasure Trove")).isUntapped();
        game.resolveStack();
        assertThat(game.hand(ALICE)).hasSize(2);
    }

    @CardTest("Spellbook")
    @Rule({"402.2", "514.1"})
    void spellbookRemovesYourMaximumHandSize(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Spellbook").hand("9 Forest"))
                .player(BOB, p -> p.hand("7 Swamp", "Shock"))
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.hand(ALICE)).hasSize(9);

        game.advanceTo(ALICE, UPKEEP, by(BOB, discarding("Shock", "Swamp")), by(BOB, ordering("1", "2")));
        assertThat(game.hand(BOB)).hasSize(7);
    }

    @CardTest(table = """
            Millstone | Alice
            Millstone | Bob
            """)
    @Rule({"701.17a", "404.3"})
    void millstoneMillsTwoCards(Scenario scenario, String card, String target) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card)
                                .library("Forest", "Island", "Swamp")
                                .mana("{C}{C}"))
                .player(BOB, p -> p.library("Mountain", "Plains", "Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, targeting(target));
        assertThat(game.permanent(card)).isTapped();
        var isAlice = "Alice".equals(target);
        game.resolve(ordering("1", "2"));
        assertThat(game.graveyard(isAlice ? ALICE : BOB))
                .containsExactlyInAnyOrder(isAlice ? "Forest" : "Mountain", isAlice ? "Island" : "Plains");
        assertThat(game.library(ALICE)).hasSize(isAlice ? 1 : 3);
        assertThat(game.library(BOB)).hasSize(isAlice ? 3 : 1);
    }

    @CardTest("Millstone")
    @Rule({"701.17b", "121.4"})
    void millstoneMillsAsMuchAsPossible(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Millstone").mana("{C}{C}"))
                .player(BOB, p -> p.library("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Millstone", targeting(BOB));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Mountain");
        assertThat(game.library(BOB)).isEmpty();
        assertThat(game.winner()).isEmpty();
    }

    @CardTest("Telepathy")
    @Rule({"402.3", "701.20a"})
    void telepathyRevealsTheHandsOfOpponents(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Forest", "Demystify").battlefield("Telepathy", "Plains"))
                .player(BOB, p -> p.hand("Shock"))
                .player(CAROL, p -> p.hand("Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.canSee(ALICE, BOB, "Shock")).isTrue();
        assertThat(game.canSee(ALICE, CAROL, "Swamp")).isTrue();
        assertThat(game.canSee(CAROL, BOB, "Shock")).isTrue();
        assertThat(game.canSee(BOB, ALICE, "Forest")).isFalse();

        game.cast(ALICE, "Demystify", paying("Plains"), targeting("Telepathy"));
        game.resolve();
        assertThat(game.canSee(ALICE, BOB, "Shock")).isFalse();
    }

    @CardTest("Phyrexian Arena")
    @Rule("503.1a")
    void phyrexianArenaWorksInYourUpkeep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Phyrexian Arena").library("Shock", "Forest"))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Phyrexian Arena");
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Fecundity")
    @Rule("603.10a")
    void fecundityLetsTheControllerOfTheCreatureDraw(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("2 Shock", "Unsummon")
                                .battlefield("Fecundity", "Eager Cadet")
                                .mana("{R}{R}{U}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Coral Eel"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Grizzly Bears"));
        game.resolve();
        game.resolve(by(BOB, accepting()));
        assertThat(game.hand(BOB)).hasSize(1);

        game.cast(ALICE, "Shock", targeting("Eager Cadet"));
        game.resolve();
        game.resolve(by(ALICE, declining()));
        assertThat(game.hand(ALICE)).containsExactly("Unsummon");

        game.cast(ALICE, "Unsummon", targeting("Coral Eel"));
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(BOB)).hasSize(2);
    }

    @CardTest("Defense Grid")
    @Rule({"118.8", "601.2f"})
    void defenseGridTaxesSpellsOnTheTurnsOfOthers(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("2 Shock")
                                .battlefield("Defense Grid", "4 Mountain")
                                .mana("{R}"))
                .player(BOB, p -> p.hand("2 Shock").battlefield("4 Swamp").mana("{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting(BOB));
        assertThat(game.mana(ALICE)).isEmpty();
        game.pass();
        game.assertIllegal("cannot pay", () -> game.cast(BOB, "Shock", targeting(ALICE)));
        game.assertIllegal("cannot pay", () -> game.cast(BOB, "Shock", paying("2 Swamp"), targeting(ALICE)));
        game.cast(BOB, "Shock", paying("3 Swamp"), targeting(ALICE));
        assertThat(game.permanent("Defense Grid")).isUntapped();
        game.resolveStack();
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(18);

        game.advanceTo(BOB, UPKEEP);
        game.pass();
        game.assertIllegal("cannot pay", () -> game.cast(ALICE, "Shock", paying("3 Mountain"), targeting(BOB)));
        game.cast(ALICE, "Shock", paying("4 Mountain"), targeting(BOB));
        assertThat(game.stack()).containsExactly("Shock");
    }

    @CardTest("Disrupting Scepter")
    @Rule({"701.9b", "602.5b"})
    void disruptingScepterMakesAPlayerDiscardDuringYourTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Disrupting Scepter", "3 Forest").hand("Island"))
                .player(BOB, p -> p.hand("Shock", "Swamp"))
                .startAt(ALICE, UPKEEP);

        game.activate(ALICE, "Disrupting Scepter", paying("3 Forest"), targeting(BOB));
        assertThat(game.permanent("Disrupting Scepter")).isTapped();
        game.resolve(by(BOB, discarding("Swamp")));
        assertThat(game.graveyard(BOB)).containsExactly("Swamp");
        assertThat(game.hand(BOB)).containsExactly("Shock");
        assertThat(game.hand(ALICE)).containsExactly("Island");
    }

    @CardTest("Disrupting Scepter")
    @Rule("602.5b")
    void disruptingScepterCannotBeUsedOnAnotherTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Disrupting Scepter", "3 Forest"))
                .player(BOB, p -> p.hand("Shock", "Swamp"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.assertIllegal(
                "this player, zone or time",
                () -> game.activate(ALICE, "Disrupting Scepter", paying("3 Forest"), targeting(BOB)));
    }

    @CardTest("Disrupting Scepter")
    void disruptingScepterCanTargetYou(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Disrupting Scepter").hand("Island").mana("{C}{C}{C}"))
                .player(BOB, p -> p.hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Disrupting Scepter", targeting(ALICE));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Island");
        assertThat(game.hand(BOB)).containsExactly("Shock");
    }

    @CardTest("Skull of Orm")
    @Rule("115.1c")
    void skullOfOrmReturnsYourEnchantment(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Skull of Orm")
                                .graveyard("Holy Strength", "Telepathy", "Grizzly Bears")
                                .mana("{C}{C}{C}{C}{C}"))
                .player(BOB, p -> p.graveyard("Choke"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Skull of Orm", targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Skull of Orm", targeting("Choke")));
        game.activate(ALICE, "Skull of Orm", targeting("Holy Strength"));
        assertThat(game.permanent("Skull of Orm")).isTapped();
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Holy Strength");
        assertThat(game.graveyard(ALICE)).containsExactly("Telepathy", "Grizzly Bears");
    }

    @CardTest("Warped Devotion")
    @Rule({"400.3", "701.9b"})
    void warpedDevotionMakesTheOwnerDiscard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Warped Devotion")
                                .hand("Unsummon", "Raise Dead", "Island")
                                .graveyard("Eager Cadet")
                                .mana("{U}{B}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Raise Dead", targeting("Eager Cadet"));
        game.resolve();
        assertThat(game.hand(ALICE)).contains("Eager Cadet");
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Unsummon", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Warped Devotion");
        game.resolve(by(BOB, discarding("Shock")));
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
        assertThat(game.hand(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Island", "Eager Cadet");
    }

    @CardTest("Warped Devotion")
    @Rule("603.10a")
    void warpedDevotionTriggersForItself(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Warped Devotion"))
                .player(BOB, p -> p.hand("Boomerang", "Shock").mana("{U}{U}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Boomerang", targeting("Warped Devotion"));
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Warped Devotion");
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Warped Devotion");
        assertThat(game.hand(BOB)).containsExactly("Shock");
    }

    @CardTest("Underworld Dreams")
    @Rule({"121.2", "603.2c"})
    void underworldDreamsPunishesEachDrawOfOpponents(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Underworld Dreams")
                                .hand("2 Inspiration")
                                .mana("{U}{U}{U}{U}{U}{U}{U}{U}"))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Inspiration", targeting(ALICE));
        game.resolve();
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Inspiration", targeting(CAROL));
        game.resolve(ordering("Underworld Dreams: 1", "Underworld Dreams: 2"));
        assertThat(game.stack()).containsExactly("ability of Underworld Dreams", "ability of Underworld Dreams");
        game.resolveStack();
        assertThat(game.life(CAROL)).isEqualTo(18);

        game.advanceTo(BOB, DRAW);
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.life(CAROL)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Underworld Dreams")
    @Rule("121.5")
    void underworldDreamsIgnoresCardsThatAreNotDrawn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Underworld Dreams"))
                .player(
                        BOB,
                        p -> p.hand("Diabolic Tutor").library("Forest", "Shock").mana("{B}{B}{B}{B}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Diabolic Tutor");
        game.resolve(finding("Shock"));
        assertThat(game.hand(BOB)).containsExactly("Shock");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Megrim")
    @Rule({"603.2c", "701.9a"})
    void megrimPunishesEachDiscardOfOpponents(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Megrim")
                                .hand("2 Mind Rot", "Forest", "Island")
                                .mana("{B}{B}{B}{B}{B}{B}"))
                .player(BOB, p -> p.hand("Shock", "Swamp", "Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mind Rot", targeting(BOB));
        game.resolve(
                by(BOB, discarding("Shock", "Plains")),
                by(BOB, ordering("1", "2")),
                ordering("Megrim: 1", "Megrim: 2"));
        assertThat(game.stack()).containsExactly("ability of Megrim", "ability of Megrim");
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(16);

        game.cast(ALICE, "Mind Rot", targeting(ALICE));
        game.resolve(ordering("1", "2"));
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Planar Portal")
    @Rule({"701.23a", "701.23d"})
    void planarPortalFindsAnyCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Planar Portal")
                                .library("Forest", "Island", "Shock", "Swamp")
                                .mana("{C}{C}{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Planar Portal");
        assertThat(game.permanent("Planar Portal")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        game.pass();
        game.assertIllegal("must choose", () -> game.pass(finding()));
        game.pass(finding("Shock"));
        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Forest", "Island", "Swamp");
    }

    @CardTest("Coastal Piracy")
    @Rule("510.2")
    void coastalPiracyDrawsForEachCreatureThatDamagesAnOpponent(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Coastal Piracy", "Hill Giant", "Grizzly Bears", "Craw Wurm"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.advanceTo(
                COMBAT_DAMAGE,
                attacking("Hill Giant", "Grizzly Bears", "Craw Wurm"),
                blocking("Horned Turtle", "Craw Wurm"),
                ordering("Coastal Piracy: 1", "Coastal Piracy: 2"));
        assertThat(game.stack()).containsExactly("ability of Coastal Piracy", "ability of Coastal Piracy");
        game.resolve(accepting());
        assertThat(game.hand(ALICE)).hasSize(1);
        game.resolve(declining());
        assertThat(game.hand(ALICE)).hasSize(1);
    }

    @CardTest("Larceny")
    @Rule({"510.2", "701.9b"})
    void larcenyMakesTheDamagedPlayerDiscardForEachCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Larceny", "Hill Giant", "Grizzly Bears", "Craw Wurm"))
                .player(BOB, p -> p.battlefield("Horned Turtle").hand("Shock", "Swamp", "Plains"))
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.advanceTo(
                COMBAT_DAMAGE,
                attacking("Hill Giant", "Grizzly Bears", "Craw Wurm"),
                blocking("Horned Turtle", "Craw Wurm"),
                ordering("Larceny: 1", "Larceny: 2"));
        assertThat(game.stack()).containsExactly("ability of Larceny", "ability of Larceny");
        game.resolve(by(BOB, discarding("Swamp")));
        assertThat(game.graveyard(BOB)).containsExactly("Horned Turtle", "Swamp");
        game.resolve(by(BOB, discarding("Shock")));
        assertThat(game.hand(BOB)).containsExactly("Plains");
    }

    @CardTest({"Coastal Piracy", "Larceny"})
    void ignoresNoncombatDamageAndTheCreaturesOfOthers(Scenario scenario, String enchantment) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(enchantment, "Anaba Shaman")
                                .hand("Island")
                                .mana("{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Anaba Shaman", targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(BOB, COMBAT_DAMAGE, attacking("Hill Giant"));
        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Howling Mine")
    @Rule({"504.1", "603.4"})
    void howlingMineGivesEachPlayerAnotherCard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Howling Mine"))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        assertThat(game.hand(BOB)).hasSize(1);
        assertThat(game.stack()).containsExactly("ability of Howling Mine");
        game.resolve();
        assertThat(game.hand(BOB)).hasSize(2);
        assertThat(game.hand(ALICE)).isEmpty();

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        assertThat(game.hand(ALICE)).hasSize(2);
        assertThat(game.hand(BOB)).hasSize(2);
    }

    @CardTest("Howling Mine")
    @Rule("603.4")
    void howlingMineDoesNotTriggerWhileTapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.tapped("Howling Mine"))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(BOB)).hasSize(1);
    }

    @CardTest("Howling Mine")
    @Rule("603.4")
    void howlingMineDoesNothingIfTappedInResponse(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Howling Mine", "Island").hand("Twiddle"))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        game.pass();
        game.cast(ALICE, "Twiddle", paying("Island"), targeting("Howling Mine"));
        game.resolve(accepting(), choosing("1"));
        assertThat(game.permanent("Howling Mine")).isTapped();
        game.resolve();
        assertThat(game.hand(BOB)).hasSize(1);
    }

    @CardTest("Howling Mine")
    @Rule({"603.4", "608.2h"})
    void howlingMineStillWorksIfItLeavesUntapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Howling Mine", "2 Mountain").hand("Shatter"))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        game.pass();
        game.cast(ALICE, "Shatter", paying("2 Mountain"), targeting("Howling Mine"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains("Howling Mine");
        game.resolve();
        assertThat(game.hand(BOB)).hasSize(2);
    }

    @CardTest("Call of the Wild")
    @Rule("701.20a")
    void callOfTheWildSummonsOrBuriesTheTopCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Call of the Wild")
                                .library("Craw Wurm", "Shock", "Island")
                                .mana("{G}{G}{G}{G}{G}{G}{G}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Call of the Wild");
        game.resolve();
        assertThat(game.permanent("Craw Wurm")).isControlledBy(ALICE).isUntapped();
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.events()).contains("Craw Wurm is revealed");

        game.activate(ALICE, "Call of the Wild");
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Shock");
        assertThat(game.library(ALICE)).containsExactly("Island");
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Mind Slash")
    @Rule({"701.9b", "602.5d", "701.20a"})
    void mindSlashLetsYouChooseTheDiscard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Mind Slash", "Eager Cadet", "Grizzly Bears")
                                .mana("{B}"))
                .player(BOB, p -> p.hand("Shock", "Swamp", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose",
                () -> game.activate(ALICE, "Mind Slash", targeting(ALICE), sacrificing("Eager Cadet")));
        game.activate(ALICE, "Mind Slash", targeting(BOB), sacrificing("Eager Cadet"));
        assertThat(game.graveyard(ALICE)).containsExactly("Eager Cadet");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve(by(ALICE, choosing("Hill Giant")));
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.hand(BOB)).containsExactly("Shock", "Swamp");
        assertThat(game.events()).contains("Shock is revealed", "Swamp is revealed", "Hill Giant is revealed");
    }

    @CardTest("Mind Slash")
    @Rule("602.5d")
    void mindSlashWorksOnlyAsASorcery(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mind Slash", "Eager Cadet", "2 Swamp"))
                .player(BOB, p -> p.hand("Shock"))
                .startAt(ALICE, UPKEEP);

        game.assertIllegal(
                "this player, zone or time", () -> game.activate(ALICE, "Mind Slash", paying("Swamp"), targeting(BOB)));
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.pass();
        game.assertIllegal(
                "this player, zone or time", () -> game.activate(ALICE, "Mind Slash", paying("Swamp"), targeting(BOB)));
    }

    @CardTest("Teferi's Puzzle Box")
    @Rule({"504.1", "121.2"})
    void teferisPuzzleBoxReplacesTheHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Teferi's Puzzle Box").hand("Demolish"))
                .player(
                        BOB,
                        p -> p.hand("Shock", "Grizzly Bears")
                                .library("Plains", "Forest", "Island", "Swamp", "Mountain"))
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        assertThat(game.hand(BOB)).containsExactly("Shock", "Grizzly Bears", "Plains");
        assertThat(game.stack()).containsExactly("ability of Teferi's Puzzle Box");
        game.resolve(by(BOB, ordering("Plains", "Shock", "Grizzly Bears")));
        assertThat(game.hand(BOB)).containsExactly("Forest", "Island", "Swamp");
        assertThat(game.library(BOB)).containsExactly("Mountain", "Plains", "Shock", "Grizzly Bears");
        assertThat(game.hand(ALICE)).containsExactly("Demolish");
    }

    @CardTest("Zur's Weirding")
    @Rule({"121.6", "614.6", "402.3"})
    void zursWeirdingLetsAnotherPlayerPayToBuryADraw(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Zur's Weirding").hand("Demolish").library("Island", "Forest"))
                .player(BOB, p -> p.hand("Swamp").library("Shock", "Grizzly Bears", "Mountain"))
                .startAt(ALICE, END);

        assertThat(game.canSee(ALICE, BOB, "Swamp")).isTrue();
        assertThat(game.canSee(BOB, ALICE, "Demolish")).isTrue();

        game.advanceTo(BOB, DRAW, by(ALICE, accepting()));
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
        assertThat(game.hand(BOB)).containsExactly("Swamp");
        assertThat(game.events()).contains("Shock is revealed").doesNotContain("Bob draws a card");

        game.advanceTo(ALICE, DRAW, by(BOB, declining()));
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.hand(ALICE)).containsExactly("Demolish", "Island");
        assertThat(game.events()).contains("Island is revealed", "Alice draws a card");
    }

    @CardTest("Zur's Weirding")
    @Rule({"121.6b", "121.2"})
    void zursWeirdingAppliesToEachDraw(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Zur's Weirding"))
                .player(
                        BOB,
                        p -> p.hand("Inspiration")
                                .library("Shock", "Grizzly Bears", "Mountain")
                                .mana("{U}{U}{U}{U}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Inspiration", targeting(BOB));
        game.resolve(by(ALICE, accepting()), by(ALICE, declining()));
        assertThat(game.graveyard(BOB)).contains("Shock");
        assertThat(game.hand(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.library(BOB)).containsExactly("Mountain");
        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Zur's Weirding")
    @Rule({"121.6a", "614.11", "614.5", "704.5b"})
    void zursWeirdingReplacesADrawFromAnEmptyLibraryThatThenLoses(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Zur's Weirding"))
                .player(BOB, p -> p.library())
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);
        game.pass();
        game.pass(by(ALICE, declining()));
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.winner()).contains(ALICE);
    }

    @CardTest("Zur's Weirding")
    @Rule({"121.6a", "614.11", "614.6", "704.5b"})
    void zursWeirdingSavesAPlayerWithAnEmptyLibraryIfAnotherPays(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Zur's Weirding"))
                .player(BOB, p -> p.library())
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW, by(ALICE, accepting()));
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.events()).doesNotContain("Bob draws a card");
        assertThat(game.winner()).isEmpty();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.winner()).isEmpty();
    }

    @CardTest("Zur's Weirding")
    @Rule({"101.4", "119.4", "608.2d"})
    void zursWeirdingAsksTheOtherPlayersInTurnOrder(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Zur's Weirding"))
                .player(BOB, p -> p.library("Shock", "Grizzly Bears"))
                .player(CAROL, p -> p.life(1))
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW, by(ALICE, accepting()));
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(CAROL)).isEqualTo(1);
        assertThat(game.graveyard(BOB)).containsExactly("Shock");

        game.advanceTo(CAROL, DRAW, by(ALICE, declining()), by(BOB, accepting()));
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.hand(CAROL)).isEmpty();
    }

    @CardTest(table = """
            Vexing Arcanix | Forest        | 20
            Vexing Arcanix | Grizzly Bears | 18
            """)
    @Rule({"201.4", "121.5"})
    void vexingArcanixAsksForTheTopCard(Scenario scenario, String artifact, String name, int life) {
        var game = scenario.player(ALICE, p -> p.battlefield(artifact).mana("{C}{C}{C}"))
                .player(BOB, p -> p.library("Forest", "Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, artifact, targeting(BOB));
        assertThat(game.permanent(artifact)).isTapped();
        game.resolve(by(BOB, naming(name)));
        var isRight = life == 20;
        assertThat(game.life(BOB)).isEqualTo(life);
        assertThat(game.hand(BOB)).hasSize(isRight ? 1 : 0);
        assertThat(game.graveyard(BOB)).hasSize(isRight ? 0 : 1);
        assertThat(game.library(BOB)).containsExactly("Island");
        assertThat(game.events()).contains("Forest is revealed");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Vexing Arcanix")
    @Rule("201.4")
    void vexingArcanixDoesNothingWithAnEmptyLibrary(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Vexing Arcanix").mana("{C}{C}{C}"))
                .player(BOB, p -> p.library())
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Vexing Arcanix", targeting(BOB));
        game.resolve(by(BOB, naming("Forest")));
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.winner()).isEmpty();
    }
}
