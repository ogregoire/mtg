package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.modes;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.to;
import static be.imgn.mtg.engine.testing.Answers.x;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.END_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** Cards of Mirrodin that put, count or remove counters, and the tokens and permanents that go with them. */
class MirrodinCountersTest {
    private static final String CANNOT_PAY = "cannot pay";
    private static final String CANNOT_CHOOSE = "cannot choose";
    private static final String TOO_EARLY = "time is not the right one";
    private static final String ALREADY_TAPPED = "already tapped";
    private static final String NO_COUNTER = "REMOVE_COUNTERS among []";
    private static final String NO_PENTAVITE = "SACRIFICE among []";
    private static final String SICK = "is new under the control";
    private static final String CHARGE = "charge";
    private static final String FATE = "fate";
    private static final String PLUS_ONE = "+1/+1";

    // ---------------------------------------------------------------- Altar of Shadows

    @CardTest("Altar of Shadows")
    @Rule({"701.8a", "608.2c", "122.1", "601.2c"})
    void altarOfShadowsDestroysACreatureThenGetsAChargeCounter(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Altar of Shadows", "7 Swamp"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                CANNOT_CHOOSE,
                () -> game.activate(ALICE, "Altar of Shadows", paying("7 Swamp"), targeting("Spellbook")));
        game.activate(ALICE, "Altar of Shadows", paying("7 Swamp"), targeting("Grizzly Bears"));
        assertThat(game.permanent("Altar of Shadows")).isTapped().hasCounters(0, CHARGE);
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Spellbook");
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Spellbook");
        assertThat(game.permanent("Altar of Shadows")).isTapped().hasCounters(1, CHARGE);
    }

    @CardTest("Altar of Shadows")
    @Rule("118.3")
    void altarOfShadowsNeedsSevenManaAndToBeUntapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Altar of Shadows#ready", "6 Swamp").tapped("Altar of Shadows#used"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                CANNOT_PAY, () -> game.activate(ALICE, "#ready", paying("6 Swamp"), targeting("Grizzly Bears")));
        game.assertIllegal(
                ALREADY_TAPPED, () -> game.activate(ALICE, "#used", paying("6 Swamp"), targeting("Grizzly Bears")));
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest("Altar of Shadows")
    @Rule({"701.19a", "608.2c"})
    void altarOfShadowsGetsItsCounterEvenIfTheCreatureRegenerates(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Altar of Shadows", "7 Swamp"))
                .player(BOB, p -> p.battlefield("Drudge Skeletons", "Swamp#bob"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Altar of Shadows", paying("7 Swamp"), targeting("Drudge Skeletons"));
        game.pass();
        game.activate(BOB, "Drudge Skeletons", paying("#bob"));
        game.resolve();
        game.resolve();

        assertThat(game.permanent("Drudge Skeletons")).isTapped().isControlledBy(BOB);
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.permanent("Altar of Shadows")).hasCounters(1, CHARGE);
    }

    @CardTest("Altar of Shadows")
    @Rule("608.2b")
    void altarOfShadowsGetsNoCounterWhenItsTargetIsGone(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Altar of Shadows", "7 Swamp"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Island").hand("Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Altar of Shadows", paying("7 Swamp"), targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.hand(BOB)).containsExactly("Grizzly Bears");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Altar of Shadows")).isTapped().hasCounters(0, CHARGE);
    }

    @CardTest("Altar of Shadows")
    @Rule({"505.1", "603.2b", "605.1b", "106.4", "500.5"})
    void altarOfShadowsAddsBlackManaOnlyInItsControllersFirstMainPhase(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Altar of Shadows").counters("Altar of Shadows", 2, CHARGE))
                .player(BOB)
                .startAt(ALICE, UPKEEP);

        game.advanceTo(PRECOMBAT_MAIN);
        // It triggers on a phase and not on mana, so it is not a mana ability and it uses the stack.
        assertThat(game.stack()).containsExactly("ability of Altar of Shadows");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.mana(ALICE)).isEqualTo("{B}{B}");
        assertThat(game.permanent("Altar of Shadows")).hasCounters(2, CHARGE).isUntapped();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEmpty();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.mana(BOB)).isEmpty();
    }

    @CardTest("Altar of Shadows")
    @Rule({"505.1", "603.2b"})
    void altarOfShadowsWithoutCountersAddsNoMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Altar of Shadows"))
                .player(BOB)
                .startAt(ALICE, UPKEEP);

        game.advanceTo(PRECOMBAT_MAIN);
        assertThat(game.stack()).containsExactly("ability of Altar of Shadows");
        game.resolve();

        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.stack()).isEmpty();
    }

    // ---------------------------------------------------------------- Banshee's Blade

    @CardTest(table = """
            Banshee's Blade | 0 | 2 | 2
            Banshee's Blade | 1 | 3 | 3
            Banshee's Blade | 3 | 5 | 5
            """)
    @Rule({"301.5a", "611.3a", "613.4c"})
    void bansheesBladeGivesPlusOnePlusOneForEachChargeCounter(
            Scenario scenario, String card, int counters, int power, int toughness) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant")
                                .attached(card, "Grizzly Bears")
                                .counters(card, counters, CHARGE))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(power, toughness);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Eager Cadet")).hasPowerToughness(1, 1);
    }

    @CardTest("Banshee's Blade")
    @Rule({"120.2a", "510.3a", "122.1"})
    void bansheesBladeGetsACounterWhenTheCreatureDealsCombatDamageToAPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Banshee's Blade", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.stack()).containsExactly("ability of Banshee's Blade");
        assertThat(game.permanent("Banshee's Blade")).hasCounters(0, CHARGE);
        game.resolve();

        assertThat(game.permanent("Banshee's Blade")).hasCounters(1, CHARGE);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Banshee's Blade")
    @Rule({"120.2a", "510.1d"})
    void bansheesBladeGetsACounterWhenTheCreatureDealsCombatDamageToACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .attached("Banshee's Blade", "Grizzly Bears")
                                .counters("Banshee's Blade", 2, CHARGE))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.stack()).containsExactly("ability of Banshee's Blade");
        game.resolve();

        assertThat(game.permanent("Banshee's Blade")).hasCounters(3, CHARGE);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(5, 5).hasDamage(3);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Banshee's Blade")
    @Rule("120.2a")
    void bansheesBladeIgnoresDamageThatIsNotCombatDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Triskelion")
                                .counters("Triskelion", 3, PLUS_ONE)
                                .attached("Banshee's Blade", "Triskelion"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Triskelion", targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Banshee's Blade")).hasCounters(0, CHARGE);
    }

    @CardTest("Banshee's Blade")
    @Rule("301.5a")
    void bansheesBladeIgnoresCombatDamageOfAnotherCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant").attached("Banshee's Blade", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Banshee's Blade")).hasCounters(0, CHARGE);
    }

    @CardTest("Banshee's Blade")
    @Rule("603.2g")
    void bansheesBladeGetsNoCounterWhenTheDamageIsPrevented(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Banshee's Blade", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Plains").hand("Holy Day"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Holy Day", paying("Plains"));
        game.resolve();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Banshee's Blade")).hasCounters(0, CHARGE);
    }

    @CardTest("Banshee's Blade")
    @Rule({"702.6a", "602.5d", "122.2", "701.3a"})
    void bansheesBladeKeepsItsCountersWhenItMovesToAnotherCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant", "2 Plains")
                                .attached("Banshee's Blade", "Grizzly Bears")
                                .counters("Banshee's Blade", 2, CHARGE))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, UPKEEP);

        game.assertIllegal(
                TOO_EARLY, () -> game.activate(ALICE, "Banshee's Blade", paying("2 Plains"), targeting("Hill Giant")));
        game.advanceTo(PRECOMBAT_MAIN);
        game.assertIllegal(
                CANNOT_CHOOSE,
                () -> game.activate(ALICE, "Banshee's Blade", paying("2 Plains"), targeting("Eager Cadet")));
        game.activate(ALICE, "Banshee's Blade", paying("2 Plains"), targeting("Hill Giant"));
        assertThat(game.permanent("Banshee's Blade")).isAttachedTo("Grizzly Bears");
        game.resolve();

        assertThat(game.permanent("Banshee's Blade")).isAttachedTo("Hill Giant").hasCounters(2, CHARGE);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(5, 5);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Banshee's Blade")
    @Rule({"704.5n", "122.2"})
    void bansheesBladeKeepsItsCountersWhenTheCreatureDies(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant")
                                .attached("Banshee's Blade", "Grizzly Bears")
                                .counters("Banshee's Blade", 2, CHARGE))
                .player(BOB, p -> p.battlefield("3 Swamp").hand("Dark Banishing"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Dark Banishing", paying("3 Swamp"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Hill Giant", "Banshee's Blade");
        assertThat(game.permanent("Banshee's Blade")).hasCounters(2, CHARGE);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.stack()).isEmpty();
    }

    // ---------------------------------------------------------------- Chalice of the Void

    @CardTest(table = """
            Chalice of the Void | 1 | 2
            Chalice of the Void | 2 | 4
            Chalice of the Void | 3 | 6
            """)
    @Rule({"107.3a", "107.3m", "614.1c", "603.6d"})
    void chaliceOfTheVoidEntersWithXChargeCountersForTwiceX(Scenario scenario, String card, int value, int lands) {
        var game = scenario.player(ALICE, p -> p.hand(card).battlefield(lands + " Island", "Island#spare"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_PAY, () -> game.cast(ALICE, card, x(value + 1), paying(lands + " Island", "#spare")));
        game.cast(ALICE, card, x(value), paying(lands + " Island"));
        assertThat(game.permanent("#spare")).isUntapped();
        game.resolve();

        assertThat(game.permanent(card)).hasCounters(value, CHARGE);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Chalice of the Void")
    @Rule({"107.3a", "614.1c"})
    void chaliceOfTheVoidIsFreeWhenXIsZero(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Chalice of the Void").battlefield("Island"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Chalice of the Void", x(0));
        game.resolve();

        assertThat(game.permanent("Chalice of the Void")).hasCounters(0, CHARGE);
        assertThat(game.permanent("Island")).isUntapped();
    }

    @CardTest("Chalice of the Void")
    @Rule({"202.3", "701.6a", "603.2"})
    void chaliceOfTheVoidCountersTheSpellsOfEveryPlayerWithThatManaValue(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Chalice of the Void", "2 Forest")
                                .counters("Chalice of the Void", 2, CHARGE)
                                .hand("Grizzly Bears"))
                .player(BOB, p -> p.battlefield("2 Forest").hand("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears", paying("2 Forest"));
        assertThat(game.stack()).containsExactly("ability of Chalice of the Void", "Grizzly Bears");
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Chalice of the Void")).hasCounters(2, CHARGE);

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Grizzly Bears", paying("2 Forest"));
        assertThat(game.stack()).containsExactly("ability of Chalice of the Void", "Grizzly Bears");
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Forest", "Forest");
    }

    @CardTest("Chalice of the Void")
    @Rule("202.3")
    void chaliceOfTheVoidLeavesSpellsWithAnotherManaValue(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Chalice of the Void", "Plains", "3 Forest")
                                .counters("Chalice of the Void", 2, CHARGE)
                                .hand("Eager Cadet", "Trained Armodon"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Eager Cadet", paying("Plains"));
        assertThat(game.stack()).containsExactly("Eager Cadet");
        game.resolve();
        game.cast(ALICE, "Trained Armodon", paying("3 Forest"));
        assertThat(game.stack()).containsExactly("Trained Armodon");
        game.resolve();

        assertThat(game.battlefield(ALICE)).contains("Eager Cadet", "Trained Armodon");
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    @CardTest("Chalice of the Void")
    @Rule({"202.3", "305.1", "701.6a"})
    void chaliceOfTheVoidWithoutCountersCountersSpellsThatCostNothingButNotLands(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Chalice of the Void", "Plains")
                                .hand("Forest", "Ornithopter", "Eager Cadet"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Chalice of the Void")).hasCounters(0, CHARGE);

        game.play(ALICE, "Forest");
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).contains("Forest");

        game.cast(ALICE, "Ornithopter");
        assertThat(game.stack()).containsExactly("ability of Chalice of the Void", "Ornithopter");
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Ornithopter");

        game.cast(ALICE, "Eager Cadet", paying("Plains"));
        assertThat(game.stack()).containsExactly("Eager Cadet");
        game.resolve();
        assertThat(game.battlefield(ALICE)).contains("Eager Cadet");
    }

    @CardTest("Chalice of the Void")
    @Rule("202.3e")
    void chaliceOfTheVoidCountsTheXOfASpellOnTheStack(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Chalice of the Void#old").counters("#old", 4, CHARGE))
                .player(BOB, p -> p.battlefield("6 Island").hand("Chalice of the Void#two", "Chalice of the Void#one"))
                .startAt(BOB, PRECOMBAT_MAIN);

        // With X = 2 its mana value is 4 on the stack, although it is 0 everywhere else.
        game.cast(BOB, "#two", x(2), paying("4 Island"));
        assertThat(game.stack()).containsExactly("ability of Chalice of the Void", "Chalice of the Void#two");
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Chalice of the Void#two");

        game.cast(BOB, "#one", x(1), paying("2 Island"));
        assertThat(game.stack()).containsExactly("Chalice of the Void#one");
        game.resolve();
        assertThat(game.permanent("#one")).isControlledBy(BOB);
        assertThat(game.permanent("#old")).hasCounters(4, CHARGE);
    }

    @CardTest("Chalice of the Void")
    @Rule("113.7a")
    void chaliceOfTheVoidStillCountersAfterItLeftTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Chalice of the Void").counters("Chalice of the Void", 1, CHARGE))
                .player(BOB, p -> p.battlefield("Plains", "2 Mountain").hand("Eager Cadet", "Shatter"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Eager Cadet", paying("Plains"));
        assertThat(game.stack()).containsExactly("ability of Chalice of the Void", "Eager Cadet");
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Chalice of the Void"));
        // Shatter has mana value 2, so the Chalice with one counter does not see it.
        assertThat(game.stack()).containsExactly("Shatter", "ability of Chalice of the Void", "Eager Cadet");
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Chalice of the Void");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Shatter", "Eager Cadet");
        assertThat(game.battlefield(BOB)).doesNotContain("Eager Cadet");
    }

    @CardTest("Chalice of the Void")
    @Rule({"603.2", "608.2h"})
    void chaliceOfTheVoidLooksAtItsCountersOnlyWhenTheSpellIsCast(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Chalice of the Void", "Power Conduit", "2 Forest")
                                .counters("Chalice of the Void", 2, CHARGE)
                                .hand("Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears", paying("2 Forest"));
        assertThat(game.stack()).containsExactly("ability of Chalice of the Void", "Grizzly Bears");
        game.activate(ALICE, "Power Conduit", modes(1), choosing("Chalice of the Void"), targeting("Power Conduit"));
        assertThat(game.permanent("Chalice of the Void")).hasCounters(1, CHARGE);
        game.resolve();
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
    }

    @CardTest("Chalice of the Void")
    @Rule("603.2")
    void chaliceOfTheVoidDoesNotCounterASpellThatMatchesOnlyAfterItWasCast(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Chalice of the Void", "Power Conduit", "Plains")
                                .counters("Chalice of the Void", 2, CHARGE)
                                .hand("Eager Cadet"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Eager Cadet", paying("Plains"));
        assertThat(game.stack()).containsExactly("Eager Cadet");
        game.activate(ALICE, "Power Conduit", modes(1), choosing("Chalice of the Void"), targeting("Power Conduit"));
        game.resolve();
        assertThat(game.permanent("Chalice of the Void")).hasCounters(1, CHARGE);
        assertThat(game.stack()).containsExactly("Eager Cadet");
        game.resolve();

        assertThat(game.battlefield(ALICE)).contains("Eager Cadet");
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    // ---------------------------------------------------------------- Clockwork Beetle, Condor, Dragon and Vorrac

    @CardTest(table = """
            Clockwork Beetle | 1 | 2 | none
            Clockwork Condor | 4 | 3 | flying
            Clockwork Dragon | 7 | 6 | flying
            Clockwork Vorrac | 5 | 4 | trample
            """)
    @Rule({"614.1c", "603.6d", "122.1a", "613.4c"})
    void clockworkCreatureEntersWithItsCounters(
            Scenario scenario, String card, int cost, int counters, String keyword) {
        var game = scenario.player(ALICE, p -> p.hand(card).battlefield(cost + " Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card, paying(cost + " Plains"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(card))
                .hasCounters(counters, PLUS_ONE)
                .hasPowerToughness(counters, counters)
                .hasExactColors();
        if ("none".equals(keyword)) {
            assertThat(game.permanent(card)).doesNotHave("flying", "trample");
        } else {
            assertThat(game.permanent(card)).has(keyword);
        }
    }

    @CardTest(table = """
            Clockwork Beetle | 2
            Clockwork Condor | 3
            Clockwork Dragon | 6
            Clockwork Vorrac | 4
            """)
    @Rule({"603.7a", "603.7b", "511.2", "122.1a"})
    void clockworkCreatureLosesOneCounterAtEndOfCombatAfterItAttacked(Scenario scenario, String card, int counters) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).counters(card, counters, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).hasPowerToughness(counters, counters);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        assertThat(game.stack()).containsExactly("ability of " + card);
        game.resolve();
        assertThat(game.permanent(card)).hasCounters(counters, PLUS_ONE);

        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(20 - counters);
        assertThat(game.permanent(card)).hasCounters(counters, PLUS_ONE);

        game.advanceTo(END_OF_COMBAT);
        assertThat(game.stack()).containsExactly("ability of " + card);
        assertThat(game.permanent(card)).hasCounters(counters, PLUS_ONE);
        game.resolve();
        assertThat(game.permanent(card))
                .hasCounters(counters - 1, PLUS_ONE)
                .hasPowerToughness(counters - 1, counters - 1);

        // The delayed ability triggered once: a later combat in which it does not attack costs nothing.
        game.advanceTo(ALICE, POSTCOMBAT_MAIN);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(card)).hasCounters(counters - 1, PLUS_ONE);
    }

    @CardTest(table = """
            Clockwork Condor | 3
            Clockwork Dragon | 6
            Clockwork Vorrac | 4
            """)
    @Rule({"603.7a", "511.2", "509.1g"})
    void clockworkCreatureLosesOneCounterAtEndOfCombatAfterItBlocked(Scenario scenario, String card, int counters) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).counters(card, counters, PLUS_ONE))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Eager Cadet"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(DECLARE_BLOCKERS, blocking(card, "Eager Cadet"));
        assertThat(game.stack()).containsExactly("ability of " + card);
        game.resolve();
        assertThat(game.permanent(card)).hasCounters(counters, PLUS_ONE);

        game.advanceTo(END_OF_COMBAT);
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.stack()).containsExactly("ability of " + card);
        game.resolve();

        assertThat(game.permanent(card))
                .hasCounters(counters - 1, PLUS_ONE)
                .hasPowerToughness(counters - 1, counters - 1)
                .hasDamage(1);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Clockwork Beetle")
    @Rule({"603.7a", "704.5g"})
    void clockworkBeetleDiesWhenTheLostCounterMakesItsDamageLethal(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Clockwork Beetle").counters("Clockwork Beetle", 2, PLUS_ONE))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Eager Cadet"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Clockwork Beetle", "Eager Cadet"));
        game.resolve();
        game.advanceTo(END_OF_COMBAT);
        assertThat(game.permanent("Clockwork Beetle")).hasPowerToughness(2, 2).hasDamage(1);
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Clockwork Beetle");
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
    }

    @CardTest("Clockwork Beetle")
    @Rule({"603.7a", "704.5f"})
    void clockworkBeetleDiesWhenItLosesItsLastCounter(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Clockwork Beetle").counters("Clockwork Beetle", 1, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Clockwork Beetle"));
        game.resolve();
        game.advanceTo(END_OF_COMBAT);
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.battlefield(ALICE)).containsExactly("Clockwork Beetle");
        game.resolve();

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Clockwork Beetle");
    }

    @CardTest("Clockwork Beetle")
    @Rule({"603.2", "511.2"})
    void clockworkCreatureThatStaysOutOfCombatKeepsItsCounters(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Clockwork Beetle", "Clockwork Condor")
                                .counters("Clockwork Beetle", 2, PLUS_ONE)
                                .counters("Clockwork Condor", 3, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Clockwork Beetle"));
        assertThat(game.stack()).containsExactly("ability of Clockwork Beetle");
        game.resolve();
        game.advanceTo(END_OF_COMBAT);
        assertThat(game.stack()).containsExactly("ability of Clockwork Beetle");
        game.resolve();

        assertThat(game.permanent("Clockwork Beetle")).hasCounters(1, PLUS_ONE);
        assertThat(game.permanent("Clockwork Condor")).hasCounters(3, PLUS_ONE).hasPowerToughness(3, 3);
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest("Clockwork Beetle")
    @Rule("122.1")
    void clockworkBeetleLosesOnlyAPlusOnePlusOneCounter(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Clockwork Beetle")
                                .counters("Clockwork Beetle", 2, PLUS_ONE)
                                .counters("Clockwork Beetle", 1, CHARGE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Clockwork Beetle"));
        game.resolve();
        game.advanceTo(END_OF_COMBAT);
        game.resolve();

        assertThat(game.permanent("Clockwork Beetle"))
                .hasCounters(1, PLUS_ONE)
                .hasCounters(1, CHARGE)
                .hasPowerToughness(1, 1);
    }

    @CardTest("Clockwork Dragon")
    @Rule({"117.1b", "118.3", "122.1a"})
    void clockworkDragonGetsACounterForThreeManaAtAnyTime(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Clockwork Dragon", "8 Plains").counters("Clockwork Dragon", 6, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, UPKEEP);

        game.activate(ALICE, "Clockwork Dragon", paying("3 Plains"));
        assertThat(game.permanent("Clockwork Dragon")).hasCounters(6, PLUS_ONE).isUntapped();
        game.activate(ALICE, "Clockwork Dragon", paying("3 Plains"));
        game.resolveStack();
        assertThat(game.permanent("Clockwork Dragon")).hasCounters(8, PLUS_ONE).hasPowerToughness(8, 8);

        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, "Clockwork Dragon", paying("2 Plains")));
        assertThat(game.permanent("Clockwork Dragon")).hasCounters(8, PLUS_ONE);
    }

    @CardTest("Clockwork Vorrac")
    @Rule({"118.3", "122.1a"})
    void clockworkVorracTapsToGetACounter(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Clockwork Vorrac").counters("Clockwork Vorrac", 4, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Clockwork Vorrac");
        assertThat(game.permanent("Clockwork Vorrac")).isTapped().hasCounters(4, PLUS_ONE);
        game.assertIllegal(ALREADY_TAPPED, () -> game.activate(ALICE, "Clockwork Vorrac"));
        game.resolve();

        assertThat(game.permanent("Clockwork Vorrac")).hasCounters(5, PLUS_ONE).hasPowerToughness(5, 5);
    }

    @CardTest("Clockwork Vorrac")
    @Rule({"302.6", "602.5a"})
    void clockworkVorracCannotTapOnTheTurnItEnters(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Clockwork Vorrac").battlefield("5 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Clockwork Vorrac", paying("5 Plains"));
        game.resolve();
        game.assertIllegal(SICK, () -> game.activate(ALICE, "Clockwork Vorrac"));
        assertThat(game.permanent("Clockwork Vorrac")).isUntapped();

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, "Clockwork Vorrac");
        game.resolve();
        assertThat(game.permanent("Clockwork Vorrac")).hasCounters(5, PLUS_ONE);
    }

    @CardTest("Clockwork Vorrac")
    @Rule({"702.19b", "508.1f"})
    void clockworkVorracTramplesAndIsTappedByItsAttack(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Clockwork Vorrac").counters("Clockwork Vorrac", 4, PLUS_ONE))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Clockwork Vorrac"));
        game.assertIllegal(ALREADY_TAPPED, () -> game.activate(ALICE, "Clockwork Vorrac"));
        game.resolve();
        game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", "Clockwork Vorrac"));
        game.advanceTo(COMBAT_DAMAGE, assigning("Clockwork Vorrac", to("Eager Cadet", 1), to("Bob", 3)));

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
    }

    // ---------------------------------------------------------------- Triskelion

    @CardTest("Triskelion")
    @Rule({"614.1c", "122.1a", "117.1b"})
    void triskelionEntersWithThreeCountersAndShootsAtOnce(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Triskelion").battlefield("6 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Triskelion", paying("6 Plains"));
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Triskelion")).hasCounters(3, PLUS_ONE).hasPowerToughness(4, 4);

        // The cost has no tap symbol, so a Triskelion that just arrived can pay it.
        game.activate(ALICE, "Triskelion", targeting(BOB));
        assertThat(game.permanent("Triskelion"))
                .hasCounters(2, PLUS_ONE)
                .hasPowerToughness(3, 3)
                .isUntapped();
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Triskelion")
    @Rule({"115.4", "118.3", "704.5g"})
    void triskelionSpendsItsThreeCountersOnACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Triskelion").counters("Triskelion", 3, PLUS_ONE))
                .player(BOB, p -> p.battlefield("Hill Giant", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_CHOOSE, () -> game.activate(ALICE, "Triskelion", targeting("Spellbook")));
        game.activate(ALICE, "Triskelion", targeting("Hill Giant"));
        game.activate(ALICE, "Triskelion", targeting("Hill Giant"));
        game.resolveStack();
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        game.activate(ALICE, "Triskelion", targeting("Hill Giant"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.permanent("Triskelion")).hasCounters(0, PLUS_ONE).hasPowerToughness(1, 1);
        game.assertIllegal(NO_COUNTER, () -> game.activate(ALICE, "Triskelion", targeting(BOB)));
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Triskelion")
    @Rule("122.1")
    void triskelionSpendsAnyPlusOnePlusOneCounter(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Triskelion").counters("Triskelion", 5, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Triskelion")).hasPowerToughness(6, 6);

        for (var shot = 0; shot < 5; shot++) {
            game.activate(ALICE, "Triskelion", targeting(BOB));
        }
        game.resolveStack();

        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.permanent("Triskelion")).hasCounters(0, PLUS_ONE).hasPowerToughness(1, 1);
    }

    @CardTest("Triskelion")
    @Rule({"115.4", "704.5g"})
    void triskelionKillsItselfWithItsLastCounter(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Triskelion").counters("Triskelion", 1, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Triskelion")).hasPowerToughness(2, 2);

        game.activate(ALICE, "Triskelion", targeting("Triskelion"));
        assertThat(game.permanent("Triskelion")).hasPowerToughness(1, 1);
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Triskelion");
        assertThat(game.battlefield(ALICE)).isEmpty();
    }

    @CardTest("Triskelion")
    @Rule({"113.7a", "608.2h"})
    void triskelionStillDealsItsDamageAfterItWasDestroyed(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Triskelion").counters("Triskelion", 3, PLUS_ONE))
                .player(BOB, p -> p.battlefield("2 Mountain").hand("Shatter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Triskelion", targeting(BOB));
        game.pass();
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Triskelion"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Triskelion");
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
    }

    // ---------------------------------------------------------------- Pentavus

    @CardTest("Pentavus")
    @Rule({"614.1c", "122.1a"})
    void pentavusEntersWithFiveCounters(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Pentavus").battlefield("7 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Pentavus", paying("7 Plains"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Pentavus")).hasCounters(5, PLUS_ONE).hasPowerToughness(5, 5);
    }

    @CardTest("Pentavus")
    @Rule({"111.1", "111.2", "111.3", "111.4", "701.7a"})
    void pentavusTurnsACounterIntoAFlyingPentavite(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Pentavus", "Plains").counters("Pentavus", 5, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Pentavus: 1", paying("Plains"));
        assertThat(game.permanent("Pentavus")).hasCounters(4, PLUS_ONE).hasPowerToughness(4, 4);
        assertThat(game.battlefield(ALICE)).containsExactly("Pentavus", "Plains");
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Pentavus", "Plains", "Pentavite Token");
        assertThat(game.permanent("Pentavite Token"))
                .hasPowerToughness(1, 1)
                .hasExactColors()
                .hasExactTypes("artifact", "creature", "pentavite")
                .has("flying")
                .isControlledBy(ALICE)
                .isUntapped();
        assertThat(game.permanent("Pentavus")).hasCounters(4, PLUS_ONE);
        assertThat(game.battlefield(BOB)).isEmpty();
    }

    @CardTest("Pentavus")
    @Rule({"701.21a", "704.5d", "122.1a"})
    void pentavusTurnsAPentaviteBackIntoACounter(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Pentavus", "2 Plains").counters("Pentavus", 5, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Pentavus: 1", paying("Plains"));
        game.resolve();
        game.activate(ALICE, "Pentavus: 2", paying("Plains"), sacrificing("Pentavite Token"));
        assertThat(game.battlefield(ALICE)).containsExactly("Pentavus", "Plains", "Plains");
        assertThat(game.permanent("Pentavus")).hasCounters(4, PLUS_ONE);
        game.resolve();

        assertThat(game.permanent("Pentavus")).hasCounters(5, PLUS_ONE).hasPowerToughness(5, 5);
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    @CardTest("Pentavus")
    @Rule({"118.3", "701.21a"})
    void pentavusNeedsAPentaviteToSacrifice(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Pentavus", "Ornithopter", "Plains").counters("Pentavus", 5, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(NO_PENTAVITE, () -> game.activate(ALICE, "Pentavus: 2", paying("Plains")));
        game.assertIllegal(
                NO_PENTAVITE, () -> game.activate(ALICE, "Pentavus: 2", paying("Plains"), sacrificing("Ornithopter")));
        game.assertIllegal(
                NO_PENTAVITE, () -> game.activate(ALICE, "Pentavus: 2", paying("Plains"), sacrificing("Pentavus")));

        assertThat(game.battlefield(ALICE)).containsExactly("Pentavus", "Ornithopter", "Plains");
        assertThat(game.permanent("Pentavus")).hasCounters(5, PLUS_ONE);
        assertThat(game.permanent("Plains")).isUntapped();
    }

    @CardTest("Pentavus")
    @Rule({"118.3", "122.1"})
    void pentavusWithoutPlusOnePlusOneCountersCreatesNothing(Scenario scenario) {
        // The Glorious Anthem keeps alive a Pentavus that has no +1/+1 counter. A charge counter is another kind.
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Glorious Anthem", "Pentavus", "Plains")
                                .counters("Pentavus", 1, CHARGE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Pentavus")).hasCounters(0, PLUS_ONE).hasPowerToughness(1, 1);

        game.assertIllegal(NO_COUNTER, () -> game.activate(ALICE, "Pentavus: 1", paying("Plains")));

        assertThat(game.permanent("Pentavus")).hasCounters(1, CHARGE);
        assertThat(game.battlefield(ALICE)).containsExactly("Glorious Anthem", "Pentavus", "Plains");
    }

    @CardTest("Pentavus")
    @Rule({"704.5f", "113.7a"})
    void pentavusDiesWhenItGaveAllItsCounters(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Pentavus", "5 Plains").counters("Pentavus", 5, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        for (var time = 0; time < 4; time++) {
            game.activate(ALICE, "Pentavus: 1", paying("Plains"));
        }
        assertThat(game.permanent("Pentavus")).hasCounters(1, PLUS_ONE).hasPowerToughness(1, 1);
        game.activate(ALICE, "Pentavus: 1", paying("Plains"));
        assertThat(game.graveyard(ALICE)).containsExactly("Pentavus");
        assertThat(game.stack()).hasSize(5);
        game.resolveStack();

        assertThat(game.battlefield(ALICE))
                .filteredOn(name -> !"Plains".equals(name))
                .containsExactly(
                        "Pentavite Token", "Pentavite Token", "Pentavite Token", "Pentavite Token", "Pentavite Token");
    }

    @CardTest("Pentavus")
    @Rule({"701.21a", "122.1"})
    void pentavusTakesThePentaviteOfAnotherPentavus(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Pentavus#giver", "Pentavus#taker", "2 Plains")
                                .counters("#giver", 5, PLUS_ONE)
                                .counters("#taker", 5, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "#giver: 1", paying("Plains"));
        game.resolve();
        game.activate(ALICE, "#taker: 2", paying("Plains"), sacrificing("Pentavite Token"));
        game.resolve();

        assertThat(game.permanent("#giver")).hasCounters(4, PLUS_ONE).hasPowerToughness(4, 4);
        assertThat(game.permanent("#taker")).hasCounters(6, PLUS_ONE).hasPowerToughness(6, 6);
        assertThat(game.battlefield(ALICE)).doesNotContain("Pentavite Token");
    }

    @CardTest("Pentavus")
    @Rule("118.3")
    void pentavusNeedsOneManaForEachAbility(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Pentavus").counters("Pentavus", 5, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, "Pentavus: 1"));
        assertThat(game.permanent("Pentavus")).hasCounters(5, PLUS_ONE);
        assertThat(game.battlefield(ALICE)).containsExactly("Pentavus");
    }

    // ---------------------------------------------------------------- Serum Tank

    @CardTest("Serum Tank")
    @Rule({"603.6a", "122.1"})
    void serumTankGetsACounterWhenItEnters(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Serum Tank").battlefield("3 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Serum Tank", paying("3 Plains"));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Serum Tank");
        assertThat(game.permanent("Serum Tank")).hasCounters(0, CHARGE);
        game.resolve();

        assertThat(game.permanent("Serum Tank")).hasCounters(1, CHARGE);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Serum Tank")
    @Rule({"603.6a", "205.2b"})
    void serumTankGetsACounterForTheArtifactsOfEveryPlayerButNotForOtherPermanents(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Serum Tank", "2 Forest").hand("Ornithopter", "Grizzly Bears", "Forest#new"))
                .player(BOB, p -> p.hand("Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Ornithopter");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Serum Tank");
        game.resolve();
        assertThat(game.permanent("Serum Tank")).hasCounters(1, CHARGE);

        game.cast(ALICE, "Grizzly Bears", paying("2 Forest"));
        game.resolve();
        game.play(ALICE, "#new");
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Serum Tank")).hasCounters(1, CHARGE);

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Ornithopter");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Serum Tank");
        game.resolve();
        assertThat(game.permanent("Serum Tank")).hasCounters(2, CHARGE).isControlledBy(ALICE);
    }

    @CardTest("Serum Tank")
    @Rule({"603.6a", "111.6"})
    void serumTankGetsACounterForAnArtifactToken(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Serum Tank", "Nuisance Engine", "2 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nuisance Engine", paying("2 Plains"));
        game.resolve();
        assertThat(game.battlefield(ALICE)).contains("Pest Token");
        assertThat(game.stack()).containsExactly("ability of Serum Tank");
        game.resolve();

        assertThat(game.permanent("Serum Tank")).hasCounters(1, CHARGE);
    }

    @CardTest("Serum Tank")
    @Rule({"603.6a", "603.2c"})
    void serumTankCountsItselfOnceAndAnotherTankCountsItToo(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Serum Tank#old", "3 Plains").hand("Serum Tank#new"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#new", paying("3 Plains"));
        game.resolve(ordering("Serum Tank#old", "Serum Tank#new"));
        assertThat(game.stack()).hasSize(2);
        game.resolveStack();

        assertThat(game.permanent("#old")).hasCounters(1, CHARGE);
        assertThat(game.permanent("#new")).hasCounters(1, CHARGE);
    }

    @CardTest("Serum Tank")
    @Rule({"121.1", "118.3"})
    void serumTankSpendsACounterToDrawACard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Serum Tank", "6 Plains")
                                .counters("Serum Tank", 2, CHARGE)
                                .library("Forest", "Swamp"))
                .player(BOB, p -> p.library("Island", "Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Serum Tank", paying("3 Plains"));
        assertThat(game.permanent("Serum Tank")).isTapped().hasCounters(1, CHARGE);
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.library(ALICE)).containsExactly("Swamp");
        assertThat(game.hand(BOB)).isEmpty();
        // It is tapped, so its second counter has to wait.
        game.assertIllegal(ALREADY_TAPPED, () -> game.activate(ALICE, "Serum Tank", paying("3 Plains")));
        assertThat(game.permanent("Serum Tank")).hasCounters(1, CHARGE);
    }

    @CardTest("Serum Tank")
    @Rule("118.3")
    void serumTankNeedsACounterAndThreeMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Serum Tank#empty", "Serum Tank#full", "3 Plains")
                                .counters("#full", 1, CHARGE)
                                .library("Forest", "Swamp"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(NO_COUNTER, () -> game.activate(ALICE, "#empty", paying("3 Plains")));
        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, "#full", paying("2 Plains")));

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.permanent("#full")).hasCounters(1, CHARGE).isUntapped();
    }

    // ---------------------------------------------------------------- Power Conduit

    @CardTest("Power Conduit")
    @Rule({"700.2a", "601.2c", "122.1"})
    void powerConduitTurnsACounterIntoAChargeCounterOnAnArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Power Conduit", "Triskelion").counters("Triskelion", 3, PLUS_ONE))
                .player(BOB, p -> p.battlefield("Spellbook", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                CANNOT_CHOOSE,
                () -> game.activate(
                        ALICE, "Power Conduit", modes(1), choosing("Triskelion"), targeting("Grizzly Bears")));
        game.activate(ALICE, "Power Conduit", modes(1), choosing("Triskelion"), targeting("Spellbook"));
        assertThat(game.permanent("Power Conduit")).isTapped();
        assertThat(game.permanent("Triskelion")).hasCounters(2, PLUS_ONE).hasPowerToughness(3, 3);
        assertThat(game.permanent("Spellbook")).hasCounters(0, CHARGE);
        game.resolve();

        assertThat(game.permanent("Spellbook")).hasCounters(1, CHARGE).hasCounters(0, PLUS_ONE);
        assertThat(game.permanent("Triskelion")).hasCounters(2, PLUS_ONE);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Power Conduit")
    @Rule({"700.2a", "601.2c", "122.1a"})
    void powerConduitTurnsACounterIntoAPlusOnePlusOneCounterOnACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Power Conduit", "Serum Tank").counters("Serum Tank", 2, CHARGE))
                .player(BOB, p -> p.battlefield("Spellbook", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                CANNOT_CHOOSE,
                () -> game.activate(ALICE, "Power Conduit", modes(2), choosing("Serum Tank"), targeting("Spellbook")));
        game.activate(ALICE, "Power Conduit", modes(2), choosing("Serum Tank"), targeting("Grizzly Bears"));
        assertThat(game.permanent("Serum Tank")).hasCounters(1, CHARGE);
        game.resolve();

        assertThat(game.permanent("Grizzly Bears"))
                .hasCounters(1, PLUS_ONE)
                .hasCounters(0, CHARGE)
                .hasPowerToughness(3, 3);
        assertThat(game.permanent("Serum Tank")).hasCounters(1, CHARGE);
        assertThat(game.permanent("Spellbook")).hasCounters(0, CHARGE);
    }

    @CardTest("Power Conduit")
    @Rule({"118.3", "602.1a"})
    void powerConduitNeedsACounterOnAPermanentOfItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Power Conduit", "Grizzly Bears", "Spellbook"))
                .player(BOB, p -> p.battlefield("Triskelion").counters("Triskelion", 3, PLUS_ONE))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(NO_COUNTER, () -> game.activate(ALICE, "Power Conduit", modes(1), targeting("Spellbook")));
        game.assertIllegal(
                NO_COUNTER,
                () -> game.activate(
                        ALICE, "Power Conduit", modes(2), choosing("Triskelion"), targeting("Grizzly Bears")));
        game.assertIllegal(
                NO_COUNTER,
                () -> game.activate(
                        ALICE, "Power Conduit", modes(2), choosing("Grizzly Bears"), targeting("Grizzly Bears")));

        assertThat(game.permanent("Triskelion")).hasCounters(3, PLUS_ONE);
        assertThat(game.permanent("Power Conduit")).isUntapped();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Power Conduit")
    @Rule({"122.1", "205.2b"})
    void powerConduitRemovesTheKindOfCounterThatItsControllerChooses(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Power Conduit", "Clockwork Beetle", "Ornithopter")
                                .counters("Clockwork Beetle", 2, PLUS_ONE)
                                .counters("Clockwork Beetle", 1, CHARGE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(
                ALICE,
                "Power Conduit",
                modes(1),
                choosing("Clockwork Beetle"),
                choosing(CHARGE),
                targeting("Ornithopter"));
        assertThat(game.permanent("Clockwork Beetle")).hasCounters(2, PLUS_ONE).hasCounters(0, CHARGE);
        game.resolve();

        // A charge counter on an artifact creature changes nothing about its power and toughness.
        assertThat(game.permanent("Ornithopter")).hasCounters(1, CHARGE).hasPowerToughness(0, 2);
        assertThat(game.permanent("Clockwork Beetle")).hasPowerToughness(2, 2);
    }

    @CardTest("Power Conduit")
    @Rule({"118.3", "122.1"})
    void powerConduitSpendsItsOwnCounterAndCannotBeUsedWhileTapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Power Conduit", "Grizzly Bears").counters("Power Conduit", 2, CHARGE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Power Conduit", modes(2), choosing("Power Conduit"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Power Conduit")).hasCounters(1, CHARGE).isTapped();
        assertThat(game.permanent("Grizzly Bears")).hasCounters(1, PLUS_ONE).hasPowerToughness(3, 3);

        game.assertIllegal(
                ALREADY_TAPPED,
                () -> game.activate(
                        ALICE, "Power Conduit", modes(2), choosing("Power Conduit"), targeting("Grizzly Bears")));
        assertThat(game.permanent("Power Conduit")).hasCounters(1, CHARGE);
    }

    // ---------------------------------------------------------------- Oblivion Stone

    @CardTest("Oblivion Stone")
    @Rule({"601.2c", "122.1"})
    void oblivionStonePutsAFateCounterOnAnyPermanent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Oblivion Stone", "4 Plains"))
                .player(BOB, p -> p.battlefield("Island", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                CANNOT_PAY, () -> game.activate(ALICE, "Oblivion Stone: 1", paying("3 Plains"), targeting("Island")));
        game.activate(ALICE, "Oblivion Stone: 1", paying("4 Plains"), targeting("Island"));
        assertThat(game.permanent("Oblivion Stone")).isTapped();
        game.resolve();

        assertThat(game.permanent("Island")).hasCounters(1, FATE);
        assertThat(game.permanent("Grizzly Bears")).hasCounters(0, FATE);
        assertThat(game.battlefield(ALICE)).contains("Oblivion Stone");
    }

    @CardTest("Oblivion Stone")
    @Rule({"701.8a", "701.21a", "608.2c", "122.1"})
    void oblivionStoneDestroysTheNonlandPermanentsOfEveryPlayerWithoutAFateCounter(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Oblivion Stone", "5 Plains", "Grizzly Bears", "Hill Giant")
                                .counters("Hill Giant", 1, FATE))
                .player(
                        BOB,
                        p -> p.battlefield("Island", "Spellbook", "Craw Wurm").counters("Spellbook", 1, FATE))
                .player(CAROL, p -> p.battlefield("Forest", "Glorious Anthem").counters("Forest", 1, FATE))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Oblivion Stone: 2", paying("5 Plains"));
        assertThat(game.graveyard(ALICE)).containsExactly("Oblivion Stone");
        assertThat(game.battlefield(BOB)).containsExactly("Island", "Spellbook", "Craw Wurm");
        game.resolve();

        assertThat(game.battlefield(ALICE))
                .containsExactly("Plains", "Plains", "Plains", "Plains", "Plains", "Hill Giant");
        assertThat(game.graveyard(ALICE)).containsExactly("Oblivion Stone", "Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Island", "Spellbook");
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(CAROL)).containsExactly("Forest");
        assertThat(game.graveyard(CAROL)).containsExactly("Glorious Anthem");
        assertThat(game.permanent("Hill Giant")).hasCounters(0, FATE);
        assertThat(game.permanent("Spellbook")).hasCounters(0, FATE);
        assertThat(game.permanent("Forest")).hasCounters(0, FATE);
    }

    @CardTest("Oblivion Stone")
    @Rule({"118.3", "701.8a"})
    void oblivionStoneSavesOnALaterTurnWhatItMarked(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Oblivion Stone", "9 Plains", "Grizzly Bears", "Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Oblivion Stone: 1", paying("4 Plains"), targeting("Grizzly Bears"));
        game.resolve();
        // Both abilities tap the Stone, so it cannot do both in one turn.
        game.assertIllegal(ALREADY_TAPPED, () -> game.activate(ALICE, "Oblivion Stone: 2", paying("5 Plains")));
        assertThat(game.battlefield(ALICE)).contains("Oblivion Stone");

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasCounters(1, FATE);
        game.activate(ALICE, "Oblivion Stone: 2", paying("5 Plains"));
        game.resolve();

        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears").doesNotContain("Hill Giant", "Oblivion Stone");
        assertThat(game.graveyard(ALICE)).containsExactly("Oblivion Stone", "Hill Giant");
        assertThat(game.permanent("Grizzly Bears")).hasCounters(0, FATE).hasPowerToughness(2, 2);
    }

    @CardTest("Oblivion Stone")
    @Rule({"122.1", "701.8a"})
    void oblivionStoneRemovesOnlyFateCountersAndLooksOnlyAtThem(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Oblivion Stone", "5 Plains", "Triskelion")
                                .counters("Triskelion", 3, PLUS_ONE)
                                .counters("Triskelion", 1, FATE))
                .player(BOB, p -> p.battlefield("Clockwork Beetle").counters("Clockwork Beetle", 2, PLUS_ONE))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Oblivion Stone: 2", paying("5 Plains"));
        game.resolve();

        assertThat(game.permanent("Triskelion"))
                .hasCounters(3, PLUS_ONE)
                .hasCounters(0, FATE)
                .hasPowerToughness(4, 4);
        assertThat(game.graveyard(BOB)).containsExactly("Clockwork Beetle");
        assertThat(game.battlefield(BOB)).isEmpty();
    }

    @CardTest("Oblivion Stone")
    @Rule({"701.21a", "118.3"})
    void oblivionStoneIsSacrificedEvenWithAFateCounterOfItsOwn(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Oblivion Stone", "5 Plains").counters("Oblivion Stone", 1, FATE))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, "Oblivion Stone: 2", paying("4 Plains")));
        game.activate(ALICE, "Oblivion Stone: 2", paying("5 Plains"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Oblivion Stone");
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
    }

    // ---------------------------------------------------------------- Jinxed Choker

    @CardTest("Jinxed Choker")
    @Rule({"513.1", "603.2b", "611.2a", "503.1", "122.1"})
    void jinxedChokerGoesToAnOpponentWithACounterAndHurtsItsNewController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Jinxed Choker"))
                .player(BOB)
                .startAt(ALICE, POSTCOMBAT_MAIN);

        game.advanceTo(END, targeting(BOB));
        assertThat(game.stack()).containsExactly("ability of Jinxed Choker");
        assertThat(game.permanent("Jinxed Choker")).isControlledBy(ALICE).hasCounters(0, CHARGE);
        game.resolve();
        assertThat(game.permanent("Jinxed Choker")).isControlledBy(BOB).hasCounters(1, CHARGE);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Jinxed Choker");
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.life(ALICE)).isEqualTo(20);

        game.advanceTo(END, targeting(ALICE));
        assertThat(game.activePlayer()).isEqualTo(BOB);
        game.resolve();
        assertThat(game.permanent("Jinxed Choker")).isControlledBy(ALICE).hasCounters(2, CHARGE);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(19);
    }

    @CardTest("Jinxed Choker")
    @Rule({"603.2b", "611.2a", "601.2c"})
    void jinxedChokerTriggersOnlyOnTheTurnsOfItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Jinxed Choker"))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, POSTCOMBAT_MAIN);

        game.advanceTo(END, targeting(CAROL));
        game.resolve();
        assertThat(game.permanent("Jinxed Choker")).isControlledBy(CAROL).hasCounters(1, CHARGE);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).isEmpty();
        game.advanceTo(BOB, END);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Jinxed Choker")).isControlledBy(CAROL).hasCounters(1, CHARGE);

        game.advanceTo(CAROL, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Jinxed Choker");
        game.resolve();
        assertThat(game.life(CAROL)).isEqualTo(19);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest(table = """
            Jinxed Choker | 0 | 20
            Jinxed Choker | 1 | 19
            Jinxed Choker | 4 | 16
            """)
    @Rule({"503.1", "603.2b", "608.2h"})
    void jinxedChokerDealsDamageEqualToItsCounters(Scenario scenario, String card, int counters, int life) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).counters(card, counters, CHARGE))
                .player(BOB)
                .startAt(BOB, POSTCOMBAT_MAIN);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of " + card);
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(life);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent(card)).hasCounters(counters, CHARGE).isControlledBy(ALICE);
    }

    @CardTest("Jinxed Choker")
    @Rule({"608.2d", "122.1"})
    void jinxedChokerGetsOrLosesACounterForThreeMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Jinxed Choker", "8 Swamp").counters("Jinxed Choker", 1, CHARGE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, "Jinxed Choker", paying("2 Swamp")));
        game.activate(ALICE, "Jinxed Choker", paying("3 Swamp"));
        assertThat(game.permanent("Jinxed Choker")).hasCounters(1, CHARGE).isUntapped();
        game.resolve(choosing("1"));
        assertThat(game.permanent("Jinxed Choker")).hasCounters(2, CHARGE);

        game.activate(ALICE, "Jinxed Choker", paying("3 Swamp"));
        game.resolve(choosing("2"));
        assertThat(game.permanent("Jinxed Choker")).hasCounters(1, CHARGE).isControlledBy(ALICE);
    }

    @CardTest("Jinxed Choker")
    @Rule("608.2d")
    void jinxedChokerWithoutCountersCanOnlyGetOne(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Jinxed Choker", "3 Swamp"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Jinxed Choker", paying("3 Swamp"));
        game.assertIllegal("cannot choose 2 for OPTION, only [1]", () -> game.resolve(choosing("2")));
        game.resolve(choosing("1"));

        assertThat(game.permanent("Jinxed Choker")).hasCounters(1, CHARGE);
    }

    // ---------------------------------------------------------------- Synod Sanctum

    @CardTest("Synod Sanctum")
    @Rule({"406.2", "601.2c", "118.3"})
    void synodSanctumExilesAPermanentOfItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Synod Sanctum", "2 Plains", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                CANNOT_CHOOSE,
                () -> game.activate(ALICE, "Synod Sanctum: 1", paying("2 Plains"), targeting("Hill Giant")));
        game.assertIllegal(
                CANNOT_PAY,
                () -> game.activate(ALICE, "Synod Sanctum: 1", paying("Plains"), targeting("Grizzly Bears")));
        game.activate(ALICE, "Synod Sanctum: 1", paying("2 Plains"), targeting("Grizzly Bears"));
        assertThat(game.permanent("Synod Sanctum")).isTapped();
        game.resolve();

        assertThat(game.exile(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Synod Sanctum", "Plains", "Plains");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    @CardTest("Synod Sanctum")
    @Rule({"607.2a", "406.6", "701.21a", "110.2a"})
    void synodSanctumReturnsEverythingItExiled(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Synod Sanctum", "6 Plains", "Grizzly Bears", "Spellbook"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Synod Sanctum: 1", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve();
        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, "Synod Sanctum: 1", paying("2 Plains"), targeting("Spellbook"));
        game.resolve();
        assertThat(game.exile(ALICE)).containsExactly("Grizzly Bears", "Spellbook");

        // The second ability has no tap symbol, so a tapped Sanctum can pay it.
        game.activate(ALICE, "Synod Sanctum: 2", paying("2 Plains"));
        assertThat(game.graveyard(ALICE)).containsExactly("Synod Sanctum");
        assertThat(game.exile(ALICE)).containsExactly("Grizzly Bears", "Spellbook");
        game.resolve();

        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.battlefield(ALICE))
                .contains("Grizzly Bears", "Spellbook")
                .doesNotContain("Synod Sanctum");
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE).isUntapped();
        assertThat(game.permanent("Spellbook")).isControlledBy(ALICE);
    }

    @CardTest("Synod Sanctum")
    @Rule({"607.2a", "406.6"})
    void synodSanctumReturnsOnlyWhatThatSanctumExiled(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Synod Sanctum#first", "Synod Sanctum#second", "6 Plains", "Grizzly Bears")
                                .exile("Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "#first: 1", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve();
        game.activate(ALICE, "#second: 2", paying("2 Plains"));
        game.resolve();
        assertThat(game.exile(ALICE)).containsExactly("Hill Giant", "Grizzly Bears");
        assertThat(game.graveyard(ALICE)).containsExactly("Synod Sanctum#second");

        game.activate(ALICE, "#first: 2", paying("2 Plains"));
        game.resolve();
        assertThat(game.exile(ALICE)).containsExactly("Hill Giant");
        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears").doesNotContain("Hill Giant");
    }

    @CardTest("Synod Sanctum")
    @Rule({"108.3", "110.2a", "704.5m"})
    void synodSanctumKeepsForItsControllerAPermanentThatAnotherPlayerOwns(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Synod Sanctum", "4 Island", "4 Plains")
                                .hand("Steal Artifact"))
                .player(BOB, p -> p.battlefield("Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Steal Artifact", paying("4 Island"), targeting("Ornithopter"));
        game.resolve();
        game.activate(ALICE, "Synod Sanctum: 1", paying("2 Plains"), targeting("Ornithopter"));
        game.resolve();
        assertThat(game.exile(BOB)).containsExactly("Ornithopter");
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Steal Artifact");

        game.activate(ALICE, "Synod Sanctum: 2", paying("2 Plains"));
        game.resolve();
        assertThat(game.permanent("Ornithopter")).isControlledBy(ALICE);
        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.exile(BOB)).isEmpty();

        // Nothing ends this: the Ornithopter entered under Alice's control.
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Ornithopter")).isControlledBy(ALICE);
    }

    @CardTest("Synod Sanctum")
    @Rule({"111.7", "704.5d", "607.2a"})
    void synodSanctumCannotReturnAToken(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Synod Sanctum", "Nuisance Engine", "6 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nuisance Engine", paying("2 Plains"));
        game.resolve();
        game.activate(ALICE, "Synod Sanctum: 1", paying("2 Plains"), targeting("Pest Token"));
        game.resolve();
        assertThat(game.battlefield(ALICE)).doesNotContain("Pest Token");
        assertThat(game.exile(ALICE)).isEmpty();

        game.activate(ALICE, "Synod Sanctum: 2", paying("2 Plains"));
        game.resolve();
        assertThat(game.battlefield(ALICE)).doesNotContain("Pest Token", "Synod Sanctum");
        assertThat(game.graveyard(ALICE)).containsExactly("Synod Sanctum");
    }

    @CardTest("Synod Sanctum")
    @Rule({"122.2", "400.7", "614.1c", "603.6a"})
    void synodSanctumReturnsANewObjectThatEntersAgain(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Synod Sanctum", "Serum Tank", "Triskelion", "4 Plains")
                                .counters("Triskelion", 1, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Triskelion")).hasPowerToughness(2, 2);

        game.activate(ALICE, "Synod Sanctum: 1", paying("2 Plains"), targeting("Triskelion"));
        game.resolve();
        assertThat(game.exile(ALICE)).containsExactly("Triskelion");
        game.activate(ALICE, "Synod Sanctum: 2", paying("2 Plains"));
        game.resolve();

        // It is a new Triskelion: its one counter is gone, and it enters with three. The Serum Tank sees an artifact.
        assertThat(game.permanent("Triskelion")).hasCounters(3, PLUS_ONE).hasPowerToughness(4, 4);
        assertThat(game.stack()).containsExactly("ability of Serum Tank");
        game.resolve();
        assertThat(game.permanent("Serum Tank")).hasCounters(1, CHARGE);
    }

    @CardTest("Synod Sanctum")
    @Rule({"607.2a", "701.8a"})
    void synodSanctumLeavesItsCardsInExileWhenItIsDestroyed(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Synod Sanctum", "2 Plains", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("2 Mountain").hand("Shatter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Synod Sanctum: 1", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve();
        game.pass();
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Synod Sanctum"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Synod Sanctum");
        assertThat(game.exile(ALICE)).containsExactly("Grizzly Bears");
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.exile(ALICE)).containsExactly("Grizzly Bears");
    }

    @CardTest("Synod Sanctum")
    @Rule({"607.2a", "110.2a", "602.1a"})
    void synodSanctumReturnsTheCardsToThePlayerWhoSacrificesIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Synod Sanctum", "2 Plains", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("6 Island").hand("Steal Artifact"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Synod Sanctum: 1", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve();
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Steal Artifact", paying("4 Island"), targeting("Synod Sanctum"));
        game.resolve();
        assertThat(game.permanent("Synod Sanctum")).isControlledBy(BOB);
        game.activate(BOB, "Synod Sanctum: 2", paying("2 Island"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB);
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Synod Sanctum");
        assertThat(game.graveyard(BOB)).containsExactly("Steal Artifact");
    }

    // ---------------------------------------------------------------- Nuisance Engine

    @CardTest("Nuisance Engine")
    @Rule({"111.1", "111.2", "111.3", "111.4", "118.3"})
    void nuisanceEngineCreatesAPest(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Nuisance Engine", "4 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nuisance Engine", paying("2 Plains"));
        assertThat(game.permanent("Nuisance Engine")).isTapped();
        game.resolve();

        assertThat(game.battlefield(ALICE))
                .filteredOn(name -> !"Plains".equals(name))
                .containsExactly("Nuisance Engine", "Pest Token");
        assertThat(game.permanent("Pest Token"))
                .hasPowerToughness(0, 1)
                .hasExactColors()
                .hasExactTypes("artifact", "creature", "pest")
                .hasNoAbilities()
                .isControlledBy(ALICE)
                .isUntapped();
        assertThat(game.battlefield(BOB)).isEmpty();
        game.assertIllegal(ALREADY_TAPPED, () -> game.activate(ALICE, "Nuisance Engine", paying("2 Plains")));
    }

    @CardTest("Nuisance Engine")
    @Rule("118.3")
    void nuisanceEngineNeedsTwoMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Nuisance Engine", "Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, "Nuisance Engine", paying("Plains")));
        assertThat(game.battlefield(ALICE)).containsExactly("Nuisance Engine", "Plains");
        assertThat(game.permanent("Nuisance Engine")).isUntapped();
    }

    @CardTest("Nuisance Engine")
    @Rule({"111.1", "509.1a"})
    void nuisanceEngineCreatesAPestEachTurnAndThePestsBlock(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Nuisance Engine", "2 Plains"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nuisance Engine", paying("2 Plains"));
        game.resolve();
        game.advanceTo(BOB, DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Pest Token", "Hill Giant"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.battlefield(ALICE)).doesNotContain("Pest Token");
        assertThat(game.graveyard(ALICE)).isEmpty();

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, "Nuisance Engine", paying("2 Plains"));
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsOnlyOnce("Pest Token");
    }

    // ---------------------------------------------------------------- Dross Scorpion

    @CardTest("Dross Scorpion")
    @Rule({"603.10a", "603.6c", "701.26a"})
    void drossScorpionUntapsAnArtifactWhenItDies(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Dross Scorpion").tapped("Rod of Ruin"))
                .player(BOB, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Dross Scorpion")).hasPowerToughness(3, 1);

        game.cast(BOB, "Shock", paying("Mountain"), targeting("Dross Scorpion"));
        game.resolve(targeting("Rod of Ruin"));
        assertThat(game.graveyard(ALICE)).containsExactly("Dross Scorpion");
        assertThat(game.stack()).containsExactly("ability of Dross Scorpion");
        assertThat(game.permanent("Rod of Ruin")).isTapped();
        game.resolve(accepting());

        assertThat(game.permanent("Rod of Ruin")).isUntapped();
    }

    @CardTest("Dross Scorpion")
    @Rule({"603.6c", "601.2c", "205.2b"})
    void drossScorpionSeesTheArtifactCreaturesOfEveryPlayerDie(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Dross Scorpion", "Mountain", "Grizzly Bears")
                                .hand("Shock"))
                .player(BOB, p -> p.battlefield("Ornithopter").tapped("Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Ornithopter"));
        game.assertIllegal(CANNOT_CHOOSE, () -> game.resolve(targeting("Grizzly Bears")));
        game.resolve(targeting("Spellbook"));
        assertThat(game.graveyard(BOB)).containsExactly("Ornithopter");
        assertThat(game.stack()).containsExactly("ability of Dross Scorpion");
        game.resolve(accepting());

        assertThat(game.permanent("Spellbook")).isUntapped().isControlledBy(BOB);
        assertThat(game.battlefield(ALICE)).contains("Dross Scorpion");
    }

    @CardTest("Dross Scorpion")
    @Rule("608.2d")
    void drossScorpionMayLeaveTheArtifactTapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Dross Scorpion", "Ornithopter", "Mountain")
                                .tapped("Rod of Ruin")
                                .hand("Shock"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Ornithopter"));
        game.resolve(targeting("Rod of Ruin"));
        game.resolve(declining());

        assertThat(game.permanent("Rod of Ruin")).isTapped();
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Dross Scorpion")
    @Rule({"603.6c", "205.2b"})
    void drossScorpionIgnoresOtherCreaturesAndOtherArtifacts(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Dross Scorpion", "3 Mountain")
                                .tapped("Rod of Ruin")
                                .hand("Shock", "Shatter"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Shatter", paying("2 Mountain"), targeting("Spellbook"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears", "Spellbook");
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Rod of Ruin")).isTapped();
    }

    @CardTest("Dross Scorpion")
    @Rule("603.3d")
    void drossScorpionDoesNothingWithoutAnArtifactToTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Dross Scorpion"))
                .player(BOB, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("Mountain"), targeting("Dross Scorpion"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Dross Scorpion");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Dross Scorpion")
    @Rule({"603.10a", "603.2c"})
    void drossScorpionSeesACreatureThatDiesWithIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Dross Scorpion", "Ornithopter", "2 Mountain")
                                .tapped("Rod of Ruin", "Spellbook")
                                .hand("Pyroclasm"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Pyroclasm", paying("2 Mountain"));
        game.resolve(
                ordering("Dross Scorpion", "Ornithopter"),
                ordering("Dross Scorpion: 1", "Dross Scorpion: 2"),
                targeting("Rod of Ruin"),
                targeting("Spellbook"));
        assertThat(game.graveyard(ALICE)).contains("Dross Scorpion", "Ornithopter");
        assertThat(game.stack()).containsExactly("ability of Dross Scorpion", "ability of Dross Scorpion");
        game.resolve(accepting());
        game.resolve(accepting());

        assertThat(game.permanent("Rod of Ruin")).isUntapped();
        assertThat(game.permanent("Spellbook")).isUntapped();
    }

    @CardTest("Dross Scorpion")
    @Rule({"111.7", "603.6c"})
    void drossScorpionSeesAnArtifactCreatureTokenDie(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Dross Scorpion", "Nuisance Engine", "2 Plains"))
                .player(BOB, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nuisance Engine", paying("2 Plains"));
        game.resolve();
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Pest Token"));
        game.resolve(targeting("Nuisance Engine"));
        assertThat(game.stack()).containsExactly("ability of Dross Scorpion");
        game.resolve(accepting());

        assertThat(game.permanent("Nuisance Engine")).isUntapped();
        assertThat(game.battlefield(ALICE)).doesNotContain("Pest Token");
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    // ---------------------------------------------------------------- Living Hive

    @CardTest("Living Hive")
    @Rule({"111.1", "111.2", "111.3", "111.4", "510.1b"})
    void livingHiveCreatesAnInsectForEachDamageToThePlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Living Hive"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Living Hive")).hasPowerToughness(6, 6).has("trample");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Living Hive"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(14);
        assertThat(game.stack()).containsExactly("ability of Living Hive");
        assertThat(game.battlefield(ALICE)).containsExactly("Living Hive");
        game.resolve();

        assertThat(game.battlefield(ALICE))
                .containsExactly(
                        "Living Hive",
                        "Insect Token",
                        "Insect Token",
                        "Insect Token",
                        "Insect Token",
                        "Insect Token",
                        "Insect Token");
        assertThat(game.permanent("Insect Token"))
                .hasPowerToughness(1, 1)
                .hasExactColors("green")
                .hasExactTypes("creature", "insect")
                .hasNoAbilities()
                .isControlledBy(ALICE);
        assertThat(game.battlefield(BOB)).isEmpty();
    }

    @CardTest("Living Hive")
    @Rule({"702.19b", "510.1c"})
    void livingHiveCountsOnlyTheDamageThatTramplesOver(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Living Hive"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Living Hive"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", "Living Hive"));
        game.advanceTo(COMBAT_DAMAGE, assigning("Living Hive", to("Eager Cadet", 1), to("Bob", 5)));
        assertThat(game.life(BOB)).isEqualTo(15);
        game.resolve();

        assertThat(game.battlefield(ALICE))
                .containsExactly(
                        "Living Hive", "Insect Token", "Insect Token", "Insect Token", "Insect Token", "Insect Token");
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
    }

    @CardTest("Living Hive")
    @Rule({"702.19b", "510.1c"})
    void livingHiveCreatesNothingWhenAllItsDamageGoesToTheBlocker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Living Hive"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Living Hive"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Living Hive"));
        game.advanceTo(COMBAT_DAMAGE, assigning("Living Hive", to("Hill Giant", 6)));

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Living Hive");
        assertThat(game.permanent("Living Hive")).hasDamage(3);
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
    }

    @CardTest("Living Hive")
    @Rule({"510.1d", "702.19a"})
    void livingHiveCreatesNothingWhenItBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Living Hive"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Living Hive", "Hill Giant"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.battlefield(ALICE)).containsExactly("Living Hive");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Living Hive")
    @Rule("603.2g")
    void livingHiveCreatesNothingWhenItsDamageIsPrevented(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Living Hive"))
                .player(BOB, p -> p.battlefield("Plains").hand("Holy Day"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Living Hive"));
        game.pass();
        game.cast(BOB, "Holy Day", paying("Plains"));
        game.resolve();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.battlefield(ALICE)).containsExactly("Living Hive");
    }

    @CardTest("Living Hive")
    @Rule({"111.2", "508.1a"})
    void livingHiveGivesItsInsectsToItsControllerWhoeverItHits(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Living Hive"))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(CAROL, "Living Hive"));
        game.advanceTo(COMBAT_DAMAGE);
        game.resolve();

        assertThat(game.life(CAROL)).isEqualTo(14);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.battlefield(ALICE)).hasSize(7).containsOnlyOnce("Living Hive");
        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.battlefield(CAROL)).isEmpty();
    }

    @CardTest("Living Hive")
    @Rule({"510.1b", "603.2c"})
    void livingHiveCreatesInsectsAgainOnEachHit(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Living Hive", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        // The damage of another creature creates nothing.
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(ALICE, DECLARE_ATTACKERS, attacking("Living Hive"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(12);
        game.resolve();
        assertThat(game.battlefield(ALICE)).hasSize(8);
    }

    // ---------------------------------------------------------------- Stalking Stones

    @CardTest("Stalking Stones")
    @Rule({"605.1a", "605.3b"})
    void stalkingStonesAddsColorlessMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Stalking Stones"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Stalking Stones")).hasExactTypes("land").hasExactColors();

        game.activate(ALICE, "Stalking Stones: 1");

        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        assertThat(game.permanent("Stalking Stones")).isTapped();
    }

    @CardTest("Stalking Stones")
    @Rule({"205.1b", "613.1d", "613.4b", "611.2a", "603.6a"})
    void stalkingStonesBecomesAnArtifactCreatureThatIsStillALandForTheRestOfTheGame(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Stalking Stones", "6 Plains", "Serum Tank"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, "Stalking Stones: 2", paying("5 Plains")));
        game.activate(ALICE, "Stalking Stones: 2", paying("6 Plains"));
        assertThat(game.permanent("Stalking Stones")).hasExactTypes("land").isUntapped();
        game.resolve();

        assertThat(game.permanent("Stalking Stones"))
                .hasExactTypes("land", "artifact", "creature", "elemental")
                .hasPowerToughness(3, 3)
                .hasExactColors()
                .isControlledBy(ALICE)
                .isUntapped();
        // It became an artifact; it did not enter.
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Serum Tank")).hasCounters(0, CHARGE);

        // It was under Alice's control when her turn began, so it still taps for mana.
        game.activate(ALICE, "Stalking Stones: 1");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Stalking Stones"))
                .hasExactTypes("land", "artifact", "creature", "elemental")
                .hasPowerToughness(3, 3);
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Stalking Stones"))
                .hasExactTypes("land", "artifact", "creature", "elemental")
                .hasPowerToughness(3, 3);
    }

    @CardTest("Stalking Stones")
    @Rule({"605.3b", "118.3"})
    void stalkingStonesPaysForItselfWithItsOwnMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Stalking Stones", "5 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Stalking Stones: 2", paying("Stalking Stones: 1", "5 Plains"));
        game.resolve();

        assertThat(game.permanent("Stalking Stones"))
                .hasExactTypes("land", "artifact", "creature", "elemental")
                .hasPowerToughness(3, 3)
                .isTapped();
    }

    @CardTest("Stalking Stones")
    @Rule({"302.6", "508.1a"})
    void stalkingStonesAttacksOnTheTurnItBecomesACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Stalking Stones", "6 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Stalking Stones: 2", paying("6 Plains"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Stalking Stones"));
        assertThat(game.permanent("Stalking Stones")).isAttacking().isTapped();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(17);
    }

    @CardTest("Stalking Stones")
    @Rule({"305.1", "302.6", "602.5a"})
    void stalkingStonesPlayedThisTurnCannotTapForManaOnceItIsACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Stalking Stones").battlefield("6 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Stalking Stones");
        assertThat(game.stack()).isEmpty();
        game.activate(ALICE, "Stalking Stones: 2", paying("6 Plains"));
        game.resolve();
        assertThat(game.permanent("Stalking Stones")).hasPowerToughness(3, 3);

        game.assertIllegal(SICK, () -> game.activate(ALICE, "Stalking Stones: 1"));
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent("Stalking Stones")).isUntapped();
    }

    @CardTest("Stalking Stones")
    @Rule({"305.1", "605.1a"})
    void stalkingStonesPlayedThisTurnTapsForManaWhileItIsOnlyALand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Stalking Stones"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Stalking Stones");
        game.activate(ALICE, "Stalking Stones: 1");

        assertThat(game.mana(ALICE)).isEqualTo("{C}");
    }

    @CardTest("Stalking Stones")
    @Rule({"205.2b", "601.2c", "701.8a", "603.6c"})
    void stalkingStonesIsDestroyedAsAnArtifactAndDiesAsAnArtifactCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Stalking Stones", "6 Plains", "2 Mountain", "Dross Scorpion")
                                .tapped("Rod of Ruin")
                                .hand("Shatter"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                CANNOT_CHOOSE, () -> game.cast(ALICE, "Shatter", paying("2 Mountain"), targeting("Stalking Stones")));
        game.activate(ALICE, "Stalking Stones: 2", paying("6 Plains"));
        game.resolve();
        game.cast(ALICE, "Shatter", paying("2 Mountain"), targeting("Stalking Stones"));
        game.resolve(targeting("Rod of Ruin"));

        assertThat(game.graveyard(ALICE)).containsExactly("Stalking Stones", "Shatter");
        assertThat(game.stack()).containsExactly("ability of Dross Scorpion");
        game.resolve(accepting());
        assertThat(game.permanent("Rod of Ruin")).isUntapped();
    }

    @CardTest("Stalking Stones")
    @Rule({"611.2a", "613.4b", "613.4c"})
    void stalkingStonesStaysThreeThreeWhenItIsAnimatedAgain(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Stalking Stones", "12 Plains", "Power Conduit", "Serum Tank")
                                .counters("Serum Tank", 1, CHARGE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Stalking Stones: 2", paying("6 Plains"));
        game.resolve();
        game.activate(ALICE, "Power Conduit", modes(2), choosing("Serum Tank"), targeting("Stalking Stones"));
        game.resolve();
        assertThat(game.permanent("Stalking Stones")).hasPowerToughness(4, 4);

        game.activate(ALICE, "Stalking Stones: 2", paying("6 Plains"));
        game.resolve();
        assertThat(game.permanent("Stalking Stones"))
                .hasExactTypes("land", "artifact", "creature", "elemental")
                .hasCounters(1, PLUS_ONE)
                .hasPowerToughness(4, 4);
    }
}
