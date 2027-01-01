package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.discarding;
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
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** Creatures with triggered abilities outside combat. */
class CreaturesBTriggeredTest {
    @CardTest(table = """
            Serpent Warrior | {C}{C}{B} | 17 | 20 | 20
            Venerable Monk  | {C}{C}{W} | 22 | 20 | 20
            Maggot Carrier  | {B}       | 19 | 19 | 19
            """)
    @Rule({"119.3", "603.6a"})
    void changesLifeWhenItEnters(Scenario scenario, String card, String mana, int alice, int bob, int carol) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.stack()).containsExactly("ability of " + card);
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(alice);
        assertThat(game.life(BOB)).isEqualTo(bob);
        assertThat(game.life(CAROL)).isEqualTo(carol);
        assertThat(game.battlefield(ALICE)).containsExactly(card);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Serpent Warrior")
    @Rule({"119.3", "704.5a"})
    void serpentWarriorCanBeCastWithLessThanThreeLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Serpent Warrior").mana("{C}{C}{B}").life(2))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Serpent Warrior");
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Serpent Warrior");
        game.resolve();

        assertThat(game.winner()).contains(BOB);
    }

    @CardTest("Ravenous Rats")
    @Rule({"603.3d", "701.9b"})
    void ravenousRatsMakeOneOpponentDiscard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Ravenous Rats", "Forest").mana("{C}{B}"))
                .player(BOB, p -> p.hand("Island"))
                .player(CAROL, p -> p.hand("Shock", "Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Ravenous Rats");
        game.resolve(targeting(CAROL));
        game.resolve(by(CAROL, discarding("Mountain")));

        assertThat(game.hand(CAROL)).containsExactly("Shock");
        assertThat(game.graveyard(CAROL)).containsExactly("Mountain");
        assertThat(game.hand(BOB)).containsExactly("Island");
        assertThat(game.hand(ALICE)).containsExactly("Forest");
    }

    @CardTest("Ravenous Rats")
    @Rule("603.3d")
    void ravenousRatsCannotTargetTheirController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Ravenous Rats", "Forest").mana("{C}{B}"))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Ravenous Rats");

        game.assertIllegal("cannot choose", () -> game.resolve(targeting(ALICE)));
    }

    @CardTest("Verduran Enchantress")
    @Rule({"603.2", "603.5"})
    void verduranEnchantressDrawsForEnchantmentSpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Verduran Enchantress").hand("Karma").mana("{C}{C}{W}{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Karma");
        assertThat(game.stack()).containsExactly("ability of Verduran Enchantress", "Karma");
        game.resolve(accepting());

        assertThat(game.hand(ALICE)).containsExactly("Plains");
        assertThat(game.stack()).containsExactly("Karma");
    }

    @CardTest("Verduran Enchantress")
    @Rule("603.5")
    void verduranEnchantressMayNotDraw(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Verduran Enchantress")
                                .hand("Holy Strength")
                                .mana("{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Holy Strength", targeting("Verduran Enchantress"));
        game.resolve(declining());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).hasSize(20);
    }

    @CardTest("Verduran Enchantress")
    @Rule("603.2")
    void verduranEnchantressIgnoresOtherSpells(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Verduran Enchantress")
                                .hand("Rod of Ruin")
                                .mana("{C}{C}{C}{C}"))
                .player(BOB, p -> p.hand("Karma").battlefield("4 Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Rod of Ruin");
        assertThat(game.stack()).containsExactly("Rod of Ruin");
        game.resolve();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Karma", paying("4 Plains"));
        assertThat(game.stack()).containsExactly("Karma");
    }

    @CardTest("Fungusaur")
    @Rule({"120.3e", "122.1", "603.2"})
    void fungusaurGrowsWhenDamaged(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Fungusaur", "Grizzly Bears", "Rod of Ruin")
                                .mana("{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Rod of Ruin", targeting("Fungusaur"));
        game.resolve();
        assertThat(game.permanent("Fungusaur")).hasDamage(1).hasCounters(0, "+1/+1");
        game.resolve();
        assertThat(game.permanent("Fungusaur"))
                .hasDamage(1)
                .hasCounters(1, "+1/+1")
                .hasPowerToughness(3, 3);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Fungusaur")).hasDamage(0).hasPowerToughness(3, 3);
        assertThat(game.permanent("Grizzly Bears")).hasCounters(0, "+1/+1");
    }

    @CardTest("Fungusaur")
    @Rule({"510.2", "603.2c"})
    void fungusaurGetsOneCounterForDamageAtTheSameTime(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Fungusaur").counters("Fungusaur", 1, "+1/+1"))
                .player(BOB, p -> p.battlefield("Eager Cadet", "Fugitive Wizard"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Fungusaur"));
        game.advanceTo(
                DECLARE_BLOCKERS, blocking("Eager Cadet", "Fungusaur"), blocking("Fugitive Wizard", "Fungusaur"));
        game.advanceTo(
                COMBAT_DAMAGE,
                assigning("Fungusaur", to("Eager Cadet", 1), to("Fugitive Wizard", 2)),
                by(BOB, ordering("1", "2")));
        assertThat(game.stack()).containsExactly("ability of Fungusaur");
        game.resolve();

        assertThat(game.permanent("Fungusaur")).hasDamage(2).hasCounters(2, "+1/+1");
    }

    @CardTest("Fungusaur")
    @Rule("704.5g")
    void fungusaurDiesFromLethalDamageBeforeItGrows(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Fungusaur").hand("Shock").mana("{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Fungusaur"));
        game.resolveStack();

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Shock", "Fungusaur");
    }

    @CardTest("Primeval Force")
    @Rule({"118.12a", "603.5"})
    void primevalForceStaysForThreeForests(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Primeval Force")
                                .battlefield("4 Forest", "Island")
                                .mana("{C}{C}{G}{G}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Primeval Force");
        game.resolve();
        assertThat(game.battlefield(ALICE)).hasSize(6);
        game.resolve(accepting(), sacrificing("3 Forest"), ordering("1", "2", "3"));

        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder("Primeval Force", "Forest", "Island");
        assertThat(game.graveyard(ALICE)).containsExactly("Forest", "Forest", "Forest");
    }

    @CardTest("Primeval Force")
    @Rule({"118.12a", "701.21a"})
    void primevalForceIsSacrificedIfItsControllerRefuses(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Primeval Force").battlefield("3 Forest").mana("{C}{C}{G}{G}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Primeval Force");
        game.resolve();
        game.resolve(declining());

        assertThat(game.graveyard(ALICE)).containsExactly("Primeval Force");
        assertThat(game.battlefield(ALICE)).containsExactly("Forest", "Forest", "Forest");
    }

    @CardTest("Primeval Force")
    @Rule({"118.3", "118.12a", "608.2d"})
    void primevalForceIsSacrificedWithOnlyTwoForests(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Primeval Force")
                                .battlefield("2 Forest", "Island")
                                .mana("{C}{C}{G}{G}{G}"))
                .player(BOB, p -> p.battlefield("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Primeval Force");
        game.resolve();
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Primeval Force");
        assertThat(game.battlefield(ALICE)).containsExactly("Forest", "Forest", "Island");
        assertThat(game.battlefield(BOB)).containsExactly("Forest");
    }

    @CardTest("Mogg Sentry")
    @Rule({"514.2", "603.2"})
    void moggSentryGrowsForEachSpellOfOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mogg Sentry"))
                .player(BOB, p -> p.hand("Grizzly Bears", "Shock").mana("{C}{G}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", targeting(ALICE));
        assertThat(game.stack()).containsExactly("ability of Mogg Sentry", "Shock");
        game.resolve();
        assertThat(game.permanent("Mogg Sentry")).hasPowerToughness(3, 3);
        game.resolve();
        game.cast(BOB, "Grizzly Bears");
        game.resolve();
        assertThat(game.permanent("Mogg Sentry")).hasPowerToughness(5, 5);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Mogg Sentry")).hasPowerToughness(1, 1);
    }

    @CardTest("Mogg Sentry")
    @Rule("603.2")
    void moggSentryIgnoresItsControllersSpells(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Mogg Sentry").hand("Shock").mana("{R}"))
                .player(BOB, p -> p.battlefield("Shock Troops"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting(BOB));
        assertThat(game.stack()).containsExactly("Shock");
        game.resolve();

        game.pass();
        game.activate(BOB, "Shock Troops", targeting(ALICE));
        assertThat(game.stack()).containsExactly("ability of Shock Troops");
    }

    @CardTest("Sage Owl")
    @Rule("401.4")
    void sageOwlReordersTheTopFourCards(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Sage Owl")
                                .mana("{C}{U}")
                                .library("Forest", "Island", "Swamp", "Mountain", "Plains", "Shock"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Sage Owl");
        game.resolve();
        game.resolve(ordering("Swamp", "Mountain", "Forest", "Island"));

        assertThat(game.library(ALICE)).containsExactly("Swamp", "Mountain", "Forest", "Island", "Plains", "Shock");
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.events())
                .contains(
                        "Alice looks at Forest",
                        "Alice looks at Island",
                        "Alice looks at Swamp",
                        "Alice looks at Mountain")
                .doesNotContain("Alice looks at Plains");
    }

    @CardTest("Sage Owl")
    @Rule("609.3")
    void sageOwlLooksAtFewerCards(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sage Owl").mana("{C}{U}").library("Forest", "Island"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Sage Owl");
        game.resolve();
        game.resolve(ordering("Island", "Forest"));

        assertThat(game.library(ALICE)).containsExactly("Island", "Forest");
        assertThat(game.winner()).isEmpty();
    }

    @CardTest("Rukh Egg")
    @Rule({"111.3", "111.4", "603.7", "700.4"})
    void rukhEggHatchesAtTheNextEndStep(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Rukh Egg").hand("Lightning Blast").mana("{C}{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Lightning Blast", targeting("Rukh Egg"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains("Rukh Egg");
        game.resolve();
        assertThat(game.battlefield(ALICE)).isEmpty();

        game.advanceTo(END);
        assertThat(game.battlefield(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Bird Token");
        assertThat(game.permanent("Bird Token"))
                .hasPowerToughness(4, 4)
                .hasExactColors("red")
                .hasExactTypes("creature", "bird")
                .has("flying");

        game.advanceTo(BOB, END);
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Bird Token");
    }

    @CardTest("Rukh Egg")
    @Rule("513.2")
    void rukhEggThatDiesDuringAnEndStepHatchesNextTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Rukh Egg").hand("Lightning Blast").mana("{C}{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, END);

        game.cast(ALICE, "Lightning Blast", targeting("Rukh Egg"));
        game.resolveStack();
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.battlefield(ALICE)).isEmpty();

        game.advanceTo(BOB, END);
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Bird Token");
    }

    @CardTest("Rukh Egg")
    @Rule("700.4")
    void rukhEggDoesNotHatchWhenReturnedToHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Rukh Egg").hand("Unsummon").mana("{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Unsummon", targeting("Rukh Egg"));
        game.resolve();
        assertThat(game.stack()).isEmpty();

        game.advanceTo(END);
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.hand(ALICE)).containsExactly("Rukh Egg");
    }

    @CardTest("Rukh Egg")
    @Rule({"603.7", "400.7"})
    void rukhEggHatchesEvenIfItLeftTheGraveyard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Rukh Egg", "Swamp")
                                .hand("Lightning Blast", "Raise Dead")
                                .mana("{C}{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Lightning Blast", targeting("Rukh Egg"));
        game.resolve();
        game.resolve();
        game.cast(ALICE, "Raise Dead", paying("Swamp"), targeting("Rukh Egg"));
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Rukh Egg");
        assertThat(game.graveyard(ALICE)).doesNotContain("Rukh Egg");

        game.advanceTo(END);
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Swamp", "Bird Token");
        assertThat(game.hand(ALICE)).containsExactly("Rukh Egg");
    }

    @CardTest("Rukh Egg")
    @Rule({"603.7e", "603.10a"})
    void rukhEggHatchesForItsLastController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Rukh Egg").hand("Lightning Blast").mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.attached("Confiscate", "Rukh Egg"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Lightning Blast", targeting("Rukh Egg"));
        game.resolveStack();
        assertThat(game.graveyard(ALICE)).contains("Rukh Egg");
        game.advanceTo(END);
        game.resolve();

        assertThat(game.battlefield(BOB)).containsExactly("Bird Token");
        assertThat(game.battlefield(ALICE)).isEmpty();
    }

    @CardTest("Nekrataal")
    @Rule({"603.3d", "701.19c"})
    void nekrataalDestroysWithoutRegeneration(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hill Giant").hand("Nekrataal").mana("{C}{C}{B}{B}"))
                .player(BOB, p -> p.battlefield("Horned Troll", "Forest", "Drudge Skeletons", "Patagia Golem"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.activate(BOB, "Horned Troll", paying("Forest"));
        game.resolve();
        game.cast(ALICE, "Nekrataal");
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Drudge Skeletons")));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Patagia Golem")));
        game.resolve(targeting("Horned Troll"));
        assertThat(game.battlefield(BOB)).contains("Horned Troll");
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Horned Troll");
        assertThat(game.battlefield(ALICE)).containsExactly("Hill Giant", "Nekrataal");
    }

    @CardTest("Nekrataal")
    @Rule("603.3d")
    void nekrataalMustDestroyItsControllersCreatureIfThereIsNoOther(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hill Giant").hand("Nekrataal").mana("{C}{C}{B}{B}"))
                .player(BOB, p -> p.battlefield("Drudge Skeletons", "Patagia Golem"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Nekrataal");
        game.resolveStack();

        assertThat(game.graveyard(ALICE)).containsExactly("Hill Giant");
    }

    @CardTest("Nekrataal")
    @Rule("603.3d")
    void nekrataalDoesNothingWithoutLegalTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Nekrataal").mana("{C}{C}{B}{B}"))
                .player(BOB, p -> p.battlefield("Drudge Skeletons", "Patagia Golem"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Nekrataal");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Nekrataal");
        assertThat(game.battlefield(BOB)).containsExactly("Drudge Skeletons", "Patagia Golem");
    }

    @CardTest("Brass Herald")
    @Rule({"614.1c", "701.20a"})
    void brassHeraldPutsCreaturesOfTheChosenTypeIntoHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Brass Herald")
                                .mana("{C}{C}{C}{C}{C}{C}")
                                .library(
                                        "Goblin Raider",
                                        "Grizzly Bears",
                                        "Goblin King",
                                        "Shock",
                                        "Raging Goblin",
                                        "Island"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Brass Herald");
        game.resolve(choosing("goblin"));
        assertThat(game.permanent("Brass Herald"))
                .hasPowerToughness(2, 2)
                .hasExactColors()
                .hasExactTypes("artifact", "creature", "golem");
        assertThat(game.stack()).containsExactly("ability of Brass Herald");
        game.resolve(ordering("Shock", "Grizzly Bears"));

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Goblin Raider", "Goblin King");
        assertThat(game.library(ALICE)).containsExactly("Raging Goblin", "Island", "Shock", "Grizzly Bears");
        assertThat(game.events()).contains("Shock is revealed", "Goblin King is revealed");
    }

    @CardTest("Brass Herald")
    @Rule({"611.3a", "614.12"})
    void brassHeraldPumpsTheChosenTypeWhileItStays(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Brass Herald")
                                .mana("{C}{C}{C}{C}{C}{C}")
                                .battlefield("Goblin Raider", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Raging Goblin", "Island").hand("Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Brass Herald");
        game.resolve(choosing("goblin"));
        assertThat(game.permanent("Goblin Raider")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Raging Goblin")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);

        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Brass Herald"));
        game.resolve();
        assertThat(game.permanent("Goblin Raider")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Raging Goblin")).hasPowerToughness(1, 1);
    }

    @CardTest("Brass Herald")
    @Rule("611.3a")
    void brassHeraldCanPumpItself(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Brass Herald").mana("{C}{C}{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Brass Herald");
        game.resolve(choosing("golem"));

        assertThat(game.permanent("Brass Herald")).hasPowerToughness(3, 3);
    }
}
