package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.producing;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.spending;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** The cards of Mirrodin that add mana. */
class MirrodinManaTest {
    // The Myr

    @CardTest(table = """
            Copper Myr | {G}
            Gold Myr   | {W}
            Iron Myr   | {R}
            Leaden Myr | {B}
            Silver Myr | {U}
            """)
    @Rule({"605.1a", "605.3b"})
    void myrTapsForItsMana(Scenario scenario, String card, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card);

        assertThat(game.mana(ALICE)).isEqualTo(mana);
        assertThat(game.mana(BOB)).isEmpty();
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(card)).isTapped();
        game.assertIllegal("already tapped", () -> game.activate(ALICE, card));
    }

    @CardTest(table = """
            Copper Myr
            Gold Myr
            Iron Myr
            Leaden Myr
            Silver Myr
            """)
    @Rule({"302.6", "105.2c"})
    void myrIsAColorlessArtifactCreatureThatWaitsATurn(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana("{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.permanent(card))
                .hasPowerToughness(1, 1)
                .hasExactTypes("artifact", "creature", "myr")
                .hasExactColors()
                .hasAbilities(1)
                .isUntapped();
        game.assertIllegal("is new under the control", () -> game.activate(ALICE, card));

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, card);
        assertThat(game.permanent(card)).isTapped();
    }

    @CardTest("Copper Myr")
    @Rule({"601.2g", "605.3a"})
    void myrPaysForASpell(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Grizzly Bears").battlefield("Copper Myr", "Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears", paying("Copper Myr", "Forest"));

        assertThat(game.permanent("Copper Myr")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.stack()).containsExactly("Grizzly Bears");
    }

    @CardTest("Iron Myr")
    @Rule("500.5")
    void myrManaIsLostAtTheEndOfTheStep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Iron Myr"))
                .player(BOB)
                .startAt(ALICE, UPKEEP);

        game.activate(ALICE, "Iron Myr");
        assertThat(game.mana(ALICE)).isEqualTo("{R}");

        game.advanceTo(PRECOMBAT_MAIN);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent("Iron Myr")).isTapped();
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    // Gilded Lotus

    @CardTest(table = """
            Gilded Lotus | white | {W}{W}{W}
            Gilded Lotus | blue  | {U}{U}{U}
            Gilded Lotus | black | {B}{B}{B}
            Gilded Lotus | red   | {R}{R}{R}
            Gilded Lotus | green | {G}{G}{G}
            """)
    @Rule({"105.4", "605.3b"})
    void gildedLotusAddsThreeManaOfOneColor(Scenario scenario, String card, String color, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, producing(color));

        assertThat(game.mana(ALICE)).isEqualTo(mana);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(card)).isTapped();
        game.assertIllegal("already tapped", () -> game.activate(ALICE, card, producing(color)));
    }

    @CardTest("Gilded Lotus")
    @Rule("105.4")
    void gildedLotusDoesNotAddColorlessMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Gilded Lotus"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Gilded Lotus", producing("colorless")));
        assertThat(game.permanent("Gilded Lotus")).isUntapped();
        assertThat(game.mana(ALICE)).isEmpty();
    }

    /** Rule 302.6 is about creatures: an artifact that is not one taps the turn it enters, and it enters untapped. */
    @CardTest("Gilded Lotus")
    @Rule({"302.6", "110.5b"})
    void gildedLotusTapsTheTurnItEnters(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Gilded Lotus").mana("{C}{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Gilded Lotus");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent("Gilded Lotus")).isUntapped().hasExactColors().hasExactTypes("artifact");

        game.activate(ALICE, "Gilded Lotus", producing("blue"));
        assertThat(game.mana(ALICE)).isEqualTo("{U}{U}{U}");
    }

    @CardTest("Gilded Lotus")
    @Rule({"601.2g", "106.4"})
    void gildedLotusPaysForASpellAndTheRestStays(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Grizzly Bears").battlefield("Gilded Lotus"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears", paying("Gilded Lotus"), producing("green"));

        assertThat(game.stack()).containsExactly("Grizzly Bears");
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
    }

    // The Talismans

    @CardTest(table = """
            Talisman of Dominance
            Talisman of Impulse
            Talisman of Indulgence
            Talisman of Progress
            Talisman of Unity
            """)
    @Rule({"605.3b", "107.4c"})
    void talismanAddsColorlessManaWithoutDamage(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card + ": 1");

        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(card)).isTapped();
        game.assertIllegal("already tapped", () -> game.activate(ALICE, card + ": 1"));
    }

    @CardTest(table = """
            Talisman of Dominance  | blue  | {U} | black | {B}
            Talisman of Impulse    | red   | {R} | green | {G}
            Talisman of Indulgence | black | {B} | red   | {R}
            Talisman of Progress   | white | {W} | blue  | {U}
            Talisman of Unity      | green | {G} | white | {W}
            """)
    @Rule({"405.6c", "120.3a", "605.3b"})
    void talismanAddsOneOfTwoColorsAndDamagesItsController(
            Scenario scenario, String card, String first, String firstMana, String second, String secondMana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card + "#one"))
                .player(BOB, p -> p.battlefield(card + "#two"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card + "#one: 2", producing(first));
        assertThat(game.mana(ALICE)).isEqualTo(firstMana);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(card + "#one")).isTapped();
        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.events()).contains(card + "#one deals 1 damage to Alice");

        game.pass();
        game.activate(BOB, card + "#two: 2", producing(second));
        assertThat(game.mana(BOB)).isEqualTo(secondMana);
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.life(ALICE)).isEqualTo(19);
    }

    @CardTest(table = """
            Talisman of Dominance  | white | red   | green
            Talisman of Impulse    | white | blue  | black
            Talisman of Indulgence | white | blue  | green
            Talisman of Progress   | black | red   | green
            Talisman of Unity      | blue  | black | red
            """)
    @Rule("605.3b")
    void talismanAddsNoOtherColor(Scenario scenario, String card, String other1, String other2, String other3) {
        var game = scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        for (var color : new String[] {other1, other2, other3, "colorless"}) {
            game.assertIllegal("cannot choose", () -> game.activate(ALICE, card + ": 2", producing(color)));
        }
        assertThat(game.permanent(card)).isUntapped();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.mana(ALICE)).isEmpty();
    }

    /** Only one of the two abilities is activated: the Talisman is tapped by the first one. */
    @CardTest("Talisman of Dominance")
    @Rule("602.2")
    void talismanTapsForOneAbilityOnly(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Talisman of Dominance"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Talisman of Dominance: 1");
        game.assertIllegal("already tapped", () -> game.activate(ALICE, "Talisman of Dominance: 2", producing("blue")));
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** The Talisman deals damage; it is not a loss of life, so an effect that prevents damage stops it. */
    @CardTest("Talisman of Progress")
    @Rule({"615.1", "120.3a"})
    void talismanDamageCanBePrevented(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Talisman of Progress", "Urza's Armor"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Talisman of Progress: 2", producing("white"));

        assertThat(game.mana(ALICE)).isEqualTo("{W}");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Talisman of Impulse")
    @Rule({"601.2g", "405.6c"})
    void talismanDamagesWhilePayingForASpell(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Shock").battlefield("Talisman of Impulse"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Talisman of Impulse: 2"), producing("red"), targeting(BOB));
        assertThat(game.stack()).containsExactly("Shock");
        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.mana(ALICE)).isEmpty();

        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(19);
    }

    @CardTest("Talisman of Unity")
    @Rule({"704.5a", "120.3a"})
    void talismanKillsItsControllerAtOneLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Talisman of Unity").life(1))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Talisman of Unity: 2", producing("green"));

        assertThat(game.events()).contains("Talisman of Unity deals 1 damage to Alice");
        assertThat(game.winner()).contains(BOB);
    }

    @CardTest(table = """
            Talisman of Dominance
            Talisman of Impulse
            Talisman of Indulgence
            Talisman of Progress
            Talisman of Unity
            """)
    @Rule({"302.6", "110.5b"})
    void talismanTapsTheTurnItEnters(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana("{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent(card))
                .isUntapped()
                .hasExactColors()
                .hasExactTypes("artifact")
                .hasAbilities(2);

        game.activate(ALICE, card + ": 1");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
    }

    // Chromatic Sphere

    /**
     * Ruling of 2026-08-05: the ability is not a mana ability, because drawing moves a card from a library. It uses the
     * stack, and the color is chosen as it resolves.
     */
    @CardTest(table = """
            Chromatic Sphere | white | {W}
            Chromatic Sphere | blue  | {U}
            Chromatic Sphere | black | {B}
            Chromatic Sphere | red   | {R}
            Chromatic Sphere | green | {G}
            """)
    @Rule({"605.1a", "602.2", "121.1", "701.21a"})
    void chromaticSphereAddsOneManaOfAnyColorAndDraws(Scenario scenario, String card, String color, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Forest").library("Hill Giant", "Shock"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, paying("Forest"));
        assertThat(game.stack()).containsExactly("ability of Chromatic Sphere");
        assertThat(game.graveyard(ALICE)).containsExactly("Chromatic Sphere");
        assertThat(game.battlefield(ALICE)).containsExactly("Forest");
        assertThat(game.permanent("Forest")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();

        game.resolve(producing(color));
        assertThat(game.mana(ALICE)).isEqualTo(mana);
        assertThat(game.hand(ALICE)).containsExactly("Hill Giant");
        assertThat(game.library(ALICE)).containsExactly("Shock");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Chromatic Sphere")
    @Rule("105.4")
    void chromaticSphereDoesNotAddColorlessMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Chromatic Sphere").mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Chromatic Sphere");
        game.assertIllegal("cannot choose", () -> game.resolve(producing("colorless")));
    }

    /** Ruling of 2026-08-05: it can't be activated in the middle of paying for a cost. */
    @CardTest("Chromatic Sphere")
    @Rule({"605.1a", "601.2g"})
    void chromaticSphereDoesNotPayForASpellWhileItIsCast(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shock").battlefield("Chromatic Sphere").mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot pay",
                () -> game.cast(ALICE, "Shock", paying("Chromatic Sphere"), producing("red"), targeting(BOB)));
        assertThat(game.battlefield(ALICE)).containsExactly("Chromatic Sphere");
        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
    }

    /** The mana that it added before pays for a spell that is cast afterwards. */
    @CardTest("Chromatic Sphere")
    @Rule("106.4")
    void chromaticSphereManaPaysForALaterSpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shock").battlefield("Chromatic Sphere").mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Chromatic Sphere");
        game.resolve(producing("red"));
        game.cast(ALICE, "Shock", targeting(BOB));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
    }

    /** Ruling of 2026-08-05: players can respond to it. "Only as an instant" needs priority and nothing more. */
    @CardTest("Chromatic Sphere")
    @Rule({"602.5e", "304.5", "605.1"})
    void chromaticSphereIsActivatedInResponseOnAnotherTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Chromatic Sphere", "Mountain").library("Craw Wurm"))
                .player(BOB, p -> p.hand("Grizzly Bears", "Shock").mana("{C}{G}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears", spending("{G}{C}"));
        game.pass();
        game.activate(ALICE, "Chromatic Sphere", paying("Mountain"));
        assertThat(game.stack()).containsExactly("ability of Chromatic Sphere", "Grizzly Bears");

        game.pass();
        game.cast(BOB, "Shock", targeting(ALICE));
        assertThat(game.stack()).containsExactly("Shock", "ability of Chromatic Sphere", "Grizzly Bears");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);

        game.resolve(producing("white"));
        assertThat(game.mana(ALICE)).isEqualTo("{W}");
        assertThat(game.hand(ALICE)).containsExactly("Craw Wurm");
        assertThat(game.stack()).containsExactly("Grizzly Bears");
    }

    @CardTest("Chromatic Sphere")
    @Rule({"601.2h", "602.2b"})
    void chromaticSphereNeedsItsWholeCost(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Chromatic Sphere#ready").tapped("Chromatic Sphere#used"))
                .player(BOB, p -> p.battlefield("Chromatic Sphere#other").mana("{C}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "#ready"));
        game.assertIllegal("already tapped", () -> game.activate(ALICE, "#used"));
        assertThat(game.battlefield(ALICE)).hasSize(2);
        assertThat(game.graveyard(ALICE)).isEmpty();

        game.pass();
        game.activate(BOB, "#other");
        assertThat(game.mana(BOB)).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Chromatic Sphere#other");
    }

    @CardTest("Chromatic Sphere")
    @Rule("500.5")
    void chromaticSphereManaIsLostAtTheEndOfTheStepButNotTheCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Chromatic Sphere").mana("{C}").library("Hill Giant", "Shock"))
                .player(BOB)
                .startAt(ALICE, UPKEEP);

        game.activate(ALICE, "Chromatic Sphere");
        game.resolve(producing("black"));
        assertThat(game.mana(ALICE)).isEqualTo("{B}");

        game.advanceTo(PRECOMBAT_MAIN);
        assertThat(game.mana(ALICE)).isEmpty();
        // One card from the Sphere, one from the draw step.
        assertThat(game.hand(ALICE)).containsExactly("Hill Giant", "Shock");
    }

    // Glimmervoid

    @CardTest(table = """
            Glimmervoid | white | {W}
            Glimmervoid | blue  | {U}
            Glimmervoid | black | {B}
            Glimmervoid | red   | {R}
            Glimmervoid | green | {G}
            """)
    @Rule({"105.4", "605.3b"})
    void glimmervoidAddsOneManaOfAnyColor(Scenario scenario, String card, String color, String mana) {
        var game = scenario.player(ALICE, p -> p.hand(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, card);
        assertThat(game.permanent(card)).isUntapped().hasExactColors().hasExactTypes("land");
        assertThat(game.stack()).isEmpty();

        game.activate(ALICE, card, producing(color));
        assertThat(game.mana(ALICE)).isEqualTo(mana);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(card)).isTapped();
        game.assertIllegal("already tapped", () -> game.activate(ALICE, card, producing(color)));
    }

    @CardTest("Glimmervoid")
    @Rule("105.4")
    void glimmervoidDoesNotAddColorlessMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Glimmervoid"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Glimmervoid", producing("colorless")));
    }

    @CardTest("Glimmervoid")
    @Rule({"603.4", "701.21a", "513.1"})
    void glimmervoidIsSacrificedAtTheEndStepWithoutAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Glimmervoid", "Forest", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, POSTCOMBAT_MAIN);

        assertThat(game.stack()).isEmpty();
        game.advanceTo(END);
        assertThat(game.stack()).containsExactly("ability of Glimmervoid");
        assertThat(game.battlefield(ALICE)).containsExactly("Glimmervoid", "Forest", "Grizzly Bears");

        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Forest", "Grizzly Bears");
        assertThat(game.graveyard(ALICE)).containsExactly("Glimmervoid");
    }

    /** It still taps for mana in the turn in which it will be sacrificed, and in response to its own ability. */
    @CardTest("Glimmervoid")
    @Rule({"605.3a", "113.7a"})
    void glimmervoidTapsForManaInResponseToItsSacrifice(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Glimmervoid"))
                .player(BOB)
                .startAt(ALICE, POSTCOMBAT_MAIN);

        game.advanceTo(END);
        game.activate(ALICE, "Glimmervoid", producing("red"));
        assertThat(game.mana(ALICE)).isEqualTo("{R}");
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Glimmervoid");
        assertThat(game.mana(ALICE)).isEqualTo("{R}");
    }

    @CardTest(table = """
            Glimmervoid | Gilded Lotus
            Glimmervoid | Copper Myr
            Glimmervoid | Talisman of Unity
            """)
    @Rule("603.4")
    void glimmervoidStaysWithAnArtifact(Scenario scenario, String card, String artifact) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).tapped(artifact))
                .player(BOB)
                .startAt(ALICE, POSTCOMBAT_MAIN);

        game.advanceTo(END);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(BOB, END);
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly(card, artifact);
    }

    /** "You control no artifacts": the artifacts of another player do not keep it. */
    @CardTest("Glimmervoid")
    @Rule("603.4")
    void glimmervoidIsNotKeptByTheArtifactOfAnotherPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Glimmervoid#alice"))
                .player(BOB, p -> p.battlefield("Gilded Lotus", "Glimmervoid#bob"))
                .startAt(ALICE, POSTCOMBAT_MAIN);

        game.advanceTo(END);
        assertThat(game.stack()).containsExactly("ability of Glimmervoid");
        game.resolve();

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Glimmervoid#alice");
        assertThat(game.battlefield(BOB)).containsExactly("Gilded Lotus", "Glimmervoid#bob");
    }

    /** "The end step" is the end step of every turn, not only of its controller's. */
    @CardTest("Glimmervoid")
    @Rule({"513.1", "603.3a"})
    void glimmervoidIsSacrificedAtTheEndStepOfAnotherPlayer(Scenario scenario) {
        var game = scenario.player(ALICE)
                .player(BOB, p -> p.battlefield("Plains"))
                .player(CAROL, p -> p.battlefield("Glimmervoid", "Island"))
                .startAt(ALICE, POSTCOMBAT_MAIN);

        game.advanceTo(END);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        assertThat(game.stack()).containsExactly("ability of Glimmervoid");
        game.resolve();

        assertThat(game.battlefield(CAROL)).containsExactly("Island");
        assertThat(game.graveyard(CAROL)).containsExactly("Glimmervoid");
        assertThat(game.battlefield(BOB)).containsExactly("Plains");
    }

    /** The condition is checked again as the ability resolves: an artifact that arrived in response saves the land. */
    @CardTest("Glimmervoid")
    @Rule("603.4")
    void glimmervoidStaysIfAnArtifactArrivesInResponse(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Copper Myr").battlefield("Glimmervoid", "Elvish Piper", "Forest"))
                .player(BOB)
                .startAt(ALICE, POSTCOMBAT_MAIN);

        game.advanceTo(END);
        assertThat(game.stack()).containsExactly("ability of Glimmervoid");
        game.activate(ALICE, "Elvish Piper", paying("Forest"));
        game.resolve(accepting(), choosing("Copper Myr"));
        assertThat(game.stack()).containsExactly("ability of Glimmervoid");

        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Glimmervoid", "Elvish Piper", "Forest", "Copper Myr");
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    /**
     * The condition is checked when the end step begins. An artifact that is lost later in that step does not make the
     * ability trigger then: it triggers at the next end step.
     */
    @CardTest("Glimmervoid")
    @Rule({"603.4", "513.2"})
    void glimmervoidDoesNotTriggerLaterInTheEndStep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Shock").battlefield("Glimmervoid", "Copper Myr", "Mountain"))
                .player(BOB)
                .startAt(ALICE, POSTCOMBAT_MAIN);

        game.advanceTo(END);
        assertThat(game.stack()).isEmpty();
        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Copper Myr"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Shock", "Copper Myr");
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Glimmervoid", "Mountain");

        game.advanceTo(BOB, END);
        assertThat(game.stack()).containsExactly("ability of Glimmervoid");
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Mountain");
    }

    // Blinkmoth Well

    @CardTest("Blinkmoth Well")
    @Rule({"605.1a", "605.3b", "107.4c"})
    void blinkmothWellAddsColorlessMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Blinkmoth Well"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Blinkmoth Well");
        assertThat(game.permanent("Blinkmoth Well"))
                .isUntapped()
                .hasExactTypes("land")
                .hasAbilities(2);

        game.activate(ALICE, "Blinkmoth Well: 1");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Blinkmoth Well")).isTapped();
        game.assertIllegal("already tapped", () -> game.activate(ALICE, "Blinkmoth Well: 1"));
    }

    @CardTest("Blinkmoth Well")
    @Rule({"701.26a", "602.2", "502.3"})
    void blinkmothWellTapsANoncreatureArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Blinkmoth Well", "2 Forest"))
                .player(BOB, p -> p.battlefield("Gilded Lotus", "Talisman of Unity"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Blinkmoth Well: 2", paying("2 Forest"), targeting("Gilded Lotus"));
        assertThat(game.stack()).containsExactly("ability of Blinkmoth Well");
        assertThat(game.permanent("Blinkmoth Well")).isTapped();
        assertThat(game.permanent("Gilded Lotus")).isUntapped();
        assertThat(game.mana(ALICE)).isEmpty();

        game.resolve();
        assertThat(game.permanent("Gilded Lotus")).isTapped();
        assertThat(game.permanent("Talisman of Unity")).isUntapped();
        game.pass();
        game.assertIllegal("already tapped", () -> game.activate(BOB, "Gilded Lotus", producing("blue")));

        // Nothing says that it stays tapped: it untaps in the untap step of its controller.
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Gilded Lotus")).isUntapped();
    }

    @CardTest("Blinkmoth Well")
    @Rule({"115.1", "601.2c"})
    void blinkmothWellTargetsOnlyANoncreatureArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Blinkmoth Well", "2 Forest", "Copper Myr", "Chromatic Sphere"))
                .player(BOB, p -> p.battlefield("Cathodion", "Grizzly Bears", "Island", "Glorious Anthem"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        for (var target : new String[] {"Copper Myr", "Cathodion", "Grizzly Bears", "Island", "Glorious Anthem"}) {
            game.assertIllegal(
                    "cannot choose " + target,
                    () -> game.activate(ALICE, "Blinkmoth Well: 2", paying("2 Forest"), targeting(target)));
        }
        game.assertIllegal(
                "cannot choose Blinkmoth Well",
                () -> game.activate(ALICE, "Blinkmoth Well: 2", paying("2 Forest"), targeting("Blinkmoth Well")));
        assertThat(game.permanent("Blinkmoth Well")).isUntapped();

        game.activate(ALICE, "Blinkmoth Well: 2", paying("2 Forest"), targeting("Chromatic Sphere"));
        game.resolve();
        assertThat(game.permanent("Chromatic Sphere")).isTapped();
        assertThat(game.permanent("Copper Myr")).isUntapped();
        assertThat(game.permanent("Cathodion")).isUntapped();
    }

    /** The Well is tapped for the cost, so its own mana ability cannot pay a part of the {2}. */
    @CardTest("Blinkmoth Well")
    @Rule({"601.2h", "602.2b"})
    void blinkmothWellNeedsTwoManaFromElsewhere(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Blinkmoth Well", "Forest"))
                .player(BOB, p -> p.battlefield("Gilded Lotus"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot pay",
                () -> game.activate(ALICE, "Blinkmoth Well: 2", paying("Forest"), targeting("Gilded Lotus")));
        assertThat(game.permanent("Blinkmoth Well")).isUntapped();
        assertThat(game.permanent("Gilded Lotus")).isUntapped();

        game.activate(ALICE, "Blinkmoth Well: 1");
        game.assertIllegal(
                "already tapped",
                () -> game.activate(ALICE, "Blinkmoth Well: 2", paying("Forest"), targeting("Gilded Lotus")));
    }

    /** The ability is not a mana ability: the controller of the artifact taps it for mana in response. */
    @CardTest("Blinkmoth Well")
    @Rule({"605.5a", "605.3a", "701.26a"})
    void blinkmothWellLetsTheArtifactBeTappedForManaInResponse(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Blinkmoth Well").mana("{C}{C}"))
                .player(BOB, p -> p.battlefield("Gilded Lotus"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Blinkmoth Well: 2", targeting("Gilded Lotus"));
        game.pass();
        game.activate(BOB, "Gilded Lotus", producing("black"));
        assertThat(game.mana(BOB)).isEqualTo("{B}{B}{B}");
        assertThat(game.stack()).containsExactly("ability of Blinkmoth Well");

        game.resolve();
        assertThat(game.permanent("Gilded Lotus")).isTapped();
        assertThat(game.mana(BOB)).isEqualTo("{B}{B}{B}");
        assertThat(game.stack()).isEmpty();
    }

    /** A tapped artifact is a legal target; the Well works on its controller's own artifacts and on other turns. */
    @CardTest("Blinkmoth Well")
    @Rule({"701.26a", "117.1b"})
    void blinkmothWellTargetsATappedArtifactOnAnotherTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Blinkmoth Well", "2 Forest").tapped("Gilded Lotus"))
                .player(BOB)
                .startAt(BOB, UPKEEP);

        game.pass();
        game.activate(ALICE, "Blinkmoth Well: 2", paying("2 Forest"), targeting("Gilded Lotus"));
        game.resolve();

        assertThat(game.permanent("Gilded Lotus")).isTapped();
        assertThat(game.permanent("Blinkmoth Well")).isTapped();
    }

    @CardTest("Blinkmoth Well")
    @Rule("608.2b")
    void blinkmothWellDoesNothingIfTheArtifactLeft(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Blinkmoth Well").mana("{C}{C}"))
                .player(
                        BOB,
                        p -> p.battlefield("Chromatic Sphere", "Gilded Lotus").mana("{C}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Blinkmoth Well: 2", targeting("Chromatic Sphere"));
        game.pass();
        game.activate(BOB, "Chromatic Sphere");
        game.resolve(producing("blue"));
        assertThat(game.mana(BOB)).isEqualTo("{U}");

        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Gilded Lotus")).isUntapped();
        assertThat(game.permanent("Blinkmoth Well")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
    }

    // Cathodion

    /** Rulings: the ability is not a mana ability; it uses the stack and can be responded to. */
    @CardTest("Cathodion")
    @Rule({"605.5a", "700.4", "603.3a"})
    void cathodionAddsThreeColorlessManaWhenItDies(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Cathodion"))
                .player(BOB, p -> p.hand("Shatter").mana("{C}{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Cathodion"))
                .hasPowerToughness(3, 3)
                .hasExactTypes("artifact", "creature", "construct")
                .hasExactColors();
        game.pass();
        game.cast(BOB, "Shatter", targeting("Cathodion"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Cathodion");
        assertThat(game.stack()).containsExactly("ability of Cathodion");
        assertThat(game.mana(ALICE)).isEmpty();

        game.resolve();
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}{C}");
        assertThat(game.mana(BOB)).isEmpty();
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Cathodion")
    @Rule({"700.4", "603.6c"})
    void cathodionAddsNothingWhenItLeavesAnotherWay(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Unsummon").battlefield("Cathodion").mana("{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Unsummon", targeting("Cathodion"));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Cathodion");
        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEmpty();
    }

    /** "When this creature dies": the death of another creature adds nothing. */
    @CardTest("Cathodion")
    @Rule("700.4")
    void cathodionAddsNothingWhenAnotherCreatureDies(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shock")
                                .battlefield("Cathodion", "Grizzly Bears")
                                .mana("{R}"))
                .player(BOB, p -> p.battlefield("Copper Myr"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Shock", "Grizzly Bears");
        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Cathodion");
    }

    /**
     * Ruling: you get the mana whether you want it or not, and it disappears at the end of the current step. Losing it
     * costs no life.
     */
    @CardTest("Cathodion")
    @Rule({"500.5", "704.5g", "106.4"})
    void cathodionManaFromCombatIsLostAtTheEndOfTheStep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Cathodion"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Cathodion", "Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.graveyard(ALICE)).containsExactly("Cathodion");
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.stack()).containsExactly("ability of Cathodion");
        game.resolve();
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}{C}");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** A sacrifice puts it into a graveyard from the battlefield, so it dies. */
    @CardTest("Cathodion")
    @Rule({"700.4", "701.21a"})
    void cathodionAddsManaWhenItIsSacrificed(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Cathodion", "Fodder Cannon").mana("{C}{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Fodder Cannon", sacrificing("Cathodion"), targeting("Hill Giant"));
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.stack()).containsExactly("ability of Cathodion", "ability of Fodder Cannon");

        game.resolve();
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}{C}");
        assertThat(game.stack()).containsExactly("ability of Fodder Cannon");
    }

    /** The player who controlled it when it died adds the mana, even though it goes to its owner's graveyard. */
    @CardTest("Cathodion")
    @Rule({"603.3a", "603.10a"})
    void cathodionGivesItsManaToThePlayerWhoControlledIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Shatter").battlefield("Cathodion").mana("{C}{R}"))
                .player(BOB, p -> p.attached("Confiscate", "Cathodion"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Cathodion")).isControlledBy(BOB);

        game.cast(ALICE, "Shatter", targeting("Cathodion"));
        game.resolveStack();

        assertThat(game.graveyard(ALICE)).containsExactly("Cathodion", "Shatter");
        assertThat(game.mana(BOB)).isEqualTo("{C}{C}{C}");
        assertThat(game.mana(ALICE)).isEmpty();
    }

    /** Each Cathodion that dies adds mana for its own controller. */
    @CardTest("Cathodion")
    @Rule({"603.3b", "700.4"})
    void cathodionOfEachPlayerAddsManaWhenAllDie(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Wrath of God")
                                .battlefield("Cathodion#alice")
                                .mana("{C}{C}{W}{W}"))
                .player(BOB, p -> p.battlefield("Cathodion#bob"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrath of God");
        game.resolve();
        assertThat(game.stack()).hasSize(2);
        game.resolveStack();

        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}{C}");
        assertThat(game.mana(BOB)).isEqualTo("{C}{C}{C}");
    }

    /** The mana pays for a spell in the same step. */
    @CardTest("Cathodion")
    @Rule("106.4")
    void cathodionManaPaysForASpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shatter", "Cathodion#new")
                                .battlefield("Cathodion#old")
                                .mana("{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shatter", targeting("#old"));
        game.resolveStack();
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}{C}");

        game.cast(ALICE, "#new");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Cathodion#new");
    }

    // Deconstruct

    @CardTest("Deconstruct")
    @Rule({"701.8a", "106.3", "608.2c"})
    void deconstructDestroysAnArtifactAndAddsThreeGreenMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Deconstruct").battlefield("3 Forest", "Talisman of Unity"))
                .player(BOB, p -> p.battlefield("Gilded Lotus", "Talisman of Impulse"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Deconstruct", paying("3 Forest"), targeting("Gilded Lotus"));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.events()).contains("Gilded Lotus is destroyed");
        assertThat(game.graveyard(BOB)).containsExactly("Gilded Lotus");
        assertThat(game.battlefield(BOB)).containsExactly("Talisman of Impulse");
        assertThat(game.battlefield(ALICE)).containsExactly("Forest", "Forest", "Forest", "Talisman of Unity");
        assertThat(game.mana(ALICE)).isEqualTo("{G}{G}{G}");
        assertThat(game.mana(BOB)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Deconstruct");
    }

    @CardTest("Deconstruct")
    @Rule({"115.1", "601.2c"})
    void deconstructTargetsOnlyAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Deconstruct").battlefield("3 Forest", "Glorious Anthem"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Island", "Copper Myr"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        for (var target : new String[] {"Grizzly Bears", "Island", "Glorious Anthem", "Forest"}) {
            game.assertIllegal(
                    "cannot choose " + target,
                    () -> game.cast(ALICE, "Deconstruct", paying("3 Forest"), targeting(target)));
        }
        game.assertIllegal(
                "cannot choose Bob", () -> game.cast(ALICE, "Deconstruct", paying("3 Forest"), targeting(BOB)));

        // An artifact creature is an artifact.
        game.cast(ALICE, "Deconstruct", paying("3 Forest"), targeting("Copper Myr"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Copper Myr");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Island");
        assertThat(game.mana(ALICE)).isEqualTo("{G}{G}{G}");
    }

    @CardTest("Deconstruct")
    @Rule("307.1")
    void deconstructIsCastAsASorcery(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Deconstruct", "Shock").battlefield("3 Forest", "Mountain"))
                .player(BOB, p -> p.battlefield("Gilded Lotus"))
                .startAt(ALICE, UPKEEP);

        game.assertIllegal(
                "cannot do this now",
                () -> game.cast(ALICE, "Deconstruct", paying("3 Forest"), targeting("Gilded Lotus")));

        game.advanceTo(PRECOMBAT_MAIN);
        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.assertIllegal(
                "cannot do this now",
                () -> game.cast(ALICE, "Deconstruct", paying("3 Forest"), targeting("Gilded Lotus")));
        game.resolve();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.pass();
        game.assertIllegal(
                "cannot do this now",
                () -> game.cast(ALICE, "Deconstruct", paying("3 Forest"), targeting("Gilded Lotus")));
        assertThat(game.hand(ALICE)).contains("Deconstruct");
    }

    /** The only target is illegal, so the spell does not resolve: no part of it happens, and no mana is added. */
    @CardTest("Deconstruct")
    @Rule("608.2b")
    void deconstructAddsNoManaIfTheArtifactLeft(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Deconstruct").battlefield("3 Forest"))
                .player(BOB, p -> p.battlefield("Chromatic Sphere").mana("{C}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Deconstruct", paying("3 Forest"), targeting("Chromatic Sphere"));
        game.pass();
        game.activate(BOB, "Chromatic Sphere");
        game.resolve(producing("black"));
        assertThat(game.stack()).containsExactly("Deconstruct");

        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Deconstruct");
        assertThat(game.mana(BOB)).isEqualTo("{B}");
    }

    /**
     * The target is still legal when the artifact regenerates: the spell resolves, the artifact stays, and the mana is
     * added, because it does not depend on the destruction.
     */
    @CardTest("Deconstruct")
    @Rule({"701.19a", "608.2c"})
    void deconstructAddsManaEvenIfTheArtifactRegenerates(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Deconstruct").battlefield("3 Forest"))
                .player(
                        BOB,
                        p -> p.battlefield("Copper Myr")
                                .attached("Regeneration", "Copper Myr")
                                .mana("{G}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Deconstruct", paying("3 Forest"), targeting("Copper Myr"));
        game.pass();
        game.activate(BOB, "Regeneration");
        game.resolve();
        game.resolve();

        assertThat(game.permanent("Copper Myr")).isControlledBy(BOB).isTapped();
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.mana(ALICE)).isEqualTo("{G}{G}{G}");
    }

    /** The mana stays until the end of the phase: it pays for the next spell, and what is left is lost. */
    @CardTest("Deconstruct")
    @Rule({"106.4", "500.5"})
    void deconstructManaPaysForTheNextSpellAndTheRestIsLost(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Deconstruct", "Grizzly Bears").battlefield("3 Forest", "Chromatic Sphere"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        // A player may destroy an artifact of their own.
        game.cast(ALICE, "Deconstruct", paying("3 Forest"), targeting("Chromatic Sphere"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Chromatic Sphere", "Deconstruct");
        game.cast(ALICE, "Grizzly Bears");
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
        game.resolve();

        game.advanceTo(DECLARE_ATTACKERS);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    // Turn to Dust

    @CardTest("Turn to Dust")
    @Rule({"701.8a", "106.3", "301.5"})
    void turnToDustDestroysAnEquipmentAndAddsGreenMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Turn to Dust").battlefield("Forest"))
                .player(
                        BOB,
                        p -> p.battlefield("Grizzly Bears", "Leonin Scimitar")
                                .attached("Bonesplitter", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 2);

        game.cast(ALICE, "Turn to Dust", paying("Forest"), targeting("Bonesplitter"));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.events()).contains("Bonesplitter is destroyed");
        assertThat(game.graveyard(BOB)).containsExactly("Bonesplitter");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Leonin Scimitar");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
        assertThat(game.mana(BOB)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Turn to Dust");
    }

    @CardTest("Turn to Dust")
    @Rule({"115.1", "601.2c", "205.3g"})
    void turnToDustTargetsOnlyAnEquipment(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Turn to Dust").battlefield("Forest", "Gilded Lotus"))
                .player(
                        BOB,
                        p -> p.battlefield("Grizzly Bears", "Copper Myr", "Bonesplitter")
                                .attached("Holy Strength", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        // Not another artifact, not an Aura that is attached as an Equipment is, not the creature.
        for (var target : new String[] {"Gilded Lotus", "Copper Myr", "Holy Strength", "Grizzly Bears", "Forest"}) {
            game.assertIllegal(
                    "cannot choose " + target,
                    () -> game.cast(ALICE, "Turn to Dust", paying("Forest"), targeting(target)));
        }

        // An Equipment that is not attached is an Equipment.
        game.cast(ALICE, "Turn to Dust", paying("Forest"), targeting("Bonesplitter"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Bonesplitter");
        assertThat(game.battlefield(ALICE)).containsExactly("Forest", "Gilded Lotus");
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
    }

    /** It is an instant: in response to the equip ability, on another turn. The ability then attaches nothing. */
    @CardTest("Turn to Dust")
    @Rule({"117.1a", "702.6a", "608.2b"})
    void turnToDustAnswersTheEquipAbilityOnAnotherTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Turn to Dust").battlefield("Forest"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Bonesplitter").mana("{C}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.activate(BOB, "Bonesplitter", targeting("Grizzly Bears"));
        game.pass();
        game.cast(ALICE, "Turn to Dust", paying("Forest"), targeting("Bonesplitter"));
        assertThat(game.stack()).containsExactly("Turn to Dust", "ability of Bonesplitter");
        game.resolve();
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
        assertThat(game.graveyard(BOB)).containsExactly("Bonesplitter");

        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
    }

    /** The second spell has lost its only target: it does not resolve, and it adds no mana. */
    @CardTest("Turn to Dust")
    @Rule("608.2b")
    void turnToDustAddsNoManaIfTheEquipmentLeft(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("2 Turn to Dust").battlefield("2 Forest"))
                .player(BOB, p -> p.battlefield("Bonesplitter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Turn to Dust", paying("Forest"), targeting("Bonesplitter"));
        game.cast(ALICE, "Turn to Dust", paying("Forest"), targeting("Bonesplitter"));
        game.resolve();
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
        assertThat(game.graveyard(BOB)).containsExactly("Bonesplitter");

        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
        assertThat(game.graveyard(ALICE)).containsExactly("Turn to Dust", "Turn to Dust");
    }
}
