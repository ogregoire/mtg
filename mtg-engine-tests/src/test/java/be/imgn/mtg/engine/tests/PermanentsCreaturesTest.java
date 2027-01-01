package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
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
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

class PermanentsCreaturesTest {
    @CardTest("Glorious Anthem")
    @Rule({"613.4c", "611.3a"})
    void gloriousAnthemStrengthensYourCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Glorious Anthem", "Plains")
                                .hand("Savannah Lions", "Demystify")
                                .mana("{W}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);

        game.cast(ALICE, "Savannah Lions");
        game.resolve();
        assertThat(game.permanent("Savannah Lions")).hasPowerToughness(3, 2);

        game.cast(ALICE, "Demystify", paying("Plains"), targeting("Glorious Anthem"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Savannah Lions")).hasPowerToughness(2, 1);
    }

    @CardTest("Flying Carpet")
    @Rule("514.2")
    void flyingCarpetGivesFlyingUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Flying Carpet", "Hill Giant").mana("{C}{C}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Flying Carpet", targeting("Flying Carpet")));
        game.activate(ALICE, "Flying Carpet", targeting("Grizzly Bears"));
        assertThat(game.permanent("Flying Carpet")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).has("flying");
        assertThat(game.permanent("Hill Giant")).doesNotHave("flying");

        game.advanceTo(END);
        assertThat(game.permanent("Grizzly Bears")).has("flying");
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).doesNotHave("flying");
    }

