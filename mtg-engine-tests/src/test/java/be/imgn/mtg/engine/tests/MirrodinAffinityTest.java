package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.to;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/**
 * Cards of Mirrodin with affinity for artifacts, with an artifact to sacrifice as an additional cost, and cards that
 * look at the Equipment attached to a creature, with Flayed Nim.
 */
class MirrodinAffinityTest {
    private static final String TOO_EARLY = "cannot do this now";

    // ---------------------------------------------------------------- affinity for artifacts

    /** The row with a Forest has no artifact: the spell costs what is printed. */
    @CardTest(table = """
            Frogmite             | Forest      | {C}{C}{C}{C}
            Frogmite             | Spellbook   | {C}{C}{C}
            Frogmite             | 3 Spellbook | {C}
            Myr Enforcer         | 3 Spellbook | {C}{C}{C}{C}
            Somber Hoverguard    | 2 Spellbook | {C}{C}{C}{U}
            Thoughtcast          | 2 Spellbook | {C}{C}{U}
            Scale of Chiss-Goria | Spellbook   | {C}{C}
            Tooth of Chiss-Goria | 2 Spellbook | {C}
            Broodstar            | 3 Spellbook | {C}{C}{C}{C}{C}{U}{U}
            """)
    @Rule({"702.41a", "601.2f", "601.2h"})
    void affinityReducesTheCostByOneForEachArtifact(Scenario scenario, String card, String artifacts, String mana) {
        var game = scenario.player(
                        ALICE, p -> p.hand(card).battlefield(artifacts).mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);

        assertThat(game.stack()).containsExactly(card);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
    }

    /** One mana less than in the test above: the reduction is one for each artifact, and not more. */
    @CardTest(table = """
            Frogmite             | Forest      | {C}{C}{C}
            Frogmite             | Spellbook   | {C}{C}
            Myr Enforcer         | 3 Spellbook | {C}{C}{C}
            Somber Hoverguard    | 2 Spellbook | {U}{C}{C}
            Thoughtcast          | 2 Spellbook | {U}{C}
            Scale of Chiss-Goria | Spellbook   | {C}
            Tooth of Chiss-Goria | Spellbook   | {C}
            Broodstar            | 3 Spellbook | {U}{U}{C}{C}{C}{C}
            """)
    @Rule({"702.41a", "601.2f", "118.3"})
    void affinityLeavesTheRestOfTheCostToPay(Scenario scenario, String card, String artifacts, String mana) {
        var game = scenario.player(
                        ALICE, p -> p.hand(card).battlefield(artifacts).mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.cast(ALICE, card));

        assertThat(game.hand(ALICE)).containsExactly(card);
        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEqualTo(mana);
    }

    /** With more artifacts than generic mana in the cost, the spell costs {0}: the player gets nothing back. */
    @CardTest(table = """
            Frogmite             | 4 Spellbook
            Frogmite             | 6 Spellbook
            Myr Enforcer         | 7 Spellbook
            Myr Enforcer         | 9 Spellbook
            Scale of Chiss-Goria | 3 Spellbook
            Tooth of Chiss-Goria | 5 Spellbook
            """)
    @Rule({"702.41a", "601.2f", "118.7"})
    void affinityNeverReducesTheCostBelowZero(Scenario scenario, String card, String artifacts) {
        var game = scenario.player(
                        ALICE, p -> p.hand(card).battlefield(artifacts).mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);

        assertThat(game.stack()).containsExactly(card);
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
    }

    /** Affinity reduces generic mana only: the blue mana is still to pay, and only blue mana pays it. */
    @CardTest(table = """
            Somber Hoverguard | 5 Spellbook | {C}
            Somber Hoverguard | 8 Spellbook | {R}
            Thoughtcast       | 4 Spellbook | {C}
            Thoughtcast       | 6 Spellbook | {G}
            Broodstar         | 8 Spellbook | {U}{C}
            Broodstar         | 12 Spellbook | {U}
            """)
    @Rule({"702.41a", "118.7a", "118.3"})
    void affinityDoesNotReduceTheColoredMana(Scenario scenario, String card, String artifacts, String mana) {
        var game = scenario.player(
                        ALICE, p -> p.hand(card).battlefield(artifacts).mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.cast(ALICE, card));

        assertThat(game.hand(ALICE)).containsExactly(card);
        assertThat(game.mana(ALICE)).isEqualTo(mana);
    }

    @CardTest(table = """
            Somber Hoverguard | 5 Spellbook  | {U}
            Somber Hoverguard | 8 Spellbook  | {U}
            Thoughtcast       | 4 Spellbook  | {U}
            Thoughtcast       | 6 Spellbook  | {U}
            Broodstar         | 8 Spellbook  | {U}{U}
            Broodstar         | 12 Spellbook | {U}{U}
            """)
    @Rule({"702.41a", "118.7a", "601.2f"})
    void affinityLeavesOnlyTheColoredMana(Scenario scenario, String card, String artifacts, String mana) {
        var game = scenario.player(
                        ALICE, p -> p.hand(card).battlefield(artifacts).mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);

        assertThat(game.stack()).containsExactly(card);
        assertThat(game.mana(ALICE)).isEmpty();
    }

