package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.finding;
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
import static be.imgn.mtg.engine.testing.Step.DRAW;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** Cards of Mirrodin whose main ability is a triggered ability. */
class MirrodinTriggeredTest {
    // Contaminated Bond

    @CardTest("Contaminated Bond")
    @Rule({"508.3a", "119.3", "303.4e"})
    void contaminatedBondCostsTheControllerOfTheAttackerThreeLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Contaminated Bond").mana("{C}{B}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Contaminated Bond", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Contaminated Bond"))
                .isAttachedTo("Grizzly Bears")
                .isControlledBy(ALICE);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(BOB, DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        assertThat(game.stack()).containsExactly("ability of Contaminated Bond");
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.life(ALICE)).isEqualTo(20);

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Contaminated Bond")
    @Rule({"509.3a", "119.3"})
    void contaminatedBondCostsTheControllerOfTheBlockerThreeLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Hill Giant").attached("Contaminated Bond", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Hill Giant"));
        assertThat(game.stack()).containsExactly("ability of Contaminated Bond");
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Contaminated Bond")
    @Rule({"508.3a", "509.3a"})
    void contaminatedBondIgnoresOtherCreaturesInCombat(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Hill Giant").attached("Contaminated Bond", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Hill Giant"));
        assertThat(game.stack()).isEmpty();

        game.advanceTo(BOB, DECLARE_ATTACKERS, attacking("Horned Turtle"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(BOB, END);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Contaminated Bond")
    @Rule({"508.3a", "119.3"})
    void contaminatedBondOnYourOwnCreatureCostsYouLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Contaminated Bond", "Grizzly Bears"))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(CAROL, "Grizzly Bears"));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.life(CAROL)).isEqualTo(20);
    }

    @CardTest("Contaminated Bond")
    @Rule({"508.3a", "303.4e"})
    void contaminatedBondCostsNeitherItsControllerNorTheAttackedPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.attached("Contaminated Bond", "Grizzly Bears"))
                .player(BOB)
                .player(CAROL, p -> p.battlefield("Grizzly Bears"))
                .startAt(CAROL, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(BOB, "Grizzly Bears"));
        assertThat(game.stack()).containsExactly("ability of Contaminated Bond");
        game.resolve();

        assertThat(game.life(CAROL)).isEqualTo(17);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    // Dross Harvester

    @CardTest("Dross Harvester")
    @Rule({"603.2b", "119.3"})
    void drossHarvesterCostsFourLifeAtYourEndStepOnly(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Dross Harvester"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Dross Harvester")).hasPowerToughness(4, 4).has("protection from white");
        game.advanceTo(END);
        assertThat(game.stack()).containsExactly("ability of Dross Harvester");
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.life(BOB)).isEqualTo(20);

        game.advanceTo(BOB, END);
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest(table = """
            Alice | Eager Cadet
            Bob   | Hill Giant
            Bob   | Ornithopter
            """)
    @Rule({"700.4", "119.3"})
    void drossHarvesterGainsTwoLifeWhenAnyCreatureDies(Scenario scenario, String controller, String creature) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Dross Harvester", "Eager Cadet")
                                .hand("Lightning Blast")
                                .mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Lightning Blast", targeting(creature));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Dross Harvester");
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(22);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Dross Harvester")
    @Rule({"603.10a", "603.2c", "700.4"})
    void drossHarvesterSeesTheCreaturesThatDieWithIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Dross Harvester", "Eager Cadet")
                                .hand("Wrath of God")
                                .mana("{C}{C}{W}{W}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrath of God");
        game.resolve(
                ordering("Dross Harvester", "Eager Cadet"),
                ordering("Dross Harvester: 1", "Dross Harvester: 2", "Dross Harvester: 3"));
        assertThat(game.stack())
                .containsExactly(
                        "ability of Dross Harvester", "ability of Dross Harvester", "ability of Dross Harvester");
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(26);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Dross Harvester")
    @Rule("700.4")
    void drossHarvesterGainsNothingWhenNoCreatureDies(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Dross Harvester")
                                .hand("Unsummon", "Shatter")
                                .mana("{U}{C}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Unsummon", targeting("Hill Giant"));
        game.resolve();
        assertThat(game.hand(BOB)).containsExactly("Hill Giant");
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Shatter", targeting("Rod of Ruin"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Dross Harvester")
    @Rule({"702.16b", "702.16f"})
    void drossHarvesterIsProtectedFromWhite(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Dross Harvester"))
                .player(
                        BOB,
                        p -> p.battlefield("Eager Cadet", "Grizzly Bears", "Plains", "Mountain")
                                .hand("Pacifism", "Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose",
                () -> game.cast(BOB, "Pacifism", paying("Plains", "Mountain"), targeting("Dross Harvester")));
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Dross Harvester"));
        game.resolve();
        assertThat(game.permanent("Dross Harvester")).hasDamage(2);

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Dross Harvester"));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", "Dross Harvester")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Dross Harvester"));
        assertThat(game.permanent("Grizzly Bears")).isBlocking();
    }

    // Goblin Dirigible and Goblin War Wagon

    @CardTest(table = """
            Goblin Dirigible | 4 | 4 | 4 Mountain
            Goblin War Wagon | 3 | 3 | 2 Mountain
            """)
    @Rule({"502.3", "603.5", "118.12"})
    void staysTappedUnlessItsControllerPaysDuringTheirUpkeep(
            Scenario scenario, String card, int power, int toughness, String lands) {
        var game = scenario.player(ALICE, p -> p.tapped(card, "Forest").battlefield("4 Mountain"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent(card)).isTapped().hasPowerToughness(power, toughness);
        assertThat(game.permanent("Forest")).isUntapped();
        assertThat(game.stack()).containsExactly("ability of " + card);

        game.resolve(accepting(), paying(lands));
        assertThat(game.permanent(card)).isUntapped();
        assertThat(game.battlefield(ALICE).stream().filter("Mountain"::equals).count())
                .isEqualTo(4);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest(table = """
            Goblin Dirigible
            Goblin War Wagon
            """)
    @Rule({"502.3", "603.5"})
    void staysTappedWhenItsControllerDeclinesToPay(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.tapped(card).battlefield("4 Mountain"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve(declining());
        assertThat(game.permanent(card)).isTapped();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(card)).isTapped();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent(card)).isTapped();
        assertThat(game.stack()).containsExactly("ability of " + card);
    }

    @CardTest(table = """
            Goblin Dirigible | 3 Mountain
            Goblin War Wagon | Mountain
            """)
    @Rule({"118.3", "118.12"})
    void cannotBeUntappedForLessThanItsPrice(Scenario scenario, String card, String lands) {
        var game = scenario.player(ALICE, p -> p.tapped(card).battlefield(lands))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        // A cost that cannot be paid fully cannot be chosen, and nothing is paid in part.
        game.assertIllegal("cannot pay", () -> game.resolve(accepting(), paying(lands)));
        assertThat(game.stack()).containsExactly("ability of " + card);
        assertThat(game.permanent("Mountain")).isUntapped();
        game.resolve(declining());

        assertThat(game.permanent(card)).isTapped();
        assertThat(game.permanent("Mountain")).isUntapped();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.stack()).isEmpty();
    }

    @CardTest(table = """
            Goblin Dirigible | 4 Mountain
            Goblin War Wagon | 2 Mountain
            """)
    @Rule({"118.3c", "605.3a", "118.12"})
    void isUntappedByTappingLandsWhileTheManaPoolIsEmpty(Scenario scenario, String card, String lands) {
        var game = scenario.player(ALICE, p -> p.tapped(card).battlefield(lands))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        // The pool is empty, but mana abilities may be activated when the effect asks for the payment.
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve(accepting(), paying(lands));

        assertThat(game.permanent(card)).isUntapped();
        assertThat(game.permanent("Mountain")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.stack()).isEmpty();
    }

    @CardTest(table = """
            Goblin Dirigible
            Goblin War Wagon
            """)
    @Rule({"502.3", "603.2b"})
    void triggersEvenWhenUntappedAndAnotherEffectUntapsIt(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Island").hand("Twiddle"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent(card)).isUntapped();
        assertThat(game.stack()).containsExactly("ability of " + card);
        game.resolve(declining());
        assertThat(game.permanent(card)).isUntapped();

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        assertThat(game.permanent(card)).isTapped();
        game.advanceTo(POSTCOMBAT_MAIN);
        game.cast(ALICE, "Twiddle", paying("Island"), targeting(card));
        game.resolve(accepting(), choosing("1"));

        assertThat(game.permanent(card)).isUntapped();
    }

    @CardTest("Goblin Dirigible")
    @Rule("702.9b")
    void goblinDirigibleFlies(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Goblin Dirigible"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Wind Drake"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Goblin Dirigible")).has("flying");
        game.advanceTo(DECLARE_ATTACKERS, attacking("Goblin Dirigible"));
        game.assertIllegal(
                "block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Goblin Dirigible")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wind Drake", "Goblin Dirigible"));
        assertThat(game.permanent("Wind Drake")).isBlocking();
    }

    // Leonin Elder

    @CardTest("Leonin Elder")
    @Rule({"603.6a", "603.5", "119.3"})
    void leoninElderMayGainLifeForYourArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Leonin Elder").hand("2 Ornithopter"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Ornithopter");
        assertThat(game.stack()).containsExactly("Ornithopter");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Leonin Elder");
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve(accepting());
        assertThat(game.life(ALICE)).isEqualTo(21);

        game.cast(ALICE, "Ornithopter");
        game.resolve();
        game.resolve(declining());
        assertThat(game.life(ALICE)).isEqualTo(21);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Leonin Elder")
    @Rule("603.6a")
    void leoninElderSeesTheArtifactsOfOpponentsAndThoseThatAreNotCast(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Leonin Elder"))
                .player(
                        BOB,
                        p -> p.battlefield("4 Swamp")
                                .hand("Rod of Ruin", "Zombify")
                                .graveyard("Yotian Soldier")
                                .mana("{C}{C}{C}{C}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Rod of Ruin");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Leonin Elder");
        game.resolve(accepting());
        assertThat(game.life(ALICE)).isEqualTo(21);
        assertThat(game.life(BOB)).isEqualTo(20);

        game.cast(BOB, "Zombify", paying("4 Swamp"), targeting("Yotian Soldier"));
        game.resolve();
        assertThat(game.battlefield(BOB)).contains("Yotian Soldier");
        assertThat(game.stack()).containsExactly("ability of Leonin Elder");
        game.resolve(accepting());
        assertThat(game.life(ALICE)).isEqualTo(22);
    }

    @CardTest("Leonin Elder")
    @Rule("603.6a")
    void leoninElderIgnoresPermanentsThatAreNotArtifacts(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Leonin Elder")
                                .hand("Forest", "Grizzly Bears", "Holy Strength")
                                .mana("{C}{G}{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Forest");
        assertThat(game.stack()).isEmpty();
        game.cast(ALICE, "Holy Strength", targeting("Leonin Elder"));
        game.resolve();
        assertThat(game.stack()).isEmpty();
        game.cast(ALICE, "Grizzly Bears");
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Leonin Elder", "Forest", "Holy Strength", "Grizzly Bears");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    // Looming Hoverguard

    @CardTest("Looming Hoverguard")
    @Rule({"603.6a", "603.3d", "702.9b"})
    void loomingHoverguardPutsAnArtifactOnTopOfTheLibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Looming Hoverguard")
                                .battlefield("Ornithopter")
                                .mana("{C}{C}{C}{C}{U}{U}"))
                .player(
                        BOB,
                        p -> p.battlefield("Rod of Ruin", "Grizzly Bears", "Forest")
                                .library("Shock", "Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Looming Hoverguard");
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Forest")));
        game.resolve(targeting("Rod of Ruin"));
        assertThat(game.stack()).containsExactly("ability of Looming Hoverguard");
        assertThat(game.permanent("Looming Hoverguard")).hasPowerToughness(3, 3).has("flying");
        game.resolve();

        assertThat(game.library(BOB)).containsExactly("Rod of Ruin", "Shock", "Island");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Forest");
        assertThat(game.battlefield(ALICE)).containsExactly("Ornithopter", "Looming Hoverguard");
        assertThat(game.library(ALICE)).hasSize(20);
    }

    @CardTest("Looming Hoverguard")
    @Rule("603.3d")
    void loomingHoverguardMustTakeYourOwnArtifactIfItIsTheOnlyOne(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Looming Hoverguard")
                                .battlefield("Ornithopter")
                                .library("Shock")
                                .mana("{C}{C}{C}{C}{U}{U}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Looming Hoverguard");
        game.resolve(targeting("Ornithopter"));
        game.resolve();

        assertThat(game.library(ALICE)).containsExactly("Ornithopter", "Shock");
        assertThat(game.battlefield(ALICE)).containsExactly("Looming Hoverguard");
    }

    @CardTest("Looming Hoverguard")
    @Rule("603.3d")
    void loomingHoverguardDoesNothingWithoutAnArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Looming Hoverguard").battlefield("Forest").mana("{C}{C}{C}{C}{U}{U}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Looming Hoverguard");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Forest", "Looming Hoverguard");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest("Looming Hoverguard")
    @Rule({"108.3", "704.5m"})
    void loomingHoverguardPutsAStolenArtifactInTheLibraryOfItsOwner(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Looming Hoverguard")
                                .battlefield("Rod of Ruin")
                                .library("Shock")
                                .mana("{C}{C}{C}{C}{U}{U}"))
                .player(BOB, p -> p.attached("Steal Artifact", "Rod of Ruin").library("Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Rod of Ruin")).isControlledBy(BOB);
        game.cast(ALICE, "Looming Hoverguard");
        game.resolve(targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.library(ALICE)).containsExactly("Rod of Ruin", "Shock");
        assertThat(game.library(BOB)).containsExactly("Island");
        assertThat(game.graveyard(BOB)).containsExactly("Steal Artifact");
    }

    // Lumengrid Sentinel

    @CardTest("Lumengrid Sentinel")
    @Rule({"603.6a", "603.3d", "603.5"})
    void lumengridSentinelMayTapAPermanentWhenYourArtifactEnters(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Lumengrid Sentinel").hand("2 Ornithopter"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Lumengrid Sentinel")).hasPowerToughness(1, 2).has("flying");
        game.cast(ALICE, "Ornithopter");
        game.resolve(targeting("Hill Giant"));
        assertThat(game.stack()).containsExactly("ability of Lumengrid Sentinel");
        assertThat(game.permanent("Hill Giant")).isUntapped();
        game.resolve(accepting());
        assertThat(game.permanent("Hill Giant")).isTapped();

        game.cast(ALICE, "Ornithopter");
        game.resolve(targeting("Forest"));
        game.resolve(declining());
        assertThat(game.permanent("Forest")).isUntapped();
    }

    @CardTest("Lumengrid Sentinel")
    @Rule("603.6a")
    void lumengridSentinelIgnoresTheArtifactsOfOpponentsAndOtherPermanents(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lumengrid Sentinel", "Forest#old").hand("Grizzly Bears", "Forest#new"))
                .player(BOB, p -> p.hand("Ornithopter"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Ornithopter");
        game.resolve();
        assertThat(game.battlefield(BOB)).containsExactly("Ornithopter");
        assertThat(game.stack()).isEmpty();

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.play(ALICE, "Forest#new");
        assertThat(game.stack()).isEmpty();
        game.cast(ALICE, "Grizzly Bears", paying("Forest#old", "Forest#new"));
        game.resolve();
        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Lumengrid Sentinel")
    @Rule({"603.6a", "115.1d"})
    void lumengridSentinelCanTapAnyPermanentIncludingYourOwn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lumengrid Sentinel", "Glorious Anthem")
                                .hand("Ornithopter"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Ornithopter");
        game.resolve(targeting("Glorious Anthem"));
        game.resolve(accepting());

        assertThat(game.permanent("Glorious Anthem")).isTapped();
        assertThat(game.permanent("Ornithopter")).isUntapped();
        assertThat(game.permanent("Lumengrid Sentinel")).isUntapped();
    }

    // Luminous Angel

    @CardTest("Luminous Angel")
    @Rule({"603.2b", "603.5", "111.2", "111.4"})
    void luminousAngelMayCreateASpiritDuringYourUpkeep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Luminous Angel"))
                .player(BOB)
                .startAt(BOB, END);

        assertThat(game.permanent("Luminous Angel")).hasPowerToughness(4, 4).has("flying");
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Luminous Angel");
        game.resolve(accepting());

        assertThat(game.battlefield(ALICE)).containsExactly("Luminous Angel", "Spirit Token");
        assertThat(game.permanent("Spirit Token"))
                .hasPowerToughness(1, 1)
                .hasExactColors("white")
                .hasExactTypes("creature", "spirit")
                .has("flying")
                .isControlledBy(ALICE);
        assertThat(game.battlefield(BOB)).isEmpty();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).isEmpty();
        game.advanceTo(ALICE, UPKEEP);
        game.resolve(accepting());
        assertThat(game.battlefield(ALICE)).containsExactly("Luminous Angel", "Spirit Token", "Spirit Token");
    }

    @CardTest("Luminous Angel")
    @Rule("603.5")
    void luminousAngelMayCreateNothing(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Luminous Angel"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve(declining());

        assertThat(game.battlefield(ALICE)).containsExactly("Luminous Angel");
        assertThat(game.stack()).isEmpty();
    }

    // Mind's Eye

    @CardTest("Mind's Eye")
    @Rule({"121.1", "118.12", "603.5"})
    void mindsEyeDrawsForOneManaWhenAnOpponentDraws(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mind's Eye", "2 Mountain"))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        assertThat(game.hand(BOB)).hasSize(1);
        assertThat(game.stack()).containsExactly("ability of Mind's Eye");
        game.resolve(accepting(), paying("Mountain"));

        assertThat(game.hand(ALICE)).containsExactly("Plains");
        assertThat(game.hand(BOB)).hasSize(1);
        assertThat(game.battlefield(ALICE)).containsExactly("Mind's Eye", "Mountain", "Mountain");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Mind's Eye")
    @Rule({"118.12", "603.5"})
    void mindsEyeDrawsNothingWhenItsControllerDoesNotPay(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mind's Eye", "Mountain"))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        game.resolve(declining());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.permanent("Mountain")).isUntapped();
    }

    @CardTest("Mind's Eye")
    @Rule("118.3")
    void mindsEyeDrawsNothingWithoutMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mind's Eye"))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        assertThat(game.stack()).containsExactly("ability of Mind's Eye");
        game.assertIllegal("cannot pay", () -> game.resolve(accepting()));
        assertThat(game.stack()).containsExactly("ability of Mind's Eye");
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve(declining());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).hasSize(20);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Mind's Eye")
    @Rule({"118.3c", "605.3a", "118.12"})
    void mindsEyeIsPaidByTappingALandWhileTheManaPoolIsEmpty(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mind's Eye", "Mountain"))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent("Mountain")).isUntapped();
        game.resolve(accepting(), paying("Mountain"));

        assertThat(game.permanent("Mountain")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.hand(ALICE)).containsExactly("Plains");
        assertThat(game.library(ALICE)).hasSize(19);
    }

    @CardTest("Mind's Eye")
    @Rule("118.3")
    void mindsEyeCannotBePaidWithATappedLand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mind's Eye").tapped("Mountain"))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        game.assertIllegal("cannot pay", () -> game.resolve(accepting(), paying("Mountain")));
        game.resolve(declining());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.permanent("Mountain")).isTapped();
    }

    @CardTest("Mind's Eye")
    @Rule("603.2")
    void mindsEyeIgnoresTheDrawsOfItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mind's Eye", "Mountain"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, DRAW);

        assertThat(game.hand(ALICE)).hasSize(1);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Mind's Eye")
    @Rule({"121.2", "603.2c"})
    void mindsEyeTriggersForEachCardThatAnOpponentDraws(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mind's Eye", "3 Mountain"))
                .player(BOB, p -> p.hand("Inspiration").mana("{C}{C}{C}{U}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Inspiration", targeting(BOB));
        game.resolve(ordering("Mind's Eye: 1", "Mind's Eye: 2"));
        assertThat(game.hand(BOB)).hasSize(2);
        assertThat(game.stack()).containsExactly("ability of Mind's Eye", "ability of Mind's Eye");

        game.resolve(accepting(), paying("Mountain"));
        assertThat(game.hand(ALICE)).hasSize(1);
        game.resolve(accepting(), paying("Mountain"));
        assertThat(game.hand(ALICE)).hasSize(2);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Mind's Eye")
    @Rule({"102.2", "603.2"})
    void mindsEyeWatchesEveryOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mind's Eye", "2 Mountain"))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        game.resolve(accepting(), paying("Mountain"));
        assertThat(game.hand(ALICE)).hasSize(1);

        game.advanceTo(CAROL, DRAW);
        assertThat(game.stack()).containsExactly("ability of Mind's Eye");
        game.resolve(accepting(), paying("Mountain"));
        assertThat(game.hand(ALICE)).hasSize(2);
        assertThat(game.hand(CAROL)).hasSize(1);
    }

    @CardTest("Mind's Eye")
    @Rule({"603.2", "102.2"})
    void mindsEyeOfAnOpponentAnswersTheCardThatMindsEyeDraws(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mind's Eye", "Mountain"))
                .player(BOB, p -> p.battlefield("Mind's Eye", "Forest"))
                .startAt(ALICE, END);

        game.advanceTo(BOB, DRAW);
        assertThat(game.stack()).containsExactly("ability of Mind's Eye");
        game.resolve(accepting(), paying("Mountain"));
        assertThat(game.hand(ALICE)).hasSize(1);
        assertThat(game.stack()).containsExactly("ability of Mind's Eye");

        game.resolve(accepting(), paying("Forest"));
        assertThat(game.hand(BOB)).hasSize(2);
        assertThat(game.stack()).containsExactly("ability of Mind's Eye");
        game.resolve(declining());
        assertThat(game.hand(ALICE)).hasSize(1);
        assertThat(game.stack()).isEmpty();
    }

    // Molder Slug

    @CardTest("Molder Slug")
    @Rule({"603.2b", "701.21a"})
    void molderSlugMakesEachPlayerSacrificeAnArtifactDuringTheirUpkeep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Molder Slug", "Ornithopter", "Rod of Ruin", "Forest"))
                .player(BOB, p -> p.battlefield("Yotian Soldier", "Spellbook", "Grizzly Bears"))
                .startAt(BOB, END);

        assertThat(game.permanent("Molder Slug")).hasPowerToughness(4, 6);
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Molder Slug");
        game.assertIllegal("cannot choose", () -> game.resolve(sacrificing("Forest")));
        game.resolve(sacrificing("Rod of Ruin"));
        assertThat(game.graveyard(ALICE)).containsExactly("Rod of Ruin");
        assertThat(game.battlefield(ALICE)).containsExactly("Molder Slug", "Ornithopter", "Forest");
        assertThat(game.battlefield(BOB)).containsExactly("Yotian Soldier", "Spellbook", "Grizzly Bears");

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Molder Slug");
        game.resolve(by(BOB, sacrificing("Yotian Soldier")));
        assertThat(game.graveyard(BOB)).containsExactly("Yotian Soldier");
        assertThat(game.battlefield(BOB)).containsExactly("Spellbook", "Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Molder Slug", "Ornithopter", "Forest");
    }

    @CardTest("Molder Slug")
    @Rule({"603.2b", "701.21a"})
    void molderSlugTakesNothingFromAPlayerWithoutArtifacts(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Molder Slug", "Forest"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .player(CAROL, p -> p.battlefield("Spellbook", "Grizzly Bears"))
                .startAt(CAROL, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Molder Slug");
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Molder Slug", "Forest");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.battlefield(CAROL)).containsExactly("Spellbook", "Grizzly Bears");

        game.advanceTo(BOB, UPKEEP);
        game.resolve();
        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.battlefield(CAROL)).containsExactly("Spellbook", "Grizzly Bears");

        game.advanceTo(CAROL, UPKEEP);
        game.resolve();
        assertThat(game.battlefield(CAROL)).containsExactly("Grizzly Bears");
    }

    // Moriok Scavenger

    @CardTest("Moriok Scavenger")
    @Rule({"603.6a", "603.3d", "603.5"})
    void moriokScavengerMayReturnAnArtifactCreatureCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Moriok Scavenger")
                                .graveyard("Ornithopter", "Grizzly Bears", "Rod of Ruin")
                                .mana("{C}{C}{C}{B}"))
                .player(BOB, p -> p.graveyard("Yotian Soldier"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Moriok Scavenger");
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Rod of Ruin")));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Yotian Soldier")));
        game.resolve(targeting("Ornithopter"));
        assertThat(game.permanent("Moriok Scavenger")).hasPowerToughness(2, 3);
        assertThat(game.stack()).containsExactly("ability of Moriok Scavenger");
        game.resolve(accepting());

        assertThat(game.hand(ALICE)).containsExactly("Ornithopter");
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears", "Rod of Ruin");
        assertThat(game.graveyard(BOB)).containsExactly("Yotian Soldier");
    }

    @CardTest("Moriok Scavenger")
    @Rule("603.5")
    void moriokScavengerMayLeaveTheCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Moriok Scavenger").graveyard("Ornithopter").mana("{C}{C}{C}{B}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Moriok Scavenger");
        game.resolve(targeting("Ornithopter"));
        game.resolve(declining());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Ornithopter");
    }

    @CardTest("Moriok Scavenger")
    @Rule("603.3d")
    void moriokScavengerDoesNothingWithoutAnArtifactCreatureCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Moriok Scavenger")
                                .graveyard("Grizzly Bears", "Rod of Ruin")
                                .mana("{C}{C}{C}{B}"))
                .player(BOB, p -> p.graveyard("Yotian Soldier"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Moriok Scavenger");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Moriok Scavenger");
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears", "Rod of Ruin");
    }

    // Necrogen Mists

    @CardTest("Necrogen Mists")
    @Rule({"603.2b", "701.9a"})
    void necrogenMistsMakesEachPlayerDiscardDuringTheirUpkeep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Necrogen Mists").hand("Forest", "Shock"))
                .player(BOB, p -> p.hand("Island", "Hill Giant"))
                .player(CAROL, p -> p.hand("Swamp"))
                .startAt(CAROL, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Necrogen Mists");
        game.resolve(discarding("Shock"));
        assertThat(game.graveyard(ALICE)).containsExactly("Shock");
        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.hand(BOB)).containsExactly("Island", "Hill Giant");
        assertThat(game.hand(CAROL)).containsExactly("Swamp");

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Necrogen Mists");
        game.resolve(by(BOB, discarding("Island")));
        assertThat(game.graveyard(BOB)).containsExactly("Island");
        assertThat(game.hand(BOB)).containsExactly("Hill Giant");
        assertThat(game.hand(CAROL)).containsExactly("Swamp");

        game.advanceTo(CAROL, UPKEEP);
        game.resolve();
        assertThat(game.graveyard(CAROL)).containsExactly("Swamp");
        assertThat(game.hand(CAROL)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Shock");
    }

    @CardTest("Necrogen Mists")
    @Rule({"603.2b", "701.9a"})
    void necrogenMistsTakesNothingFromAnEmptyHand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Necrogen Mists"))
                .player(BOB, p -> p.hand("Island"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Necrogen Mists");
        game.resolve();

        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.hand(BOB)).containsExactly("Island");
        assertThat(game.graveyard(BOB)).isEmpty();
    }

    // Psychic Membrane

    @CardTest("Psychic Membrane")
    @Rule({"509.3a", "603.5", "121.1"})
    void psychicMembraneMayDrawWhenItBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Psychic Membrane").library("Shock", "Island"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        assertThat(game.permanent("Psychic Membrane")).hasPowerToughness(0, 3).has("defender");
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Psychic Membrane", "Grizzly Bears"));
        assertThat(game.stack()).containsExactly("ability of Psychic Membrane");
        game.resolve(accepting());
        assertThat(game.hand(ALICE)).containsExactly("Shock");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.battlefield(ALICE)).containsExactly("Psychic Membrane");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.hand(ALICE)).containsExactly("Shock");
    }

    @CardTest("Psychic Membrane")
    @Rule("603.5")
    void psychicMembraneMayBlockWithoutDrawing(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Psychic Membrane"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Psychic Membrane", "Grizzly Bears"));
        game.resolve(declining());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).hasSize(20);
    }

    @CardTest("Psychic Membrane")
    @Rule("509.3a")
    void psychicMembraneDrawsNothingWhenItDoesNotBlock(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Psychic Membrane", "Horned Turtle"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Eager Cadet"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Grizzly Bears"));

        assertThat(game.stack()).isEmpty();
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(19);
    }

    @CardTest("Psychic Membrane")
    @Rule("702.3b")
    void psychicMembraneCannotAttack(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Psychic Membrane", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot attack",
                () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Psychic Membrane", "Grizzly Bears")));
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        assertThat(game.permanent("Psychic Membrane")).isNotInCombat().isUntapped();
    }

    // Rustspore Ram

    @CardTest("Rustspore Ram")
    @Rule({"603.6a", "603.3d", "701.8a"})
    void rustsporeRamDestroysAnEquipment(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Rustspore Ram").battlefield("Rod of Ruin").mana("{C}{C}{C}{C}"))
                .player(
                        BOB,
                        p -> p.battlefield("Grizzly Bears", "Ornithopter").attached("Bonesplitter", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 2);
        game.cast(ALICE, "Rustspore Ram");
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Rod of Ruin")));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Ornithopter")));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Rustspore Ram")));
        game.resolve(targeting("Bonesplitter"));
        assertThat(game.permanent("Rustspore Ram"))
                .hasPowerToughness(1, 3)
                .hasExactTypes("artifact", "creature", "sheep");
        assertThat(game.stack()).containsExactly("ability of Rustspore Ram");
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Bonesplitter");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Ornithopter");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.battlefield(ALICE)).containsExactly("Rod of Ruin", "Rustspore Ram");
    }

    @CardTest("Rustspore Ram")
    @Rule("603.3d")
    void rustsporeRamMustDestroyYourOwnEquipmentIfItIsTheOnlyOne(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Rustspore Ram")
                                .battlefield("Leonin Scimitar")
                                .mana("{C}{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Rustspore Ram");
        game.resolve(targeting("Leonin Scimitar"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Leonin Scimitar");
        assertThat(game.battlefield(ALICE)).containsExactly("Rustspore Ram");
    }

    @CardTest("Rustspore Ram")
    @Rule("603.3d")
    void rustsporeRamDoesNothingWithoutAnEquipment(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Rustspore Ram").mana("{C}{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Rustspore Ram");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Rustspore Ram");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin", "Ornithopter");
    }

    // The Slith

    @CardTest(table = """
            Slith Ascendant  | flying
            Slith Firewalker | haste
            Slith Predator   | trample
            """)
    @Rule({"702.9a", "702.10a", "702.19a"})
    void slithHasItsKeyword(Scenario scenario, String card, String keyword) {
        var game = scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent(card)).hasPowerToughness(1, 1).has(keyword).hasExactTypes("creature", "slith");
    }

    @CardTest(table = """
            Slith Ascendant
            Slith Firewalker
            Slith Predator
            Slith Strider
            """)
    @Rule({"510.2", "510.3a", "122.1a"})
    void slithGrowsEachTimeItDealsCombatDamageToAPlayer(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card, "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.stack()).containsExactly("ability of " + card);
        assertThat(game.permanent(card)).hasPowerToughness(1, 1);
        game.resolve();
        assertThat(game.permanent(card)).hasCounters(1, "+1/+1").hasPowerToughness(2, 2);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);

        game.advanceTo(ALICE, DECLARE_ATTACKERS, attacking(card));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(15);
        game.resolve();
        assertThat(game.permanent(card)).hasCounters(2, "+1/+1").hasPowerToughness(3, 3);
    }

    @CardTest(table = """
            Slith Ascendant
            Slith Firewalker
            Slith Strider
            """)
    @Rule({"510.1c", "603.2"})
    void slithDoesNotGrowWhenItDamagesACreature(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Ornithopter", card));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.permanent("Ornithopter")).hasDamage(1);
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent(card)).hasCounters(0, "+1/+1").hasPowerToughness(1, 1);
    }

    @CardTest(table = """
            Slith Ascendant
            Slith Firewalker
            Slith Predator
            Slith Strider
            """)
    @Rule("603.2g")
    void slithDoesNotGrowWhenItsCombatDamageIsPrevented(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Plains").hand("Holy Day"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.pass();
        game.cast(BOB, "Holy Day", paying("Plains"));
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent(card)).hasCounters(0, "+1/+1").hasPowerToughness(1, 1);
    }

    @CardTest("Slith Firewalker")
    @Rule({"702.10b", "302.6"})
    void slithFirewalkerAttacksAndGrowsTheTurnItEnters(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Slith Firewalker", "Slith Strider").mana("{R}{R}{C}{U}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Slith Firewalker");
        game.resolve();
        game.cast(ALICE, "Slith Strider");
        game.resolve();
        game.assertIllegal(
                "attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Slith Firewalker", "Slith Strider")));
        game.advanceTo(DECLARE_ATTACKERS, attacking("Slith Firewalker"));
        game.advanceTo(COMBAT_DAMAGE);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.permanent("Slith Firewalker")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Slith Strider")).hasPowerToughness(1, 1);
    }

    @CardTest("Slith Ascendant")
    @Rule("702.9b")
    void slithAscendantIsOnlyBlockedByCreaturesWithFlyingOrReach(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Slith Ascendant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Canopy Spider"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Slith Ascendant"));
        game.assertIllegal(
                "block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Slith Ascendant")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Canopy Spider", "Slith Ascendant"));

        assertThat(game.permanent("Canopy Spider")).isBlocking();
    }

    @CardTest("Slith Predator")
    @Rule({"702.19b", "603.2"})
    void slithPredatorDoesNotGrowWhenItCannotTrampleOverItsBlocker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Slith Predator"))
                .player(BOB, p -> p.battlefield("Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Slith Predator"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Ornithopter", "Slith Predator"));
        game.assertIllegal(
                "must assign lethal damage",
                () -> game.advanceTo(COMBAT_DAMAGE, assigning("Slith Predator", to("Bob", 1))));
        game.advanceTo(COMBAT_DAMAGE, assigning("Slith Predator", to("Ornithopter", 1)));

        assertThat(game.permanent("Ornithopter")).hasDamage(1);
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Slith Predator")).hasCounters(0, "+1/+1").hasPowerToughness(1, 1);
    }

    @CardTest("Slith Predator")
    @Rule({"702.19b", "510.3a"})
    void slithPredatorGrowsWhenItTramplesOverABlocker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Slith Predator").counters("Slith Predator", 2, "+1/+1"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Slith Predator")).hasPowerToughness(3, 3);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Slith Predator"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", "Slith Predator"));
        game.advanceTo(COMBAT_DAMAGE, assigning("Slith Predator", to("Eager Cadet", 1), to("Bob", 2)));
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.stack()).containsExactly("ability of Slith Predator");
        game.resolve();

        assertThat(game.permanent("Slith Predator")).hasCounters(3, "+1/+1").hasPowerToughness(4, 4);
    }

    @CardTest("Slith Strider")
    @Rule({"509.3c", "121.1"})
    void slithStriderDrawsOneCardWhenItBecomesBlocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Slith Strider").library("Shock", "Island"))
                .player(BOB, p -> p.battlefield("Ornithopter", "Steel Wall"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Slith Strider"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(
                DECLARE_BLOCKERS, blocking("Ornithopter", "Slith Strider"), blocking("Steel Wall", "Slith Strider"));
        assertThat(game.stack()).containsExactly("ability of Slith Strider");
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Slith Strider")
    @Rule("509.3c")
    void slithStriderDrawsNothingWhenItIsNotBlockedOrAnotherCreatureIs(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Slith Strider", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Steel Wall"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Slith Strider", "Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Steel Wall", "Grizzly Bears"));

        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
    }

    // Solemn Simulacrum

    @CardTest("Solemn Simulacrum")
    @Rule({"603.6a", "603.5", "701.23a", "701.24a", "305.4"})
    void solemnSimulacrumMayFetchABasicLandTapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Solemn Simulacrum", "Mountain")
                                .library("Shock", "Coastal Tower", "Forest", "Island")
                                .mana("{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Solemn Simulacrum");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Solemn Simulacrum");
        assertThat(game.permanent("Solemn Simulacrum"))
                .hasPowerToughness(2, 2)
                .hasExactTypes("artifact", "creature", "golem");
        game.assertIllegal("cannot choose Coastal Tower", () -> game.resolve(accepting(), finding("Coastal Tower")));
        game.assertIllegal("cannot choose Shock", () -> game.resolve(accepting(), finding("Shock")));
        game.resolve(accepting(), finding("Forest"));

        assertThat(game.battlefield(ALICE)).containsExactly("Solemn Simulacrum", "Forest");
        assertThat(game.permanent("Forest")).isTapped().isControlledBy(ALICE);
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Shock", "Coastal Tower", "Island");
        assertThat(game.events()).contains("Alice shuffles their library");
        assertThat(game.hand(ALICE)).containsExactly("Mountain");

        game.play(ALICE, "Mountain");
        assertThat(game.permanent("Mountain")).isUntapped();
    }

    @CardTest("Solemn Simulacrum")
    @Rule("603.5")
    void solemnSimulacrumMayNotSearch(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Solemn Simulacrum")
                                .library("Shock", "Forest")
                                .mana("{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Solemn Simulacrum");
        game.resolve();
        game.resolve(declining());

        assertThat(game.battlefield(ALICE)).containsExactly("Solemn Simulacrum");
        assertThat(game.library(ALICE)).containsExactly("Shock", "Forest");
        assertThat(game.events()).doesNotContain("Alice shuffles their library");
    }

    @CardTest("Solemn Simulacrum")
    @Rule({"701.23b", "701.24a"})
    void solemnSimulacrumMaySearchAndFindNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Solemn Simulacrum")
                                .library("Shock", "Forest")
                                .mana("{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Solemn Simulacrum");
        game.resolve();
        game.resolve(accepting(), finding());

        assertThat(game.battlefield(ALICE)).containsExactly("Solemn Simulacrum");
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Shock", "Forest");
        assertThat(game.events()).contains("Alice shuffles their library");
    }

    @CardTest(table = """
            Shock   | {R}
            Shatter | {C}{R}
            """)
    @Rule({"700.4", "603.6c", "603.5"})
    void solemnSimulacrumMayDrawWhenItDies(Scenario scenario, String spell, String mana) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Solemn Simulacrum").library("Island", "Forest"))
                .player(BOB, p -> p.hand(spell).mana(mana).library("Swamp"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, spell, targeting("Solemn Simulacrum"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Solemn Simulacrum");
        assertThat(game.stack()).containsExactly("ability of Solemn Simulacrum");
        game.resolve(accepting());

        assertThat(game.hand(ALICE)).containsExactly("Island");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.library(BOB)).containsExactly("Swamp");
    }

    @CardTest("Solemn Simulacrum")
    @Rule("603.5")
    void solemnSimulacrumMayDieWithoutDrawing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Solemn Simulacrum").hand("Shock").mana("{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Solemn Simulacrum"));
        game.resolve();
        game.resolve(declining());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).hasSize(20);
    }

    @CardTest("Solemn Simulacrum")
    @Rule("700.4")
    void solemnSimulacrumDrawsNothingWhenItReturnsToHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Solemn Simulacrum").hand("Unsummon").mana("{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Unsummon", targeting("Solemn Simulacrum"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).containsExactly("Solemn Simulacrum");
        assertThat(game.library(ALICE)).hasSize(20);
    }

    // Vedalken Archmage

    @CardTest("Vedalken Archmage")
    @Rule({"603.2", "603.3", "121.1"})
    void vedalkenArchmageDrawsWhenYouCastAnArtifactSpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Vedalken Archmage")
                                .hand("Ornithopter")
                                .library("Shock", "Island"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Vedalken Archmage")).hasPowerToughness(0, 2);
        game.cast(ALICE, "Ornithopter");
        assertThat(game.stack()).containsExactly("ability of Vedalken Archmage", "Ornithopter");
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.stack()).containsExactly("Ornithopter");

        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Vedalken Archmage", "Ornithopter");
        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).containsExactly("Shock");
    }

    @CardTest("Vedalken Archmage")
    @Rule("603.2")
    void vedalkenArchmageIgnoresOtherSpellsAndTheSpellsOfOpponents(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Vedalken Archmage")
                                .hand("Grizzly Bears", "Shock")
                                .mana("{C}{G}{R}"))
                .player(BOB, p -> p.hand("Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting(BOB));
        assertThat(game.stack()).containsExactly("Shock");
        game.resolve();
        game.cast(ALICE, "Grizzly Bears");
        assertThat(game.stack()).containsExactly("Grizzly Bears");
        game.resolve();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        var cards = game.hand(ALICE).size();
        game.cast(BOB, "Ornithopter");
        assertThat(game.stack()).containsExactly("Ornithopter");
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).hasSize(cards);
    }

    @CardTest("Vedalken Archmage")
    @Rule("603.2")
    void vedalkenArchmageIgnoresAnArtifactThatEntersWithoutBeingCast(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Vedalken Archmage")
                                .hand("Zombify")
                                .graveyard("Yotian Soldier")
                                .mana("{C}{C}{C}{B}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Zombify", targeting("Yotian Soldier"));
        assertThat(game.stack()).containsExactly("Zombify");
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Vedalken Archmage", "Yotian Soldier");
        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
    }

    // Vermiculos

    @CardTest("Vermiculos")
    @Rule({"603.6a", "611.2a", "514.2"})
    void vermiculosGrowsUntilEndOfTurnWhenAnArtifactEnters(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Vermiculos", "Grizzly Bears").hand("2 Ornithopter"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Vermiculos")).hasPowerToughness(1, 1);
        game.cast(ALICE, "Ornithopter");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Vermiculos");
        assertThat(game.permanent("Vermiculos")).hasPowerToughness(1, 1);
        game.resolve();
        assertThat(game.permanent("Vermiculos")).hasPowerToughness(5, 5);

        game.cast(ALICE, "Ornithopter");
        game.resolveStack();
        assertThat(game.permanent("Vermiculos")).hasPowerToughness(9, 9);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Ornithopter")).hasPowerToughness(0, 2);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Vermiculos")).hasPowerToughness(1, 1);
    }

    @CardTest("Vermiculos")
    @Rule("603.6a")
    void vermiculosGrowsForTheArtifactOfAnOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Vermiculos"))
                .player(BOB, p -> p.hand("Ornithopter"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Ornithopter");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Vermiculos");
        game.resolve();

        assertThat(game.permanent("Vermiculos")).hasPowerToughness(5, 5);
    }

    @CardTest("Vermiculos")
    @Rule("603.6a")
    void vermiculosIgnoresPermanentsThatAreNotArtifacts(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Vermiculos")
                                .hand("Forest", "Grizzly Bears")
                                .mana("{C}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Forest");
        game.cast(ALICE, "Grizzly Bears");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Vermiculos")).hasPowerToughness(1, 1);
    }

    // Viridian Shaman

    @CardTest("Viridian Shaman")
    @Rule({"603.6a", "603.3d", "701.8a"})
    void viridianShamanDestroysAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Viridian Shaman").mana("{C}{C}{G}"))
                .player(
                        BOB,
                        p -> p.battlefield(
                                "Rod of Ruin", "Yotian Soldier", "Glorious Anthem", "Grizzly Bears", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Viridian Shaman");
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Glorious Anthem")));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Forest")));
        game.resolve(targeting("Rod of Ruin"));
        assertThat(game.permanent("Viridian Shaman")).hasPowerToughness(2, 2);
        assertThat(game.stack()).containsExactly("ability of Viridian Shaman");
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.battlefield(BOB))
                .containsExactly("Yotian Soldier", "Glorious Anthem", "Grizzly Bears", "Forest");
    }

    @CardTest("Viridian Shaman")
    @Rule({"603.3d", "701.8a"})
    void viridianShamanDestroysAnArtifactCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Viridian Shaman").mana("{C}{C}{G}"))
                .player(BOB, p -> p.battlefield("Yotian Soldier"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Viridian Shaman");
        game.resolve(targeting("Yotian Soldier"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Yotian Soldier");
    }

    @CardTest("Viridian Shaman")
    @Rule("603.3d")
    void viridianShamanMustDestroyYourOwnArtifactIfItIsTheOnlyOne(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Viridian Shaman")
                                .battlefield("Rod of Ruin")
                                .mana("{C}{C}{G}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Viridian Shaman");
        game.resolve(targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Rod of Ruin");
        assertThat(game.battlefield(ALICE)).containsExactly("Viridian Shaman");
    }

    @CardTest("Viridian Shaman")
    @Rule("603.3d")
    void viridianShamanDoesNothingWithoutAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Viridian Shaman").mana("{C}{C}{G}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Glorious Anthem"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Viridian Shaman");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Glorious Anthem");
    }

    @CardTest("Viridian Shaman")
    @Rule("701.19a")
    void viridianShamanDoesNotDestroyAnArtifactThatRegenerates(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Viridian Shaman").mana("{C}{C}{G}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Welding Jar"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Viridian Shaman");
        game.resolve(targeting("Rod of Ruin"));
        game.pass();
        game.activate(BOB, "Welding Jar", targeting("Rod of Ruin"));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Viridian Shaman");
        game.resolve();

        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.permanent("Rod of Ruin")).isTapped();
        assertThat(game.graveyard(BOB)).containsExactly("Welding Jar");
    }

    // Woebearer

    @CardTest("Woebearer")
    @Rule({"510.3a", "603.3d", "603.5"})
    void woebearerMayReturnACreatureCardWhenItDamagesAPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Woebearer").graveyard("Grizzly Bears", "Shock", "Hill Giant"))
                .player(BOB, p -> p.graveyard("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Woebearer")).hasPowerToughness(2, 3).has("fear");
        game.advanceTo(DECLARE_ATTACKERS, attacking("Woebearer"));
        game.advanceTo(DECLARE_BLOCKERS);
        game.assertIllegal("cannot choose", () -> game.advanceTo(COMBAT_DAMAGE, targeting("Shock")));
        game.assertIllegal("cannot choose", () -> game.advanceTo(COMBAT_DAMAGE, targeting("Eager Cadet")));
        game.advanceTo(COMBAT_DAMAGE, targeting("Hill Giant"));
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.stack()).containsExactly("ability of Woebearer");
        game.resolve(accepting());

        assertThat(game.hand(ALICE)).containsExactly("Hill Giant");
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears", "Shock");
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
    }

    @CardTest("Woebearer")
    @Rule("603.5")
    void woebearerMayLeaveTheCard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Woebearer").graveyard("Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Woebearer"));
        game.advanceTo(COMBAT_DAMAGE, targeting("Grizzly Bears"));
        game.resolve(declining());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
    }

    @CardTest("Woebearer")
    @Rule("603.3d")
    void woebearerDoesNothingWithoutACreatureCardInYourGraveyard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Woebearer").graveyard("Shock"))
                .player(BOB, p -> p.graveyard("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Woebearer"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest(table = """
            Scathe Zombies
            Yotian Soldier
            """)
    @Rule({"702.36b", "510.1c"})
    void woebearerIsBlockedByBlackOrArtifactCreaturesOnlyAndThenReturnsNothing(Scenario scenario, String blocker) {
        var game = scenario.player(ALICE, p -> p.battlefield("Woebearer").graveyard("Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant", blocker))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Woebearer"));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Woebearer")));
        game.advanceTo(DECLARE_BLOCKERS, blocking(blocker, "Woebearer"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).contains("Grizzly Bears");
    }
}