    @CardTest("Rolling Stones")
    @Rule({"609.4", "702.3b"})
    void rollingStonesLetsAllWallsAttack(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rolling Stones", "Wall of Swords", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Carrion Wall"))
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        assertThat(game.permanent("Wall of Swords")).has("defender");
        game.advanceTo(COMBAT_DAMAGE, attacking("Wall of Swords"));
        assertThat(game.life(BOB)).isEqualTo(17);

        game.advanceTo(BOB, COMBAT_DAMAGE, attacking("Carrion Wall"));
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    @CardTest("Ensnaring Bridge")
    @Rule("508.1c")
    void ensnaringBridgeStopsCreaturesStrongerThanYourHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Ensnaring Bridge", "Hill Giant", "Grizzly Bears", "Forest")
                                .hand("Giant Growth", "Island"))
                .player(BOB, p -> p.hand("5 Swamp"))
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant")));
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));

        game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).isAttacking().hasPowerToughness(5, 5);
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(15);
    }

    @CardTest("Ensnaring Bridge")
    @Rule("109.5")
    void ensnaringBridgeStopsOpponentsToo(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Ensnaring Bridge").hand("Island"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Eager Cadet").hand("5 Swamp"))
                .startAt(BOB, BEGINNING_OF_COMBAT);

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears")));
        game.advanceTo(COMBAT_DAMAGE, attacking("Eager Cadet"));
        assertThat(game.life(ALICE)).isEqualTo(19);
    }

    @CardTest(table = """
            Distorting Lens | Grizzly Bears
            Distorting Lens | Rod of Ruin
            Distorting Lens | Forest
            """)
    @Rule({"105.3", "514.2"})
    void distortingLensChangesAColorUntilEndOfTurn(Scenario scenario, String card, String target) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield(target, "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, targeting(target));
        assertThat(game.permanent(card)).isTapped();
        game.resolve(choosing("blue"));
        assertThat(game.permanent(target)).hasExactColors("blue");
        assertThat(game.permanent("Hill Giant")).hasExactColors("red");

        game.advanceTo(BOB, UPKEEP);
        if ("Grizzly Bears".equals(target)) {
            assertThat(game.permanent(target)).hasExactColors("green");
        } else {
            assertThat(game.permanent(target)).hasExactColors();
        }
    }

    @CardTest("Shifting Sky")
    @Rule({"614.1c", "607.2d", "613.1e", "105.3"})
    void shiftingSkyColorsAllNonlandPermanents(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shifting Sky", "Demystify", "Savannah Lions")
                                .battlefield("Grizzly Bears", "2 Plains")
                                .mana("{U}{U}{U}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shifting Sky");
        game.resolve(choosing("black"));
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Shifting Sky")).hasExactColors("black");
        assertThat(game.permanent("Grizzly Bears")).hasExactColors("black");
        assertThat(game.permanent("Rod of Ruin")).hasExactColors("black");
        assertThat(game.permanent("Forest")).hasExactColors();

        game.cast(ALICE, "Savannah Lions", paying("Plains"));
        assertThat(game.onStack("Savannah Lions")).hasExactColors("white");
        game.resolve();
        assertThat(game.permanent("Savannah Lions")).hasExactColors("black");

        game.cast(ALICE, "Demystify", paying("Plains"), targeting("Shifting Sky"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasExactColors("green");
        assertThat(game.permanent("Rod of Ruin")).hasExactColors();
    }

    @CardTest("Grave Pact")
    @Rule({"101.4", "701.21a"})
    void gravePactMakesEachOtherPlayerSacrifice(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grave Pact", "Eager Cadet", "Grizzly Bears")
                                .hand("Shock")
                                .mana("{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Coral Eel", "Ivory Mask"))
                .player(CAROL, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Eager Cadet"));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Grave Pact");
        game.resolve(by(BOB, sacrificing("Coral Eel")));
        assertThat(game.graveyard(BOB)).containsExactly("Coral Eel");
        assertThat(game.graveyard(CAROL)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(ALICE)).containsExactly("Grave Pact", "Grizzly Bears");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Grave Pact")
    @Rule("603.6c")
    void gravePactIgnoresTheCreaturesOfOthersAndOtherZones(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grave Pact", "Eager Cadet")
                                .hand("Shock", "Unsummon")
                                .mana("{R}{U}"))
                .player(BOB, p -> p.battlefield("Coral Eel", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Coral Eel"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Coral Eel");
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Unsummon", targeting("Eager Cadet"));
        game.resolve();
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Grave Pact")
    @Rule({"603.2c", "603.3b", "704.5g"})
    void gravePactTriggersForEachCreatureThatDiesAtTheSameTime(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grave Pact", "2 Eager Cadet")
                                .hand("Tremor")
                                .mana("{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Craw Wurm", "Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Tremor");
        game.resolve(ordering("Eager Cadet", "Eager Cadet"), ordering("Grave Pact: 1", "Grave Pact: 2"));
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Eager Cadet", "Eager Cadet", "Tremor");
        assertThat(game.stack()).containsExactly("ability of Grave Pact", "ability of Grave Pact");

        game.resolve(by(BOB, sacrificing("Hill Giant")));
        assertThat(game.battlefield(BOB)).containsExactly("Craw Wurm", "Horned Turtle");
        game.resolve(by(BOB, sacrificing("Craw Wurm")));
        assertThat(game.battlefield(BOB)).containsExactly("Horned Turtle");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Hill Giant", "Craw Wurm");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Grave Pact")
    @Rule({"603.2", "603.3b"})
    void twoGravePactsEachTriggerForOneCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grave Pact#first", "Grave Pact#second", "Eager Cadet")
                                .hand("Shock")
                                .mana("{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Craw Wurm", "Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Eager Cadet"));
        game.resolve(ordering("#first", "#second"));
        assertThat(game.stack()).hasSize(2);

        game.resolve(by(BOB, sacrificing("Horned Turtle")));
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant", "Craw Wurm");
        game.resolve(by(BOB, sacrificing("Hill Giant")));
        assertThat(game.battlefield(BOB)).containsExactly("Craw Wurm");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Grave Pact")
    @Rule({"603.2", "603.3"})
    void gravePactsOfTwoPlayersAnswerEachOther(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grave Pact#alice", "Eager Cadet", "Grizzly Bears")
                                .hand("Shock")
                                .mana("{R}"))
                .player(BOB, p -> p.battlefield("Grave Pact#bob", "Hill Giant", "Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Eager Cadet"));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Grave Pact");
        game.resolve(by(BOB, sacrificing("Hill Giant")));
        assertThat(game.stack()).containsExactly("ability of Grave Pact");
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains("Grizzly Bears");
        assertThat(game.stack()).containsExactly("ability of Grave Pact");
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Hill Giant", "Craw Wurm");
        assertThat(game.stack()).containsExactly("ability of Grave Pact");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Grave Pact#alice");
        assertThat(game.battlefield(BOB)).containsExactly("Grave Pact#bob");
    }

    @CardTest("Death Pit Offering")
    @Rule({"603.6a", "701.21a", "613.4c"})
    void deathPitOfferingSacrificesYourCreaturesOnce(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Death Pit Offering", "Savannah Lions")
                                .battlefield("Grizzly Bears", "Drudge Skeletons", "Plains")
                                .mana("{B}{B}{B}{B}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Death Pit Offering");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Death Pit Offering");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 4);

        game.resolve(ordering("1", "2"));
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Drudge Skeletons");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);

        game.cast(ALICE, "Savannah Lions", paying("Plains"));
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Savannah Lions")).hasPowerToughness(4, 3);
    }

    @CardTest("Intruder Alarm")
    @Rule("502.3")
    void intruderAlarmKeepsCreaturesTapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Intruder Alarm").tapped("Eager Cadet"))
                .player(BOB, p -> p.tapped("Grizzly Bears", "Forest", "Rod of Ruin"))
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).isTapped();
        assertThat(game.permanent("Forest")).isUntapped();
        assertThat(game.permanent("Rod of Ruin")).isUntapped();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Eager Cadet")).isTapped();
    }

    @CardTest("Intruder Alarm")
    @Rule("603.6a")
    void intruderAlarmUntapsAllCreaturesWhenOneEnters(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Intruder Alarm")
                                .tapped("Eager Cadet", "Forest")
                                .hand("Savannah Lions", "Island")
                                .mana("{W}"))
                .player(BOB, p -> p.tapped("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Island");
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Savannah Lions");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Intruder Alarm");
        assertThat(game.permanent("Eager Cadet")).isTapped();
        game.resolve();
        assertThat(game.permanent("Eager Cadet")).isUntapped();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();
        assertThat(game.permanent("Forest")).isTapped();
    }

    @CardTest("Wrath of Marit Lage")
    @Rule({"603.6a", "502.3"})
    void wrathOfMaritLageTapsRedCreaturesAndKeepsThemTapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Wrath of Marit Lage")
                                .battlefield("Raging Goblin", "Eager Cadet")
                                .mana("{U}{U}{U}{U}{U}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Blood Moon").tapped("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrath of Marit Lage");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Wrath of Marit Lage");
        assertThat(game.permanent("Hill Giant")).isUntapped();
        game.resolve();
        assertThat(game.permanent("Hill Giant")).isTapped();
        assertThat(game.permanent("Raging Goblin")).isTapped();
        assertThat(game.permanent("Eager Cadet")).isUntapped();
        assertThat(game.permanent("Blood Moon")).isUntapped();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).isTapped();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Raging Goblin")).isTapped();
    }

    @CardTest("Cowardice")
    @Rule({"601.2c", "608.2b"})
    void cowardiceReturnsATargetedCreatureFirst(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Cowardice", "Rod of Ruin", "3 Island", "Eager Cadet")
                                .hand("Giant Growth")
                                .mana("{G}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Giant Growth", targeting("Eager Cadet"));
        assertThat(game.stack()).containsExactly("ability of Cowardice", "Giant Growth");
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Eager Cadet");
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Giant Growth");

        game.activate(ALICE, "Rod of Ruin", paying("3 Island"), targeting("Grizzly Bears"));
        assertThat(game.stack()).containsExactly("ability of Cowardice", "ability of Rod of Ruin");
        game.resolveStack();
        assertThat(game.hand(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    @CardTest("Cowardice")
    @Rule("109.2")
    void cowardiceIgnoresCreatureCardsAndCreatureSpells(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Cowardice").hand("Hill Giant").mana("{C}{C}{C}{R}"))
                .player(
                        BOB,
                        p -> p.hand("Raise Dead", "Remove Soul")
                                .graveyard("Grizzly Bears")
                                .battlefield("2 Island", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Hill Giant");
        game.pass();
        game.cast(BOB, "Remove Soul", paying("2 Island"), targeting("Hill Giant"));
        assertThat(game.stack()).containsExactly("Remove Soul", "Hill Giant");
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Hill Giant");

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Raise Dead", paying("Swamp"), targeting("Grizzly Bears"));
        assertThat(game.stack()).containsExactly("Raise Dead");
        game.resolve();
        assertThat(game.hand(BOB)).contains("Grizzly Bears");
    }

    @CardTest("Cowardice")
    @Rule("603.2")
    void cowardiceIgnoresOtherTargetsAndUntargetedEffects(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Cowardice", "Craw Wurm")
                                .hand("Shock", "Pyroclasm", "Shatter")
                                .mana("{R}{R}{R}{R}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shatter", targeting("Rod of Ruin"));
        assertThat(game.stack()).containsExactly("Shatter");
        game.resolve();
        game.cast(ALICE, "Pyroclasm");
        assertThat(game.stack()).containsExactly("Pyroclasm");
        game.resolve();
        assertThat(game.permanent("Craw Wurm")).hasDamage(2);
        game.cast(ALICE, "Shock", targeting(BOB));
        assertThat(game.stack()).containsExactly("Shock");
    }

    @CardTest("Coat of Arms")
    @Rule({"613.4c", "611.3a"})
    void coatOfArmsCountsCreaturesThatShareAType(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Coat of Arms", "Raging Goblin", "Goblin Raider", "Hill Giant")
                                .hand("Shatter")
                                .mana("{R}{R}"))
                .player(BOB, p -> p.battlefield("Mogg Sentry", "Balduvian Barbarians", "Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Raging Goblin")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Goblin Raider")).hasPowerToughness(4, 4);
        assertThat(game.permanent("Mogg Sentry")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Balduvian Barbarians")).hasPowerToughness(4, 3);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);

        game.cast(ALICE, "Shatter", targeting("Coat of Arms"));
        game.resolveStack();
        assertThat(game.permanent("Raging Goblin")).hasPowerToughness(1, 1);
    }

    /** Two creatures that share two types count each other once, and a creature counts those of either of its types. */
    @CardTest("Coat of Arms")
    @Rule({"205.3m", "613.4c"})
    void coatOfArmsCountsACreatureOnceHoweverManyTypesItShares(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(
                                "Coat of Arms", "Goblin Raider", "Mogg Sentry", "Raging Goblin", "Aven Fisher"))
                .player(BOB, p -> p.battlefield("Glory Seeker", "Crossbow Infantry", "Fugitive Wizard"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        // Goblin Warrior, Goblin Warrior and Goblin Berserker: each has two others, never three.
        assertThat(game.permanent("Goblin Raider")).hasPowerToughness(4, 4);
        assertThat(game.permanent("Mogg Sentry")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Raging Goblin")).hasPowerToughness(3, 3);
        // Human Soldier: the Human Soldier Archer once, the Human Wizard and the Bird Soldier.
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(5, 5);
        // Human Soldier Archer: the Human Soldier once, the Human Wizard and the Bird Soldier.
        assertThat(game.permanent("Crossbow Infantry")).hasPowerToughness(4, 4);
        // Human Wizard: the two other Humans, and not the Bird Soldier.
        assertThat(game.permanent("Fugitive Wizard")).hasPowerToughness(3, 3);
        // Bird Soldier: the two other Soldiers, and not the Human Wizard.
        assertThat(game.permanent("Aven Fisher")).hasPowerToughness(4, 4);
    }
}