    /**
     * Two artifacts count: the artifact creature and the tapped artifact. The land, the creature, the artifact cards in
     * the hand and in the graveyard, and the artifacts of the opponent do not. The spell itself is not a permanent.
     */
    @CardTest(table = """
            Frogmite             | {C}{C}
            Myr Enforcer         | {C}{C}{C}{C}{C}
            Somber Hoverguard    | {C}{C}{C}{U}
            Thoughtcast          | {C}{C}{U}
            Scale of Chiss-Goria | {C}
            Tooth of Chiss-Goria | {C}
            Broodstar            | {C}{C}{C}{C}{C}{C}{U}{U}
            """)
    @Rule({"702.41a", "110.1", "110.2"})
    void affinityCountsOnlyTheArtifactsYouControl(Scenario scenario, String card, String mana) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card, "Rod of Ruin")
                                .battlefield("Ornithopter", "Forest", "Grizzly Bears")
                                .tapped("Spellbook")
                                .graveyard("Phyrexian Hulk")
                                .mana(mana))
                .player(BOB, p -> p.battlefield("3 Rod of Ruin", "Bottle Gnomes"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);

        assertThat(game.stack()).containsExactly(card);
        assertThat(game.mana(ALICE)).isEmpty();
    }

    /** The same scene with one mana less. */
    @CardTest(table = """
            Frogmite             | {C}
            Myr Enforcer         | {C}{C}{C}{C}
            Somber Hoverguard    | {C}{C}{U}
            Thoughtcast          | {C}{U}
            Broodstar            | {C}{C}{C}{C}{C}{U}{U}
            """)
    @Rule({"702.41a", "110.1", "118.3"})
    void affinityDoesNotCountOtherArtifacts(Scenario scenario, String card, String mana) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card, "Rod of Ruin")
                                .battlefield("Ornithopter", "Forest", "Grizzly Bears")
                                .tapped("Spellbook")
                                .graveyard("Phyrexian Hulk")
                                .mana(mana))
                .player(BOB, p -> p.battlefield("3 Rod of Ruin", "Bottle Gnomes"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.cast(ALICE, card));

        assertThat(game.hand(ALICE)).containsExactly(card, "Rod of Ruin");
    }

    /** The artifacts that reduce the cost may also pay what is left of it. */
    @CardTest("Frogmite")
    @Rule({"702.41a", "601.2f", "601.2g"})
    void affinityCountsTheArtifactsThatPayForTheSpell(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Frogmite").battlefield("Copper Myr", "Silver Myr"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Frogmite", paying("Copper Myr", "Silver Myr"));

        assertThat(game.stack()).containsExactly("Frogmite");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent("Copper Myr")).isTapped();
        assertThat(game.permanent("Silver Myr")).isTapped();
    }

    /** The cost of the second spell counts the first one, which is now an artifact on the battlefield. */
    @CardTest("Myr Enforcer")
    @Rule({"702.41a", "611.3a"})
    void affinityCountsAnArtifactThatJustEntered(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Frogmite", "Myr Enforcer")
                                .battlefield("2 Spellbook")
                                .mana("{C}{C}{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Frogmite");
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}{C}{C}");
        game.resolve();

        game.cast(ALICE, "Myr Enforcer");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Spellbook", "Spellbook", "Frogmite", "Myr Enforcer");
    }

    @CardTest(table = """
            Frogmite          | {C}{C}{C}{C}             | 2 | 2 | artifact creature frog
            Myr Enforcer      | {C}{C}{C}{C}{C}{C}{C}    | 4 | 4 | artifact creature myr
            Somber Hoverguard | {C}{C}{C}{C}{C}{U}       | 3 | 2 | creature drone
            """)
    @Rule({"302.1", "608.3a"})
    void affinityCreatureEntersWithItsPrintedValues(
            Scenario scenario, String card, String mana, int power, int toughness, String types) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();

        assertThat(game.permanent(card))
                .hasPowerToughness(power, toughness)
                .hasExactTypes(types.split(" "))
                .isControlledBy(ALICE)
                .isUntapped();
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    /** None of them has flash: affinity changes the cost, not the time. */
    @CardTest(table = """
            Frogmite
            Myr Enforcer
            Somber Hoverguard
            Thoughtcast
            Broodstar
            """)
    @Rule({"117.1a", "307.1", "302.1"})
    void affinitySpellWithoutFlashIsNotCastOnAnotherTurn(Scenario scenario, String card) {
        var game = scenario.player(
                        ALICE, p -> p.hand(card).battlefield("8 Spellbook").mana("{U}{U}"))
                .player(BOB)
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.assertIllegal(TOO_EARLY, () -> game.cast(ALICE, card));

        assertThat(game.hand(ALICE)).containsExactly(card);
    }

    // Somber Hoverguard

    @CardTest("Somber Hoverguard")
    @Rule({"702.9b", "120.3a"})
    void somberHoverguardFlies(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Somber Hoverguard", "Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Somber Hoverguard")).has("flying").hasPowerToughness(3, 2);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Somber Hoverguard", "Hill Giant"));
        game.assertIllegal(
                "cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Somber Hoverguard")));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(14);
    }

    // Thoughtcast

    @CardTest("Thoughtcast")
    @Rule({"121.1", "608.2c"})
    void thoughtcastDrawsTwoCards(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thoughtcast").mana("{C}{C}{C}{C}{U}").library("Forest", "Swamp", "Island"))
                .player(BOB, p -> p.library("Mountain", "Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thoughtcast");
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Forest", "Swamp");
        assertThat(game.library(ALICE)).containsExactly("Island");
        assertThat(game.graveyard(ALICE)).containsExactly("Thoughtcast");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.library(BOB)).containsExactly("Mountain", "Plains");
    }

    /** With four artifacts it costs {U}, and it still draws two cards. */
    @CardTest("Thoughtcast")
    @Rule({"702.41a", "121.1"})
    void thoughtcastDrawsTwoCardsForOneBlueMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thoughtcast")
                                .battlefield("4 Spellbook", "Island")
                                .library("Forest", "Swamp", "Island"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thoughtcast", paying("Island"));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Forest", "Swamp");
        assertThat(game.battlefield(ALICE))
                .containsExactly("Spellbook", "Spellbook", "Spellbook", "Spellbook", "Island");
    }

    @CardTest("Thoughtcast")
    @Rule("307.1")
    void thoughtcastIsNotCastWhileTheStackIsNotEmpty(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thoughtcast", "Spellbook")
                                .battlefield("4 Spellbook")
                                .mana("{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Spellbook");
        game.assertIllegal(TOO_EARLY, () -> game.cast(ALICE, "Thoughtcast"));
        game.resolve();

        game.cast(ALICE, "Thoughtcast");
        assertThat(game.stack()).containsExactly("Thoughtcast");
    }

    // Scale of Chiss-Goria, Tooth of Chiss-Goria

    /** Flash: on the turn of an opponent. It is not a creature, so its ability with {T} is available at once. */
    @CardTest(table = """
            Scale of Chiss-Goria | 2 | 3
            Tooth of Chiss-Goria | 3 | 2
            """)
    @Rule({"702.8a", "702.41a", "302.6"})
    void chissGoriaIsCastAtAnyTimeAndUsedAtOnce(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card)
                                .battlefield("Spellbook", "Grizzly Bears")
                                .mana("{C}{C}"))
                .player(BOB)
                .startAt(BOB, UPKEEP);

        game.pass();
        game.cast(ALICE, card);
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent(card)).isControlledBy(ALICE).isUntapped().hasExactTypes("artifact");

        game.pass();
        game.activate(ALICE, card, targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(power, toughness);
    }

    @CardTest(table = """
            Scale of Chiss-Goria | 2 | 3
            Tooth of Chiss-Goria | 3 | 2
            """)
    @Rule({"601.2c", "602.2", "611.2a", "514.2"})
    void chissGoriaChangesACreatureUntilEndOfTurn(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, targeting("Rod of Ruin")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, targeting(card)));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, targeting(BOB)));
        game.activate(ALICE, card, targeting("Grizzly Bears"));
        assertThat(game.permanent(card)).isTapped();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(power, toughness);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        game.assertIllegal("already tapped", () -> game.activate(ALICE, card, targeting("Grizzly Bears")));

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent(card)).isTapped();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent(card)).isUntapped();
    }

    /** The toughness that Scale of Chiss-Goria adds saves the creature from two damage. */
    @CardTest("Scale of Chiss-Goria")
    @Rule({"704.5g", "611.2a"})
    void scaleOfChissGoriaSavesACreatureFromDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Scale of Chiss-Goria", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", targeting("Grizzly Bears"));
        game.pass();
        game.activate(ALICE, "Scale of Chiss-Goria", targeting("Grizzly Bears"));
        game.resolveStack();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 3).hasDamage(2);
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    /** The power that Tooth of Chiss-Goria adds is dealt as combat damage. */
    @CardTest("Tooth of Chiss-Goria")
    @Rule({"120.2a", "611.2a"})
    void toothOfChissGoriaAddsCombatDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Tooth of Chiss-Goria", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.activate(ALICE, "Tooth of Chiss-Goria", targeting("Grizzly Bears"));
        game.resolve();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(17);
    }

    // Broodstar

    /** Three artifacts of Alice: the two of Bob do not count, and Broodstar is not an artifact. */
    @CardTest("Broodstar")
    @Rule({"208.2a", "604.3", "702.9a"})
    void broodstarIsAsLargeAsTheNumberOfArtifactsYouControl(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Broodstar", "Spellbook", "Ornithopter", "Forest", "Grizzly Bears")
                                .tapped("Rod of Ruin")
                                .hand("Spellbook")
                                .graveyard("Phyrexian Hulk"))
                .player(BOB, p -> p.battlefield("2 Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Broodstar"))
                .hasPowerToughness(3, 3)
                .has("flying")
                .hasExactTypes("creature", "beast");

        game.cast(ALICE, "Spellbook");
        assertThat(game.permanent("Broodstar")).hasPowerToughness(3, 3);
        game.resolve();
        assertThat(game.permanent("Broodstar")).hasPowerToughness(4, 4);
    }

    /** The ability defines a characteristic: it also works on the stack. */
    @CardTest("Broodstar")
    @Rule({"604.3", "702.41a"})
    void broodstarHasItsSizeOnTheStack(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Broodstar").battlefield("3 Spellbook").mana("{C}{C}{C}{C}{C}{U}{U}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Broodstar");
        assertThat(game.onStack("Broodstar")).hasPowerToughness(3, 3);
        game.resolve();

        assertThat(game.permanent("Broodstar")).hasPowerToughness(3, 3).has("flying");
    }

    /** Damage stays while the toughness goes down with the number of artifacts. */
    @CardTest("Broodstar")
    @Rule({"611.3a", "704.5g"})
    void broodstarDiesWhenAnArtifactLeavesAfterDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Broodstar", "Atog", "3 Spellbook")
                                .hand("Shock")
                                .mana("{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Broodstar"));
        game.resolve();
        assertThat(game.permanent("Broodstar")).hasPowerToughness(3, 3).hasDamage(2);

        game.activate(ALICE, "Atog", sacrificing("Spellbook"));

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Shock", "Spellbook", "Broodstar");
    }

    @CardTest("Broodstar")
    @Rule({"208.2a", "704.5f"})
    void broodstarDiesWithoutArtifacts(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Broodstar", "Atog", "Spellbook"))
                .player(BOB, p -> p.battlefield("4 Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Broodstar")).hasPowerToughness(1, 1);

        game.activate(ALICE, "Atog", sacrificing("Spellbook"));

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Spellbook", "Broodstar");
        assertThat(game.battlefield(ALICE)).containsExactly("Atog");
    }

    @CardTest("Broodstar")
    @Rule({"702.9b", "120.3a"})
    void broodstarFliesAndDealsItsPowerInDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Broodstar", "5 Spellbook", "Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Broodstar", "Hill Giant"));
        game.assertIllegal(
                "cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Broodstar")));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(12);
    }

    // ---------------------------------------------------------------- an artifact as an additional cost

    // Shrapnel Blast

    @CardTest("Shrapnel Blast")
    @Rule({"118.8", "601.2h", "701.21a", "120.3a"})
    void shrapnelBlastSacrificesAnArtifactAndDealsFiveDamageToAPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shrapnel Blast")
                                .battlefield("Spellbook", "Ornithopter")
                                .mana("{C}{R}"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shrapnel Blast", sacrificing("Spellbook"), targeting(BOB));
        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook");
        assertThat(game.battlefield(ALICE)).containsExactly("Ornithopter");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook", "Shrapnel Blast");
        assertThat(game.battlefield(ALICE)).containsExactly("Ornithopter");
        assertThat(game.permanent("Craw Wurm")).hasDamage(0);
    }

    /** It is an instant, and an artifact creature is an artifact to sacrifice. */
    @CardTest("Shrapnel Blast")
    @Rule({"115.4", "117.1a", "120.3e", "704.5g"})
    void shrapnelBlastKillsACreatureOnAnotherTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Shrapnel Blast").battlefield("Ornithopter", "Mountain", "Forest"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Hill Giant"))
                .startAt(BOB, UPKEEP);

        game.pass();
        game.cast(
                ALICE,
                "Shrapnel Blast",
                paying("Mountain", "Forest"),
                sacrificing("Ornithopter"),
                targeting("Craw Wurm"));
        game.resolve();

        assertThat(game.events()).contains("Shrapnel Blast deals 5 damage to Craw Wurm");
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).containsExactly("Ornithopter", "Shrapnel Blast");
    }

    /** A noncreature artifact is not "any target". */
    @CardTest("Shrapnel Blast")
    @Rule({"115.4", "601.2c"})
    void shrapnelBlastDoesNotTargetAnArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shrapnel Blast").battlefield("Spellbook").mana("{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose",
                () -> game.cast(ALICE, "Shrapnel Blast", sacrificing("Spellbook"), targeting("Rod of Ruin")));

        assertThat(game.battlefield(ALICE)).containsExactly("Spellbook");
        assertThat(game.hand(ALICE)).containsExactly("Shrapnel Blast");
    }

    /** Ruling of 2014-07-18: it cannot be cast without sacrificing an artifact, which the player must control. */
    @CardTest("Shrapnel Blast")
    @Rule({"118.8", "118.3", "701.21a"})
    void shrapnelBlastNeedsAnArtifactOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shrapnel Blast")
                                .battlefield("Forest", "Grizzly Bears")
                                .mana("{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot", () -> game.cast(ALICE, "Shrapnel Blast", sacrificing("Forest"), targeting(BOB)));
        game.assertIllegal(
                "cannot", () -> game.cast(ALICE, "Shrapnel Blast", sacrificing("Grizzly Bears"), targeting(BOB)));
        game.assertIllegal(
                "cannot", () -> game.cast(ALICE, "Shrapnel Blast", sacrificing("Rod of Ruin"), targeting(BOB)));

        assertThat(game.hand(ALICE)).containsExactly("Shrapnel Blast");
        assertThat(game.battlefield(ALICE)).containsExactly("Forest", "Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** Ruling of 2014-07-18: exactly one artifact is sacrificed, whatever the number of artifacts. */
    @CardTest("Shrapnel Blast")
    @Rule({"118.8", "601.2h"})
    void shrapnelBlastSacrificesExactlyOneArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shrapnel Blast")
                                .battlefield("Spellbook", "Rod of Ruin")
                                .mana("{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "must choose from 1 to 1 for SACRIFICE, not 2",
                () -> game.cast(ALICE, "Shrapnel Blast", sacrificing("Spellbook", "Rod of Ruin"), targeting(BOB)));
        game.cast(ALICE, "Shrapnel Blast", sacrificing("Rod of Ruin"), targeting(BOB));
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Spellbook");
        assertThat(game.life(BOB)).isEqualTo(15);
    }

    /** The mana is a part of the same cost: without red mana nothing is sacrificed. */
    @CardTest("Shrapnel Blast")
    @Rule({"118.3", "601.2h"})
    void shrapnelBlastSacrificesNothingWithoutItsMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shrapnel Blast").battlefield("Spellbook").mana("{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot pay", () -> game.cast(ALICE, "Shrapnel Blast", sacrificing("Spellbook"), targeting(BOB)));

        assertThat(game.battlefield(ALICE)).containsExactly("Spellbook");
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}");
    }

    /** The cost is paid when the spell is cast: the artifact does not come back if the spell does nothing. */
    @CardTest("Shrapnel Blast")
    @Rule({"601.2h", "608.2b"})
    void shrapnelBlastLosesItsArtifactEvenWithoutItsTarget(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shrapnel Blast").battlefield("Spellbook").mana("{C}{R}"))
                .player(BOB, p -> p.battlefield("Bottle Gnomes"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shrapnel Blast", sacrificing("Spellbook"), targeting("Bottle Gnomes"));
        game.pass();
        game.activate(BOB, "Bottle Gnomes");
        game.resolveStack();

        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook", "Shrapnel Blast");
        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(23);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.events()).doesNotContain("Shrapnel Blast deals 5 damage to Bottle Gnomes");
    }

    /**
     * The target is chosen before the cost is paid, so the artifact creature that is sacrificed may be the target. The
     * spell then has no legal target when it resolves.
     */
    @CardTest("Shrapnel Blast")
    @Rule({"601.2c", "601.2h", "608.2b"})
    void shrapnelBlastDoesNothingToTheCreatureItSacrificed(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shrapnel Blast").battlefield("Ornithopter").mana("{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shrapnel Blast", sacrificing("Ornithopter"), targeting("Ornithopter"));
        assertThat(game.graveyard(ALICE)).containsExactly("Ornithopter");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Ornithopter", "Shrapnel Blast");
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    // Trash for Treasure

    @CardTest("Trash for Treasure")
    @Rule({"118.8", "601.2c", "601.2h", "110.2"})
    void trashForTreasureReturnsAnArtifactCardFromYourGraveyard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Trash for Treasure")
                                .battlefield("Spellbook")
                                .graveyard("Myr Enforcer", "Grizzly Bears")
                                .mana("{C}{C}{R}"))
                .player(BOB, p -> p.graveyard("Rod of Ruin").battlefield("Bottle Gnomes"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        // Not a card that is not an artifact, not a card in another graveyard, not an artifact on the battlefield.
        for (var target : new String[] {"Grizzly Bears", "Rod of Ruin", "Bottle Gnomes"}) {
            game.assertIllegal(
                    "cannot choose",
                    () -> game.cast(ALICE, "Trash for Treasure", sacrificing("Spellbook"), targeting(target)));
        }
        game.cast(ALICE, "Trash for Treasure", sacrificing("Spellbook"), targeting("Myr Enforcer"));
        assertThat(game.graveyard(ALICE)).containsExactly("Myr Enforcer", "Grizzly Bears", "Spellbook");
        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Myr Enforcer");
        assertThat(game.permanent("Myr Enforcer"))
                .isControlledBy(ALICE)
                .isUntapped()
                .hasPowerToughness(4, 4);
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears", "Spellbook", "Trash for Treasure");
        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.battlefield(BOB)).containsExactly("Bottle Gnomes");
    }

    /** Ruling of 2020-08-07: the target is chosen before the artifact is sacrificed, so it is never that artifact. */
    @CardTest("Trash for Treasure")
    @Rule({"601.2c", "601.2h"})
    void trashForTreasureDoesNotReturnTheArtifactItSacrifices(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Trash for Treasure")
                                .battlefield("Spellbook")
                                .graveyard("Grizzly Bears")
                                .mana("{C}{C}{R}"))
                .player(BOB, p -> p.graveyard("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "no legal targets",
                () -> game.cast(ALICE, "Trash for Treasure", sacrificing("Spellbook"), targeting("Spellbook")));

        assertThat(game.battlefield(ALICE)).containsExactly("Spellbook");
        assertThat(game.hand(ALICE)).containsExactly("Trash for Treasure");
        assertThat(game.mana(ALICE)).isEqualTo("{R}{C}{C}");
    }

    /** Another card with the same name as the sacrificed artifact is a legal target. */
    @CardTest("Trash for Treasure")
    @Rule({"601.2c", "400.7"})
    void trashForTreasureReturnsAnotherCardWithTheSameName(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Trash for Treasure")
                                .battlefield("Rod of Ruin#played")
                                .graveyard("Rod of Ruin#buried")
                                .mana("{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Trash for Treasure", sacrificing("#played"), targeting("#buried"));
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Rod of Ruin#buried");
        assertThat(game.graveyard(ALICE)).containsExactly("Rod of Ruin#played", "Trash for Treasure");
        assertThat(game.permanent("#buried")).isControlledBy(ALICE).isUntapped();
    }

    @CardTest("Trash for Treasure")
    @Rule({"118.8", "118.3"})
    void trashForTreasureNeedsAnArtifactToSacrifice(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Trash for Treasure")
                                .battlefield("Grizzly Bears")
                                .graveyard("Myr Enforcer")
                                .mana("{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot",
                () -> game.cast(ALICE, "Trash for Treasure", sacrificing("Grizzly Bears"), targeting("Myr Enforcer")));
        game.assertIllegal(
                "cannot",
                () -> game.cast(ALICE, "Trash for Treasure", sacrificing("Rod of Ruin"), targeting("Myr Enforcer")));

        assertThat(game.graveyard(ALICE)).containsExactly("Myr Enforcer");
        assertThat(game.battlefield(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
    }

    @CardTest("Trash for Treasure")
    @Rule("307.1")
    void trashForTreasureIsCastOnlyAsASorcery(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Trash for Treasure")
                                .battlefield("Spellbook")
                                .graveyard("Myr Enforcer")
                                .mana("{C}{C}{R}"))
                .player(BOB)
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.assertIllegal(
                TOO_EARLY,
                () -> game.cast(ALICE, "Trash for Treasure", sacrificing("Spellbook"), targeting("Myr Enforcer")));

        assertThat(game.battlefield(ALICE)).containsExactly("Spellbook");
    }

    /** The sacrificed artifact is an artifact card in the graveyard for the next Trash for Treasure. */
    @CardTest("Trash for Treasure")
    @Rule({"601.2c", "601.2h", "400.7"})
    void trashForTreasureReturnsTheArtifactThatAnEarlierOneSacrificed(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("2 Trash for Treasure")
                                .battlefield("Spellbook", "Ornithopter", "3 Mountain")
                                .graveyard("Myr Enforcer")
                                .mana("{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Trash for Treasure", sacrificing("Spellbook"), targeting("Myr Enforcer"));
        game.resolve();
        assertThat(game.battlefield(ALICE)).contains("Myr Enforcer");

        game.cast(
                ALICE, "Trash for Treasure", paying("3 Mountain"), sacrificing("Ornithopter"), targeting("Spellbook"));
        game.resolve();
        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder("Mountain", "Mountain", "Mountain", "Myr Enforcer", "Spellbook");
        assertThat(game.graveyard(ALICE))
                .containsExactlyInAnyOrder("Trash for Treasure", "Trash for Treasure", "Ornithopter");
    }

    // Forge Armor

    /** Phyrexian Hulk, with mana value 6, stays: only the sacrificed artifact gives X. */
    @CardTest(table = """
            Forge Armor | Spellbook    | 0
            Forge Armor | Ornithopter  | 0
            Forge Armor | Bonesplitter | 1
            Forge Armor | Rod of Ruin  | 4
            Forge Armor | Myr Enforcer | 7
            """)
    @Rule({"118.8", "202.3", "608.2h", "122.1a"})
    void forgeArmorPutsCountersForTheManaValueOfTheSacrificedArtifact(
            Scenario scenario, String card, String artifact, int x) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card)
                                .battlefield(artifact, "Phyrexian Hulk", "Grizzly Bears")
                                .mana("{C}{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card, sacrificing(artifact), targeting("Grizzly Bears"));
        assertThat(game.graveyard(ALICE)).containsExactly(artifact);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasCounters(x, "+1/+1").hasPowerToughness(2 + x, 2 + x);
        assertThat(game.permanent("Phyrexian Hulk")).hasPowerToughness(5, 4).hasCounters(0, "+1/+1");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.graveyard(ALICE)).containsExactly(artifact, card);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2 + x, 2 + x);
    }

    /** The mana value is the printed cost, even if affinity made the artifact cheaper to cast. */
    @CardTest("Forge Armor")
    @Rule({"202.3", "118.7", "608.2h"})
    void forgeArmorCountsTheManaValueAndNotWhatWasPaid(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Forge Armor", "Myr Enforcer")
                                .battlefield("7 Spellbook", "Grizzly Bears", "5 Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Myr Enforcer");
        game.resolve();
        game.cast(ALICE, "Forge Armor", paying("5 Mountain"), sacrificing("Myr Enforcer"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasCounters(7, "+1/+1").hasPowerToughness(9, 9);
    }

    /** An instant, on a creature of an opponent. Only a creature is a target. */
    @CardTest("Forge Armor")
    @Rule({"117.1a", "601.2c"})
    void forgeArmorTargetsAnyCreatureAtAnyTime(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Forge Armor")
                                .battlefield("Rod of Ruin", "Spellbook")
                                .mana("{C}{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.assertIllegal(
                "cannot choose",
                () -> game.cast(ALICE, "Forge Armor", sacrificing("Rod of Ruin"), targeting("Spellbook")));
        game.assertIllegal(
                "cannot choose", () -> game.cast(ALICE, "Forge Armor", sacrificing("Rod of Ruin"), targeting(BOB)));
        game.cast(ALICE, "Forge Armor", sacrificing("Rod of Ruin"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Hill Giant"))
                .hasCounters(4, "+1/+1")
                .hasPowerToughness(7, 7)
                .isControlledBy(BOB);
        assertThat(game.battlefield(ALICE)).containsExactly("Spellbook");
    }

    /** The Equipment of the target is the sacrificed artifact: its bonus goes, and one counter comes. */
    @CardTest("Forge Armor")
    @Rule({"202.3", "608.2h", "701.21a"})
    void forgeArmorSacrificesTheEquipmentOfItsTarget(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Forge Armor")
                                .battlefield("Grizzly Bears")
                                .attached("Bonesplitter", "Grizzly Bears")
                                .mana("{C}{C}{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 2);

        game.cast(ALICE, "Forge Armor", sacrificing("Bonesplitter"), targeting("Grizzly Bears"));
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasCounters(1, "+1/+1").hasPowerToughness(3, 3);
    }

    @CardTest("Forge Armor")
    @Rule({"118.8", "118.3", "701.21a"})
    void forgeArmorNeedsAnArtifactOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Forge Armor")
                                .battlefield("Grizzly Bears", "Forest")
                                .mana("{C}{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        for (var sacrificed : new String[] {"Grizzly Bears", "Forest", "Rod of Ruin"}) {
            game.assertIllegal(
                    "cannot",
                    () -> game.cast(ALICE, "Forge Armor", sacrificing(sacrificed), targeting("Grizzly Bears")));
        }

        assertThat(game.hand(ALICE)).containsExactly("Forge Armor");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.permanent("Grizzly Bears")).hasCounters(0, "+1/+1");
    }

    /** The target left in response: no counter goes anywhere, and the artifact stays sacrificed. */
    @CardTest("Forge Armor")
    @Rule({"608.2b", "601.2h"})
    void forgeArmorDoesNothingWithoutItsTarget(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Forge Armor")
                                .battlefield("Rod of Ruin", "Grizzly Bears", "Hill Giant")
                                .mana("{C}{C}{C}{C}{R}"))
                .player(BOB, p -> p.hand("Unsummon").mana("{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Forge Armor", sacrificing("Rod of Ruin"), targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Unsummon", targeting("Grizzly Bears"));
        game.resolveStack();

        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Hill Giant");
        assertThat(game.permanent("Hill Giant")).hasCounters(0, "+1/+1").hasPowerToughness(3, 3);
        assertThat(game.graveyard(ALICE)).containsExactly("Rod of Ruin", "Forge Armor");
    }

    // ---------------------------------------------------------------- equipped creatures

    // Skyhunter Cub, Leonin Den-Guard

    /**
     * Not equipped: an Aura on it, an Equipment that is not attached and an Equipment on another creature change
     * nothing. Holy Strength gives +1/+2.
     */
    @CardTest(table = """
            Skyhunter Cub    | 2 | 2 | flying
            Leonin Den-Guard | 1 | 3 | vigilance
            """)
    @Rule({"301.5a", "611.3a"})
    void creatureThatIsNotEquippedHasNoBonus(Scenario scenario, String card, int power, int toughness, String keyword) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, "Grizzly Bears", "Leonin Scimitar")
                                .attached("Bonesplitter", "Grizzly Bears")
                                .attached("Holy Strength", card))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent(card))
                .hasPowerToughness(power + 1, toughness + 2)
                .doesNotHave(keyword);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 2).doesNotHave(keyword);
    }

    /** Leonin Scimitar gives +1/+1, and the creature gives itself +1/+1 and the keyword once it is equipped. */
    @CardTest(table = """
            Skyhunter Cub    | 2 | 2 | flying
            Leonin Den-Guard | 1 | 3 | vigilance
            """)
    @Rule({"301.5a", "702.6a", "611.3a"})
    void creatureGetsItsBonusWhenItBecomesEquipped(
            Scenario scenario, String card, int power, int toughness, String keyword) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, "Grizzly Bears", "Leonin Scimitar")
                                .mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness).doesNotHave(keyword);

        game.activate(ALICE, "Leonin Scimitar", targeting(card));
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness).doesNotHave(keyword);
        game.resolve();

        assertThat(game.permanent("Leonin Scimitar")).isAttachedTo(card);
        assertThat(game.permanent(card))
                .hasPowerToughness(power + 2, toughness + 2)
                .has(keyword);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2).doesNotHave(keyword);
    }

    /**
     * "As long as it is equipped" is not "for each Equipment": Bonesplitter +2/+0, Leonin Scimitar +1/+1, and +1/+1.
     */
    @CardTest(table = """
            Skyhunter Cub    | 2 | 2 | flying
            Leonin Den-Guard | 1 | 3 | vigilance
            """)
    @Rule({"301.5a", "611.3a"})
    void creatureGetsItsBonusOnceWithTwoEquipment(
            Scenario scenario, String card, int power, int toughness, String keyword) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card).attached("Bonesplitter", card).attached("Leonin Scimitar", card))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent(card))
                .hasPowerToughness(power + 4, toughness + 2)
                .has(keyword);
    }

    /** The Equipment of another player equips it too. */
    @CardTest(table = """
            Skyhunter Cub    | 2 | 2 | flying
            Leonin Den-Guard | 1 | 3 | vigilance
            """)
    @Rule({"301.5a", "301.5d"})
    void creatureIsEquippedByTheEquipmentOfAnotherPlayer(
            Scenario scenario, String card, int power, int toughness, String keyword) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.attached("Bonesplitter", card))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Bonesplitter")).isControlledBy(BOB).isAttachedTo(card);
        assertThat(game.permanent(card))
                .hasPowerToughness(power + 3, toughness + 1)
                .has(keyword)
                .isControlledBy(ALICE);
    }

    /** Disarm unattaches the Equipment in response to damage: the bonus to toughness goes with it. */
    @CardTest(table = """
            Skyhunter Cub    | 2 | 2 | flying
            Leonin Den-Guard | 1 | 3 | vigilance
            """)
    @Rule({"701.3d", "611.3a"})
    void creatureLosesItsBonusWhenItsEquipmentIsUnattached(
            Scenario scenario, String card, int power, int toughness, String keyword) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).attached("Bonesplitter", card))
                .player(BOB, p -> p.hand("Disarm").mana("{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card))
                .hasPowerToughness(power + 3, toughness + 1)
                .has(keyword);

        game.pass();
        game.cast(BOB, "Disarm", targeting(card));
        game.resolve();

        assertThat(game.permanent(card)).hasPowerToughness(power, toughness).doesNotHave(keyword);
        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder(card, "Bonesplitter");
    }

    @CardTest("Skyhunter Cub")
    @Rule({"702.9b", "301.5a"})
    void skyhunterCubIsBlockedOnTheGroundOnlyWithoutEquipment(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Skyhunter Cub#armed", "Skyhunter Cub#bare")
                                .attached("Leonin Scimitar", "#armed"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("#armed", "#bare"));
        game.assertIllegal("cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "#armed")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "#bare"));
        assertThat(game.permanent("Hill Giant")).isBlocking();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.graveyard(ALICE)).containsExactly("Skyhunter Cub#bare");
    }

    @CardTest("Leonin Den-Guard")
    @Rule({"702.20b", "301.5a", "508.1f"})
    void leoninDenGuardAttacksWithoutTappingOnlyWithEquipment(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Leonin Den-Guard#armed", "Leonin Den-Guard#bare")
                                .attached("Leonin Scimitar", "#armed"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("#armed", "#bare"));

        assertThat(game.permanent("#armed")).isAttacking().isUntapped().hasPowerToughness(3, 5);
        assertThat(game.permanent("#bare")).isAttacking().isTapped().hasPowerToughness(1, 3);

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(16);
    }

    // Loxodon Punisher, Myr Adapter

    /** No Equipment on it: the Aura, the loose Equipment and the Equipment of another creature do not count. */
    @CardTest(table = """
            Loxodon Punisher | 2 | 2
            Myr Adapter      | 1 | 1
            """)
    @Rule({"301.5a", "611.3a"})
    void creatureCountsNoEquipmentThatIsNotAttachedToIt(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, "Grizzly Bears", "Leonin Scimitar")
                                .attached("Bonesplitter", "Grizzly Bears")
                                .attached("Holy Strength", card))
                .player(BOB, p -> p.battlefield("Vulshok Battlegear"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent(card)).hasPowerToughness(power + 1, toughness + 2);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 2);
    }

    /**
     * One Equipment, then two, one of which another player controls, then none. Leonin Scimitar gives +1/+1 and
     * Bonesplitter +2/+0.
     */
    @CardTest(table = """
            Loxodon Punisher | 2 | 2 | 2
            Myr Adapter      | 1 | 1 | 1
            """)
    @Rule({"301.5a", "301.5d", "702.6a", "701.3d"})
    void creatureGetsABonusForEachEquipmentAttachedToIt(
            Scenario scenario, String card, int power, int toughness, int bonus) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, "Leonin Scimitar", "Grizzly Bears", "Island")
                                .hand("Disarm")
                                .mana("{C}"))
                .player(BOB, p -> p.attached("Bonesplitter", card))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).hasPowerToughness(power + bonus + 2, toughness + bonus);

        game.activate(ALICE, "Leonin Scimitar", targeting(card));
        game.resolve();
        assertThat(game.permanent(card)).hasPowerToughness(power + 2 * bonus + 3, toughness + 2 * bonus + 1);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);

        game.cast(ALICE, "Disarm", paying("Island"), targeting(card));
        game.resolve();
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
    }

    /** The Equipment moves to another creature: the bonus does not follow it. */
    @CardTest(table = """
            Loxodon Punisher | 2 | 2 | 2
            Myr Adapter      | 1 | 1 | 1
            """)
    @Rule({"301.5c", "702.6a", "611.3a"})
    void creatureLosesItsBonusWhenTheEquipmentMoves(
            Scenario scenario, String card, int power, int toughness, int bonus) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, "Grizzly Bears")
                                .attached("Leonin Scimitar", card)
                                .mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).hasPowerToughness(power + bonus + 1, toughness + bonus + 1);

        game.activate(ALICE, "Leonin Scimitar", targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.permanent("Leonin Scimitar")).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
    }

    @CardTest(table = """
            Loxodon Punisher | creature elephant soldier
            Myr Adapter      | artifact creature myr
            """)
    @Rule("205.3m")
    void creatureHasItsTypes(Scenario scenario, String card, String types) {
        var game = scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent(card)).hasExactTypes(types.split(" "));
    }

    // Vulshok Battlemaster

    /**
     * Every Equipment moves: the loose ones and the attached ones, of both players. Their controllers stay, and the
     * Aura and the other artifact stay where they are. Bonesplitter gives +2/+0, Leonin Scimitar +1/+1, Vulshok
     * Battlegear +3/+3 and Holy Strength +1/+2.
     */
    @CardTest("Vulshok Battlemaster")
    @Rule({"603.6a", "701.3a", "701.3c", "301.5d"})
    void vulshokBattlemasterTakesAllEquipment(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Vulshok Battlemaster")
                                .battlefield("Grizzly Bears", "Bonesplitter#loose", "Spellbook")
                                .attached("Leonin Scimitar", "Grizzly Bears")
                                .attached("Holy Strength", "Grizzly Bears")
                                .mana("{C}{C}{C}{C}{R}"))
                .player(
                        BOB,
                        p -> p.battlefield("Hill Giant", "Vulshok Battlegear")
                                .attached("Bonesplitter#worn", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Vulshok Battlemaster");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Vulshok Battlemaster");
        assertThat(game.permanent("Vulshok Battlemaster")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 5);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(5, 3);
        game.resolve();

        for (var equipment : new String[] {"#loose", "Leonin Scimitar", "#worn", "Vulshok Battlegear"}) {
            assertThat(game.permanent(equipment)).isAttachedTo("Vulshok Battlemaster");
        }
        assertThat(game.permanent("#loose")).isControlledBy(ALICE);
        assertThat(game.permanent("Leonin Scimitar")).isControlledBy(ALICE);
        assertThat(game.permanent("#worn")).isControlledBy(BOB);
        assertThat(game.permanent("Vulshok Battlegear")).isControlledBy(BOB);
        assertThat(game.permanent("Vulshok Battlemaster"))
                .hasPowerToughness(10, 6)
                .isControlledBy(ALICE);
        assertThat(game.permanent("Holy Strength")).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 4);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.battlefield(BOB))
                .containsExactlyInAnyOrder("Hill Giant", "Vulshok Battlegear", "Bonesplitter#worn");
    }

    /**
     * Ruling of 2004-12-01: the Equipment of another player stays under the control of that player, who activates its
     * equip ability to move it onto a creature of their own.
     */
    @CardTest("Vulshok Battlemaster")
    @Rule({"301.5d", "702.6a", "701.3a"})
    void vulshokBattlemasterLeavesTheEquipAbilityToTheControllerOfTheEquipment(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Vulshok Battlemaster").mana("{C}{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Mountain").attached("Bonesplitter", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Vulshok Battlemaster");
        game.resolveStack();
        assertThat(game.permanent("Bonesplitter"))
                .isAttachedTo("Vulshok Battlemaster")
                .isControlledBy(BOB);
        assertThat(game.permanent("Vulshok Battlemaster")).hasPowerToughness(4, 2);
        game.assertIllegal(
                "this player, zone or time is not the right one",
                () -> game.activate(ALICE, "Bonesplitter", targeting("Vulshok Battlemaster")));

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.assertIllegal(
                "cannot choose",
                () -> game.activate(BOB, "Bonesplitter", paying("Mountain"), targeting("Vulshok Battlemaster")));
        game.activate(BOB, "Bonesplitter", paying("Mountain"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Bonesplitter")).isAttachedTo("Hill Giant").isControlledBy(BOB);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(5, 3);
        assertThat(game.permanent("Vulshok Battlemaster")).hasPowerToughness(2, 2);
    }

    /** Haste: it attacks on the turn it enters. Without Equipment its ability resolves and does nothing. */
    @CardTest("Vulshok Battlemaster")
    @Rule({"702.10b", "508.1a", "603.6a"})
    void vulshokBattlemasterAttacksAtOnce(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Vulshok Battlemaster")
                                .battlefield("Spellbook")
                                .mana("{C}{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Vulshok Battlemaster");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Vulshok Battlemaster");
        game.resolve();
        assertThat(game.permanent("Vulshok Battlemaster")).has("haste").hasPowerToughness(2, 2);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Vulshok Battlemaster"));
        assertThat(game.permanent("Vulshok Battlemaster")).isAttacking().isTapped();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(18);
    }

    /** It left the battlefield before its ability resolves: no Equipment moves. */
    @CardTest("Vulshok Battlemaster")
    @Rule({"301.5b", "701.3b", "113.7a"})
    void vulshokBattlemasterMovesNothingIfItIsGone(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Vulshok Battlemaster")
                                .battlefield("Grizzly Bears", "Leonin Scimitar")
                                .mana("{C}{C}{C}{C}{R}"))
                .player(
                        BOB,
                        p -> p.battlefield("Hill Giant")
                                .attached("Bonesplitter", "Hill Giant")
                                .hand("Shock")
                                .mana("{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Vulshok Battlemaster");
        game.resolve();
        game.pass();
        game.cast(BOB, "Shock", targeting("Vulshok Battlemaster"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Vulshok Battlemaster");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Bonesplitter")).isAttachedTo("Hill Giant").isControlledBy(BOB);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(5, 3);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.battlefield(ALICE)).containsExactly("Grizzly Bears", "Leonin Scimitar");
    }

    /** Its ability triggers when it enters, and not later: an Equipment that is attached afterwards stays. */
    @CardTest("Vulshok Battlemaster")
    @Rule({"603.6a", "603.2"})
    void vulshokBattlemasterTakesEquipmentOnlyWhenItEnters(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Vulshok Battlemaster", "Grizzly Bears", "Leonin Scimitar")
                                .mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        // It was already there: the Equipment goes where its controller attaches it.
        assertThat(game.stack()).isEmpty();
        game.activate(ALICE, "Leonin Scimitar", targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Leonin Scimitar")).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Vulshok Battlemaster")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
    }

    // Disarm

    /**
     * On the turn of an opponent. The Equipment of both players leave the target and stay on the battlefield, the Aura
     * stays attached, and the Equipment of another creature stays too. Bonesplitter gives +2/+0, Leonin Scimitar +1/+1,
     * Holy Strength +1/+2 and Vulshok Battlegear +3/+3.
     */
    @CardTest("Disarm")
    @Rule({"701.3d", "117.1a", "301.5d"})
    void disarmUnattachesAllEquipmentFromACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Disarm")
                                .attached("Bonesplitter#alice", "Grizzly Bears")
                                .mana("{U}"))
                .player(
                        BOB,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant")
                                .attached("Bonesplitter#bob", "Grizzly Bears")
                                .attached("Leonin Scimitar", "Grizzly Bears")
                                .attached("Holy Strength", "Grizzly Bears")
                                .attached("Vulshok Battlegear", "Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(8, 5);

        game.pass();
        game.cast(ALICE, "Disarm", targeting("Grizzly Bears"));
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(8, 5);
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 4);
        assertThat(game.permanent("Holy Strength")).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Vulshok Battlegear")).isAttachedTo("Hill Giant");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(6, 6);
        assertThat(game.battlefield(ALICE)).containsExactly("Bonesplitter#alice");
        assertThat(game.permanent("#alice")).isControlledBy(ALICE).isUntapped();
        assertThat(game.battlefield(BOB))
                .containsExactlyInAnyOrder(
                        "Grizzly Bears",
                        "Hill Giant",
                        "Bonesplitter#bob",
                        "Leonin Scimitar",
                        "Holy Strength",
                        "Vulshok Battlegear");
        assertThat(game.graveyard(ALICE)).containsExactly("Disarm");
        assertThat(game.graveyard(BOB)).isEmpty();
    }

    /** Only a creature is a target, and a creature without Equipment is one: nothing happens to it. */
    @CardTest("Disarm")
    @Rule({"601.2c", "608.2c"})
    void disarmTargetsACreatureEvenWithoutEquipment(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Disarm").mana("{U}"))
                .player(
                        BOB,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant", "Leonin Scimitar")
                                .attached("Bonesplitter", "Hill Giant")
                                .attached("Holy Strength", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Disarm", targeting("Bonesplitter")));
        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Disarm", targeting("Leonin Scimitar")));
        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Disarm", targeting("Holy Strength")));
        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Disarm", targeting(BOB)));
        game.cast(ALICE, "Disarm", targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 4);
        assertThat(game.permanent("Holy Strength")).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Bonesplitter")).isAttachedTo("Hill Giant");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(5, 3);
        assertThat(game.graveyard(ALICE)).containsExactly("Disarm");
    }

    /** The Equipment is only unattached: its controller equips another creature with it afterwards. */
    @CardTest("Disarm")
    @Rule({"701.3d", "702.6a"})
    void disarmLeavesTheEquipmentReadyToEquipAgain(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Disarm")
                                .battlefield("Grizzly Bears", "Hill Giant")
                                .attached("Leonin Scimitar", "Grizzly Bears")
                                .mana("{U}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Disarm", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);

        game.activate(ALICE, "Leonin Scimitar", targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Leonin Scimitar")).isAttachedTo("Hill Giant");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(4, 4);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    /** The equip ability that is on the stack is not concerned: the Equipment is attached when it resolves. */
    @CardTest("Disarm")
    @Rule({"701.3d", "608.2c"})
    void disarmDoesNotStopAnEquipAbilityOnTheStack(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Leonin Scimitar").mana("{C}"))
                .player(BOB, p -> p.hand("Disarm").mana("{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Leonin Scimitar", targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Disarm", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        game.resolve();

        assertThat(game.permanent("Leonin Scimitar")).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
    }

    // Soul Nova

    /**
     * The attacking creature and its Equipment, of both players, are exiled to their owners. Its Aura is not exiled: it
     * goes to the graveyard for having nothing to enchant. The other attacker keeps its Equipment and deals its damage.
     */
    @CardTest("Soul Nova")
    @Rule({"701.13a", "108.3", "704.5m", "506.4"})
    void soulNovaExilesAnAttackingCreatureAndItsEquipment(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant", "Bonesplitter#loose")
                                .attached("Bonesplitter#worn", "Grizzly Bears")
                                .attached("Holy Strength", "Grizzly Bears")
                                .attached("Vulshok Battlegear", "Hill Giant"))
                .player(
                        BOB,
                        p -> p.hand("Soul Nova").battlefield("5 Plains").attached("Leonin Scimitar", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.pass();
        game.cast(BOB, "Soul Nova", paying("5 Plains"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Bonesplitter#worn");
        assertThat(game.exile(BOB)).containsExactly("Leonin Scimitar");
        assertThat(game.graveyard(ALICE)).containsExactly("Holy Strength");
        assertThat(game.graveyard(BOB)).containsExactly("Soul Nova");
        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder("Hill Giant", "Bonesplitter#loose", "Vulshok Battlegear");
        assertThat(game.battlefield(BOB)).containsOnly("Plains");
        assertThat(game.permanent("Vulshok Battlegear")).isAttachedTo("Hill Giant");
        assertThat(game.permanent("Hill Giant")).isAttacking().hasPowerToughness(6, 6);

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(14);
    }

    /** Not before combat, not a creature that does not attack, not a blocking creature, not an Equipment. */
    @CardTest("Soul Nova")
    @Rule({"601.2c", "506.3", "117.1a"})
    void soulNovaTargetsOnlyAnAttackingCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Hill Giant", "Grizzly Bears").attached("Bonesplitter", "Hill Giant"))
                .player(BOB, p -> p.hand("Soul Nova").battlefield("Craw Wurm", "5 Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.assertIllegal(
                "no legal targets", () -> game.cast(BOB, "Soul Nova", paying("5 Plains"), targeting("Hill Giant")));

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Craw Wurm", "Hill Giant"));
        game.pass();
        for (var target : new String[] {"Grizzly Bears", "Craw Wurm", "Bonesplitter"}) {
            game.assertIllegal(
                    "cannot choose", () -> game.cast(BOB, "Soul Nova", paying("5 Plains"), targeting(target)));
        }
        game.cast(BOB, "Soul Nova", paying("5 Plains"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder("Hill Giant", "Bonesplitter");
        assertThat(game.battlefield(ALICE)).containsExactly("Grizzly Bears");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.permanent("Craw Wurm")).hasDamage(0);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** The attacker of the player who casts it is a target too, and a creature without Equipment is exiled alone. */
    @CardTest("Soul Nova")
    @Rule({"601.2c", "701.13a"})
    void soulNovaExilesYourOwnAttackerWithoutEquipment(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Soul Nova")
                                .battlefield("Grizzly Bears", "Hill Giant", "Leonin Scimitar", "5 Plains")
                                .attached("Bonesplitter", "Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.cast(ALICE, "Soul Nova", paying("5 Plains"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.exile(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Bonesplitter")).isAttachedTo("Hill Giant");
        assertThat(game.permanent("Hill Giant")).isAttacking();
        assertThat(game.battlefield(ALICE)).contains("Leonin Scimitar", "Bonesplitter", "Hill Giant");
        assertThat(game.graveyard(ALICE)).containsExactly("Soul Nova");
    }

    /** The target left in response: the spell does nothing, and the Equipment stays on the battlefield. */
    @CardTest("Soul Nova")
    @Rule("608.2b")
    void soulNovaLeavesTheEquipmentIfTheCreatureIsGone(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Island")
                                .attached("Bonesplitter", "Grizzly Bears")
                                .hand("Unsummon"))
                .player(BOB, p -> p.hand("Soul Nova").battlefield("5 Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Soul Nova", paying("5 Plains"), targeting("Grizzly Bears"));
        game.pass();
        game.cast(ALICE, "Unsummon", paying("Island"), targeting("Grizzly Bears"));
        game.resolveStack();

        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder("Island", "Bonesplitter");
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Soul Nova");
    }

    // ---------------------------------------------------------------- Flayed Nim

    /** Carol is not concerned. Flayed Nim dies from the damage of the blocker, and its ability still resolves. */
    @CardTest("Flayed Nim")
    @Rule({"510.2", "603.2", "113.7a", "119.3"})
    void flayedNimMakesTheControllerOfTheBlockerLoseLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Flayed Nim"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .player(CAROL, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Flayed Nim")).hasPowerToughness(2, 2).hasExactTypes("creature", "skeleton");

        game.advanceTo(DECLARE_ATTACKERS, attacking(BOB, "Flayed Nim"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Flayed Nim"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.stack()).containsExactly("ability of Flayed Nim");
        assertThat(game.graveyard(ALICE)).containsExactly("Flayed Nim");
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(CAROL)).isEqualTo(20);
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
    }

    /** As a blocker, it makes the attacking player lose life. */
    @CardTest("Flayed Nim")
    @Rule({"510.1d", "603.2", "119.3"})
    void flayedNimMakesTheControllerOfTheAttackerLoseLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Flayed Nim"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Flayed Nim", "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.stack()).containsExactly("ability of Flayed Nim");
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.graveyard(ALICE)).containsExactly("Flayed Nim");
    }

    /** Combat damage to a player is only that damage: the ability does not trigger. */
    @CardTest("Flayed Nim")
    @Rule({"603.2", "120.3a"})
    void flayedNimDoesNotTriggerForDamageToAPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Flayed Nim"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Flayed Nim"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(18);
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    /** "That much life" is all the damage dealt, also beyond the toughness of the creature: four with Bonesplitter. */
    @CardTest("Flayed Nim")
    @Rule({"510.1c", "120.3e", "119.3"})
    void flayedNimMakesLoseAsMuchLifeAsTheDamageDealt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Flayed Nim").attached("Bonesplitter", "Flayed Nim"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Flayed Nim"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Flayed Nim"));
        game.advanceTo(COMBAT_DAMAGE);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** Damage to two creatures at once: the ability triggers for each of them, with its own amount. */
    @CardTest("Flayed Nim")
    @Rule({"510.1c", "603.2c", "119.3"})
    void flayedNimTriggersForEachCreatureItDamages(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Flayed Nim").attached("Bonesplitter", "Flayed Nim"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Wall of Air"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Flayed Nim"));
        game.advanceTo(
                DECLARE_BLOCKERS, blocking("Grizzly Bears", "Flayed Nim"), blocking("Wall of Air", "Flayed Nim"));
        game.advanceTo(
                COMBAT_DAMAGE,
                assigning("Flayed Nim", to("Grizzly Bears", 3), to("Wall of Air", 1)),
                ordering("Flayed Nim: 1", "Flayed Nim: 2"));
        assertThat(game.stack()).containsExactly("ability of Flayed Nim", "ability of Flayed Nim");
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();
        assertThat(game.life(BOB)).isIn(17, 19);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.permanent("Wall of Air")).hasDamage(1);
    }

    /** Damage that is not combat damage, from the ability that Viridian Longbow grants, makes nobody lose life. */
    @CardTest("Flayed Nim")
    @Rule({"120.2a", "603.2"})
    void flayedNimDoesNotTriggerForDamageOutsideCombat(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Flayed Nim").attached("Viridian Longbow", "Flayed Nim"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Flayed Nim: 2", targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Hill Giant")).hasDamage(1);
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** Holy Day prevents the combat damage: damage that is not dealt triggers nothing. */
    @CardTest("Flayed Nim")
    @Rule({"603.2g", "615.6"})
    void flayedNimDoesNotTriggerForPreventedDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Flayed Nim"))
                .player(
                        BOB,
                        p -> p.battlefield("Grizzly Bears").hand("Holy Day").mana("{W}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Holy Day");
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Flayed Nim"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Flayed Nim"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.permanent("Flayed Nim")).hasDamage(0);
    }

    /** Regenerated, it survives the combat in which it dealt its damage, and the life is still lost. */
    @CardTest("Flayed Nim")
    @Rule({"701.19a", "704.5g", "603.2"})
    void flayedNimRegeneratesAndStillMakesLoseLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Flayed Nim", "3 Swamp"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Flayed Nim"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Flayed Nim"));
        game.activate(ALICE, "Flayed Nim", paying("3 Swamp"));
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.stack()).containsExactly("ability of Flayed Nim");
        game.resolve();

        assertThat(game.permanent("Flayed Nim")).isTapped().hasDamage(0).isNotInCombat();
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest("Flayed Nim")
    @Rule({"614.8", "701.19a", "704.5g"})
    void flayedNimRegeneratesOnce(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Flayed Nim", "2 Mountain")
                                .mana("{C}{C}{B}")
                                .hand("2 Shock"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Flayed Nim");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent("Flayed Nim")).isUntapped();

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Flayed Nim"));
        game.resolve();
        assertThat(game.permanent("Flayed Nim")).isTapped().hasDamage(0);
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Flayed Nim"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains("Flayed Nim");
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest(table = """
            Flayed Nim | {G}{C}{C}
            Flayed Nim | {B}{C}
            Flayed Nim | {B}{B}
            """)
    @Rule({"118.3", "601.2h"})
    void flayedNimNeedsItsManaToRegenerate(Scenario scenario, String card, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card));

        assertThat(game.mana(ALICE)).isEqualTo(mana);
        assertThat(game.stack()).isEmpty();
    }
}
