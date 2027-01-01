package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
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
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.Answer;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** Cards of Mirrodin with activated abilities: Spellbombs, Replicas, Towers, regeneration and others. */
class MirrodinActivatedBTest {
    // ---------------------------------------------------------------- printed values

    @CardTest(table = """
            Nim Replica         | {C}{C}{C}                | 3 | 1 | colorless | artifact creature zombie
            Nim Shambler        | {C}{C}{B}{B}             | 2 | 1 | black     | creature zombie
            Pewter Golem        | {C}{C}{C}{C}{C}          | 4 | 2 | colorless | artifact creature golem
            Slith Bloodletter   | {B}{B}                   | 1 | 1 | black     | creature slith
            Soldier Replica     | {C}{C}{C}                | 1 | 3 | colorless | artifact creature soldier
            Tel-Jilad Exile     | {C}{C}{C}{G}             | 2 | 3 | green     | creature troll warrior
            Titanium Golem      | {C}{C}{C}{C}{C}          | 3 | 3 | colorless | artifact creature golem
            Troll Ascetic       | {C}{G}{G}                | 3 | 2 | green     | creature troll shaman
            Trolls of Tel-Jilad | {C}{C}{C}{C}{C}{G}{G}    | 5 | 6 | green     | creature troll shaman
            Wall of Blood       | {C}{C}{B}                | 0 | 2 | black     | creature wall
            Wizard Replica      | {C}{C}{C}                | 1 | 3 | colorless | artifact creature wizard
            """)
    @Rule({"112.3", "601.2f"})
    void creatureHasItsPrintedCharacteristics(
            Scenario scenario, String card, String mana, int power, int toughness, String color, String types) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.permanent(card))
                .hasPowerToughness(power, toughness)
                .hasExactColors("colorless".equals(color) ? new String[0] : new String[] {color})
                .hasExactTypes(types.split(" "))
                .isControlledBy(ALICE)
                .isUntapped();
    }

    @CardTest(table = """
            Necrogen Spellbomb | {C}
            Pyrite Spellbomb   | {C}
            Sunbeam Spellbomb  | {C}
            Tanglebloom        | {C}
            Tower of Champions | {C}{C}{C}{C}
            Tower of Eons      | {C}{C}{C}{C}
            Tower of Fortunes  | {C}{C}{C}{C}
            Tower of Murmurs   | {C}{C}{C}{C}
            """)
    @Rule({"112.3", "601.2f"})
    void artifactHasItsPrintedCharacteristics(Scenario scenario, String card, String mana) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.permanent(card))
                .hasExactColors()
                .hasExactTypes("artifact")
                .isControlledBy(ALICE)
                .isUntapped();
    }

    @CardTest("Welding Jar")
    @Rule({"112.3", "601.2f"})
    void weldingJarCostsNoMana(Scenario scenario) {
        var game =
                scenario.player(ALICE, p -> p.hand("Welding Jar")).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Welding Jar");
        game.resolve();

        assertThat(game.permanent("Welding Jar"))
                .hasExactColors()
                .hasExactTypes("artifact")
                .isControlledBy(ALICE)
                .isUntapped();
    }

    // ---------------------------------------------------------------- Spellbombs

    @CardTest(table = """
            Necrogen Spellbomb
            Pyrite Spellbomb
            Sunbeam Spellbomb
            """)
    @Rule({"113.7a", "121.1", "602.1a", "701.21a"})
    void spellbombIsSacrificedToDrawACard(Scenario scenario, String card) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card)
                                .mana("{C}")
                                .library("Forest", "Island")
                                .hand("Swamp"))
                .player(BOB, p -> p.hand("Mountain").library("Hill Giant", "Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card + ": 2");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly(card);
        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.stack()).hasSize(1);
        assertThat(game.hand(ALICE)).containsExactly("Swamp");
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Swamp", "Forest");
        assertThat(game.library(ALICE)).containsExactly("Island");
        assertThat(game.hand(BOB)).containsExactly("Mountain");
        assertThat(game.library(BOB)).containsExactly("Hill Giant", "Craw Wurm");
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest(table = """
            Necrogen Spellbomb
            Pyrite Spellbomb
            Sunbeam Spellbomb
            """)
    @Rule({"118.3", "601.2h"})
    void spellbombNeedsManaToDrawACard(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).library("Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card + ": 2"));

        assertThat(game.battlefield(ALICE)).containsExactly(card);
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest(table = """
            Necrogen Spellbomb | {R}
            Pyrite Spellbomb   | {W}
            Sunbeam Spellbomb  | {B}
            """)
    @Rule({"118.3", "601.2h"})
    void spellbombNeedsManaOfItsColorForItsFirstAbility(Scenario scenario, String card, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana(mana))
                .player(BOB, p -> p.hand("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        Answer[] target = "Sunbeam Spellbomb".equals(card) ? new Answer[0] : new Answer[] {targeting(BOB)};

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card + ": 1", target));

        assertThat(game.battlefield(ALICE)).containsExactly(card);
        assertThat(game.mana(ALICE)).isEqualTo(mana);
    }

    @CardTest("Necrogen Spellbomb")
    @Rule({"701.9a", "701.9b", "701.21a"})
    void necrogenSpellbombMakesTheTargetPlayerDiscardACardOfTheirChoice(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Necrogen Spellbomb")
                                .mana("{B}")
                                .hand("Swamp")
                                .library("Forest"))
                .player(BOB, p -> p.hand("Mountain", "Shock", "Hill Giant"))
                .player(CAROL, p -> p.hand("Island", "Wind Drake"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Necrogen Spellbomb: 1", targeting(BOB));
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Necrogen Spellbomb");
        assertThat(game.hand(BOB)).hasSize(3);
        game.resolve(by(BOB, discarding("Shock")));

        assertThat(game.hand(BOB)).containsExactlyInAnyOrder("Mountain", "Hill Giant");
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
        assertThat(game.hand(CAROL)).containsExactlyInAnyOrder("Island", "Wind Drake");
        assertThat(game.graveyard(CAROL)).isEmpty();
        assertThat(game.hand(ALICE)).containsExactly("Swamp");
        assertThat(game.library(ALICE)).containsExactly("Forest");
    }

    @CardTest("Necrogen Spellbomb")
    @Rule({"115.1", "701.9a"})
    void necrogenSpellbombCanTargetItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Necrogen Spellbomb").mana("{B}").hand("Swamp", "Shock"))
                .player(BOB, p -> p.hand("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Necrogen Spellbomb: 1", targeting(ALICE));
        game.resolve(by(ALICE, discarding("Swamp")));

        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Necrogen Spellbomb", "Swamp");
        assertThat(game.hand(BOB)).containsExactly("Mountain");
    }

    @CardTest("Necrogen Spellbomb")
    @Rule({"117.1b", "701.9a"})
    void necrogenSpellbombDoesNothingToAPlayerWithoutCards(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Necrogen Spellbomb", "Swamp"))
                .player(BOB)
                .startAt(BOB, UPKEEP);

        game.pass();
        game.activate(ALICE, "Necrogen Spellbomb: 1", paying("Swamp"), targeting(BOB));
        game.resolve();

        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Necrogen Spellbomb");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Pyrite Spellbomb")
    @Rule({"113.7a", "120.3a"})
    void pyriteSpellbombDealsTwoDamageToAPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Pyrite Spellbomb").mana("{R}").library("Forest"))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Pyrite Spellbomb: 1", targeting(BOB));
        assertThat(game.graveyard(ALICE)).containsExactly("Pyrite Spellbomb");
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(CAROL)).isEqualTo(20);
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Pyrite Spellbomb")
    @Rule({"115.4", "120.3e", "704.5g"})
    void pyriteSpellbombDealsTwoDamageToACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Pyrite Spellbomb#first", "Pyrite Spellbomb#second", "2 Mountain"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant", "Rod of Ruin", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Rod of Ruin",
                () -> game.activate(ALICE, "#first: 1", paying("Mountain"), targeting("Rod of Ruin")));
        game.assertIllegal(
                "cannot choose Forest",
                () -> game.activate(ALICE, "#first: 1", paying("Mountain"), targeting("Forest")));
        game.activate(ALICE, "#first: 1", paying("Mountain"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasDamage(2);

        game.activate(ALICE, "#second: 1", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant", "Rod of Ruin", "Forest");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Sunbeam Spellbomb")
    @Rule({"117.1b", "119.3"})
    void sunbeamSpellbombGainsFiveLifeForItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Sunbeam Spellbomb", "Plains").library("Forest"))
                .player(BOB)
                .startAt(BOB, UPKEEP);

        game.pass();
        game.activate(ALICE, "Sunbeam Spellbomb: 1", paying("Plains"));
        assertThat(game.graveyard(ALICE)).containsExactly("Sunbeam Spellbomb");
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(25);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.hand(ALICE)).isEmpty();
    }

    // ---------------------------------------------------------------- Replicas

    @CardTest("Nim Replica")
    @Rule({"514.2", "611.2a", "613.4c", "701.21a"})
    void nimReplicaGivesMinusOneMinusOneUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Nim Replica", "Glory Seeker").mana("{C}{C}{B}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Rod of Ruin", () -> game.activate(ALICE, "Nim Replica", targeting("Rod of Ruin")));
        game.activate(ALICE, "Nim Replica", targeting("Hill Giant"));
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Nim Replica");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        game.resolve();

        assertThat(game.permanent("Hill Giant")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(2, 2);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
    }

    @CardTest("Nim Replica")
    @Rule({"118.3", "601.2h"})
    void nimReplicaNeedsBlackMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Nim Replica").mana("{C}{C}{G}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Nim Replica", targeting("Hill Giant")));

        assertThat(game.battlefield(ALICE)).containsExactly("Nim Replica");
    }

    @CardTest("Nim Replica")
    @Rule("704.5f")
    void nimReplicaKillsACreatureWithToughnessOne(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Nim Replica", "Eager Cadet").mana("{C}{C}{B}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nim Replica", targeting("Eager Cadet"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Nim Replica", "Eager Cadet");
        assertThat(game.battlefield(ALICE)).isEmpty();
    }

    @CardTest({"Nim Replica", "Slith Bloodletter"})
    @Rule({"701.19a", "704.5f"})
    void regenerationDoesNotSaveFromToughnessZero(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Nim Replica", "Slith Bloodletter", "3 Swamp")
                                .mana("{C}{B}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Slith Bloodletter");
        game.resolve();
        game.activate(ALICE, "Nim Replica", paying("3 Swamp"), targeting("Slith Bloodletter"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Nim Replica", "Slith Bloodletter");
    }

    @CardTest("Soldier Replica")
    @Rule({"120.3e", "506.4", "704.5g"})
    void soldierReplicaDealsThreeDamageToAnAttackingCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Soldier Replica", "2 Plains", "Glory Seeker"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.assertIllegal(
                "no legal targets",
                () -> game.activate(ALICE, "Soldier Replica", paying("2 Plains"), targeting("Hill Giant")));
        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.pass();
        game.assertIllegal(
                "cannot choose Grizzly Bears",
                () -> game.activate(ALICE, "Soldier Replica", paying("2 Plains"), targeting("Grizzly Bears")));
        game.assertIllegal(
                "cannot choose Glory Seeker",
                () -> game.activate(ALICE, "Soldier Replica", paying("2 Plains"), targeting("Glory Seeker")));
        game.activate(ALICE, "Soldier Replica", paying("2 Plains"), targeting("Hill Giant"));
        assertThat(game.graveyard(ALICE)).containsExactly("Soldier Replica");
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Soldier Replica")
    @Rule({"120.3e", "510.1c"})
    void soldierReplicaDealsThreeDamageToABlockingCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Soldier Replica", "2 Plains", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Grizzly Bears"));
        game.assertIllegal(
                "cannot choose Glory Seeker",
                () -> game.activate(ALICE, "Soldier Replica", paying("2 Plains"), targeting("Glory Seeker")));
        game.activate(ALICE, "Soldier Replica", paying("2 Plains"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears");
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Soldier Replica")
    @Rule({"113.7a", "510.1c", "701.21a"})
    void soldierReplicaSacrificedWhileBlockingLeavesTheAttackerBlocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Soldier Replica", "2 Plains"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Soldier Replica", "Craw Wurm"));
        game.pass();
        game.activate(ALICE, "Soldier Replica", paying("2 Plains"), targeting("Craw Wurm"));
        game.resolve();
        assertThat(game.permanent("Craw Wurm")).hasDamage(3).isAttacking();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.battlefield(BOB)).containsExactly("Craw Wurm");
        assertThat(game.graveyard(ALICE)).containsExactly("Soldier Replica");
    }

    @CardTest("Soldier Replica")
    @Rule({"118.3", "601.2h"})
    void soldierReplicaNeedsWhiteMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Soldier Replica", "2 Swamp"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.pass();
        game.assertIllegal(
                "cannot pay",
                () -> game.activate(ALICE, "Soldier Replica", paying("2 Swamp"), targeting("Hill Giant")));

        assertThat(game.battlefield(ALICE)).contains("Soldier Replica");
    }

    @CardTest("Wizard Replica")
    @Rule("702.9b")
    void wizardReplicaFlies(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Wizard Replica"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Wind Drake"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Wizard Replica")).has("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Wizard Replica"));
        game.assertIllegal(
                "block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Wizard Replica")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wind Drake", "Wizard Replica"));

        assertThat(game.permanent("Wind Drake")).isBlocking();
    }

    @CardTest("Wizard Replica")
    @Rule({"118.12a", "701.21a"})
    void wizardReplicaLetsTheControllerOfTheSpellPay(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Wizard Replica", "Island"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("2 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.activate(ALICE, "Wizard Replica", paying("Island"), targeting("Grizzly Bears"));
        assertThat(game.graveyard(ALICE)).containsExactly("Wizard Replica");
        game.resolve(by(BOB, accepting()), by(BOB, paying("2 Forest")));
        assertThat(game.stack()).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Forest")).isTapped();
        game.resolve();

        assertThat(game.battlefield(BOB)).contains("Grizzly Bears");
    }

    @CardTest("Wizard Replica")
    @Rule({"118.12a", "701.6a"})
    void wizardReplicaCountersIfTheControllerDoesNotPay(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Wizard Replica", "Island"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("2 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.activate(ALICE, "Wizard Replica", paying("Island"), targeting("Grizzly Bears"));
        game.resolve(by(BOB, declining()));

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Forest")).isUntapped();
    }

    @CardTest("Wizard Replica")
    @Rule({"118.3", "118.12a"})
    void wizardReplicaCountersIfTheControllerCannotPay(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Wizard Replica", "Island"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.activate(ALICE, "Wizard Replica", paying("Island"), targeting("Grizzly Bears"));
        game.assertIllegal("cannot pay", () -> game.resolve(by(BOB, accepting()), by(BOB, paying("Forest"))));
        assertThat(game.stack()).containsExactly("ability of Wizard Replica", "Grizzly Bears");
        assertThat(game.permanent("Forest")).isUntapped();
        game.resolve(by(BOB, declining()));

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Forest")).isUntapped();
    }

    @CardTest("Wizard Replica")
    @Rule({"118.12a", "602.1a"})
    void wizardReplicaAsksTheControllerOfTheSpellAmongThreePlayers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Wizard Replica", "Island"))
                .player(BOB, p -> p.battlefield("2 Mountain"))
                .player(CAROL, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("2 Forest"))
                .startAt(CAROL, PRECOMBAT_MAIN);

        game.cast(CAROL, "Grizzly Bears");
        game.pass();
        game.activate(ALICE, "Wizard Replica", paying("Island"), targeting("Grizzly Bears"));
        game.resolve(by(CAROL, accepting()), by(CAROL, paying("2 Forest")));

        assertThat(game.stack()).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Mountain")).isUntapped();
        assertThat(game.permanent("Forest")).isTapped();
    }

    @CardTest("Wizard Replica")
    @Rule({"115.2", "118.3"})
    void wizardReplicaTargetsOnlyASpellAndNeedsBlueMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Wizard Replica", "Island", "Swamp"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.assertIllegal(
                "cannot choose Hill Giant",
                () -> game.activate(ALICE, "Wizard Replica", paying("Island"), targeting("Hill Giant")));
        game.assertIllegal(
                "cannot pay",
                () -> game.activate(ALICE, "Wizard Replica", paying("Swamp"), targeting("Grizzly Bears")));

        assertThat(game.battlefield(ALICE)).contains("Wizard Replica");
        assertThat(game.stack()).containsExactly("Grizzly Bears");
    }

    // ---------------------------------------------------------------- regeneration

    @CardTest(table = """
            Pewter Golem      | {C}{B}
            Slith Bloodletter | {C}{B}
            Tel-Jilad Exile   | {C}{G}
            Troll Ascetic     | {C}{G}
            """)
    @Rule({"614.8", "701.19a", "704.5g"})
    void regenerationReplacesOneDestruction(Scenario scenario, String card, String mana) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(card, "2 Mountain").mana(mana).hand("2 Lightning Bolt"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card);
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent(card)).isUntapped();

        game.cast(ALICE, "Lightning Bolt", paying("Mountain"), targeting(card));
        game.resolve();
        assertThat(game.permanent(card)).isTapped().hasDamage(0);

        game.cast(ALICE, "Lightning Bolt", paying("Mountain"), targeting(card));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains(card);
    }

    @CardTest(table = """
            Pewter Golem      | {G}{B}
            Slith Bloodletter | {C}{B}
            Tel-Jilad Exile   | {B}{G}
            Troll Ascetic     | {C}{G}
            """)
    @Rule({"514.2", "701.19a"})
    void regenerationShieldLastsUntilEndOfTurn(Scenario scenario, String card, String mana) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(card, "Mountain").mana(mana).hand("Lightning Bolt"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card);
        game.resolve();
        game.advanceTo(BOB, UPKEEP);
        game.pass();
        game.cast(ALICE, "Lightning Bolt", paying("Mountain"), targeting(card));
        game.resolve();

        assertThat(game.graveyard(ALICE)).contains(card);
        assertThat(game.battlefield(ALICE)).containsExactly("Mountain");
    }

    @CardTest(table = """
            Pewter Golem      | {C}{B}
            Slith Bloodletter | {C}{B}
            Tel-Jilad Exile   | {C}{G}
            Troll Ascetic     | {C}{G}
            """)
    @Rule({"608.2c", "701.19c"})
    void regenerationShieldIsNotAppliedWhenTheCreatureCannotBeRegenerated(Scenario scenario, String card, String mana) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(card, "4 Plains").mana(mana).hand("Wrath of God"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card);
        game.resolve();
        game.cast(ALICE, "Wrath of God", paying("4 Plains"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder(card, "Wrath of God");
    }

    @CardTest(table = """
            Pewter Golem      | {G}{C}
            Slith Bloodletter | {G}{C}
            Tel-Jilad Exile   | {B}{C}
            Troll Ascetic     | {B}{C}
            Pewter Golem      | {B}
            Tel-Jilad Exile   | {G}
            """)
    @Rule({"118.3", "601.2h"})
    void regenerationNeedsItsMana(Scenario scenario, String card, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card));

        assertThat(game.mana(ALICE)).isEqualTo(mana);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Tel-Jilad Exile")
    @Rule({"614.8", "616.1", "701.19a"})
    void telJiladExileWithTwoShieldsSurvivesTwoDestructions(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Tel-Jilad Exile", "4 Forest", "3 Mountain")
                                .hand("3 Lightning Bolt"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Tel-Jilad Exile", paying("2 Forest"));
        game.activate(ALICE, "Tel-Jilad Exile", paying("2 Forest"));
        game.resolveStack();

        game.cast(ALICE, "Lightning Bolt", paying("Mountain"), targeting("Tel-Jilad Exile"));
        game.resolve(choosing("1"));
        assertThat(game.permanent("Tel-Jilad Exile")).isTapped().hasDamage(0);
        game.cast(ALICE, "Lightning Bolt", paying("Mountain"), targeting("Tel-Jilad Exile"));
        game.resolve();
        assertThat(game.permanent("Tel-Jilad Exile")).isTapped().hasDamage(0);
        game.cast(ALICE, "Lightning Bolt", paying("Mountain"), targeting("Tel-Jilad Exile"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).contains("Tel-Jilad Exile");
    }

    @CardTest("Pewter Golem")
    @Rule({"506.4", "510.1c", "701.19a"})
    void pewterGolemRegeneratedWhileBlockingLeavesCombat(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Pewter Golem", "2 Swamp"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Mountain").hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Pewter Golem", "Hill Giant"));
        game.pass();
        game.activate(ALICE, "Pewter Golem", paying("2 Swamp"));
        game.resolve();
        assertThat(game.permanent("Pewter Golem")).isUntapped().isBlocking();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Pewter Golem"));
        game.resolve();
        assertThat(game.permanent("Pewter Golem")).isTapped().hasDamage(0).isNotInCombat();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.permanent("Pewter Golem")).hasDamage(0);
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Slith Bloodletter

    @CardTest("Slith Bloodletter")
    @Rule({"122.1a", "510.2", "603.2"})
    void slithBloodletterGrowsEachTimeItDealsCombatDamageToAPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Slith Bloodletter", "Glory Seeker"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Slith Bloodletter", "Glory Seeker"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.permanent("Slith Bloodletter")).hasCounters(1, "+1/+1").hasPowerToughness(2, 2);
        assertThat(game.permanent("Glory Seeker")).hasCounters(0, "+1/+1").hasPowerToughness(2, 2);

        game.advanceTo(ALICE, DECLARE_ATTACKERS, attacking("Slith Bloodletter"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.permanent("Slith Bloodletter")).hasCounters(2, "+1/+1").hasPowerToughness(3, 3);
    }

    @CardTest("Slith Bloodletter")
    @Rule({"506.4", "603.2", "701.19a"})
    void slithBloodletterDoesNotGrowFromDamageToACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Slith Bloodletter", "2 Swamp"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Slith Bloodletter"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Slith Bloodletter"));
        game.activate(ALICE, "Slith Bloodletter", paying("2 Swamp"));
        game.resolve();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.permanent("Slith Bloodletter"))
                .hasCounters(0, "+1/+1")
                .hasPowerToughness(1, 1)
                .isTapped()
                .hasDamage(0);
        assertThat(game.permanent("Hill Giant")).hasDamage(1);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Slith Bloodletter")
    @Rule({"510.1c", "603.2"})
    void slithBloodletterDoesNotGrowWhenItBlocks(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Slith Bloodletter").counters("Slith Bloodletter", 1, "+1/+1"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Eager Cadet"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Slith Bloodletter", "Eager Cadet"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.permanent("Slith Bloodletter"))
                .hasCounters(1, "+1/+1")
                .hasPowerToughness(2, 2)
                .hasDamage(1);
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Troll Ascetic

    @CardTest("Troll Ascetic")
    @Rule({"702.11b", "601.2c"})
    void trollAsceticCannotBeTheTargetOfOpponents(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Troll Ascetic", "Forest").hand("Giant Growth"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "4 Mountain").hand("Shock"))
                .player(CAROL, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Troll Ascetic")).has("hexproof");

        game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Troll Ascetic"));
        game.resolve();
        assertThat(game.permanent("Troll Ascetic")).hasPowerToughness(6, 5);

        game.pass();
        game.assertIllegal(
                "cannot choose Troll Ascetic",
                () -> game.cast(BOB, "Shock", paying("Mountain"), targeting("Troll Ascetic")));
        game.assertIllegal(
                "cannot choose Troll Ascetic",
                () -> game.activate(BOB, "Rod of Ruin", paying("3 Mountain"), targeting("Troll Ascetic")));
        game.pass();
        game.assertIllegal(
                "cannot choose Troll Ascetic",
                () -> game.cast(CAROL, "Shock", paying("Mountain"), targeting("Troll Ascetic")));

        assertThat(game.permanent("Troll Ascetic")).hasDamage(0);
    }

    @CardTest("Troll Ascetic")
    @Rule({"115.1", "702.11b"})
    void trollAsceticIsStillAffectedByWhatDoesNotTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Troll Ascetic"))
                .player(BOB, p -> p.battlefield("2 Mountain").hand("Pyroclasm"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Pyroclasm", paying("2 Mountain"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Troll Ascetic");
    }

    @CardTest("Troll Ascetic")
    @Rule({"702.11b", "701.19a"})
    void trollAsceticRegeneratesInResponseToWhatDoesNotTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Troll Ascetic", "2 Forest"))
                .player(BOB, p -> p.battlefield("2 Mountain").hand("Pyroclasm"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Pyroclasm", paying("2 Mountain"));
        game.pass();
        game.activate(ALICE, "Troll Ascetic", paying("2 Forest"));
        game.resolveStack();

        assertThat(game.permanent("Troll Ascetic")).isTapped().hasDamage(0).isControlledBy(ALICE);
    }

    // ---------------------------------------------------------------- Trolls of Tel-Jilad

    @CardTest("Trolls of Tel-Jilad")
    @Rule({"601.2c", "701.19a"})
    void trollsOfTelJiladRegenerateOnlyTheTargetGreenCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Trolls of Tel-Jilad", "Grizzly Bears", "Glory Seeker", "Ornithopter")
                                .mana("{C}{G}"))
                .player(
                        BOB,
                        p -> p.battlefield("Eastern Paladin#first", "Eastern Paladin#second", "4 Swamp", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Glory Seeker",
                () -> game.activate(ALICE, "Trolls of Tel-Jilad", targeting("Glory Seeker")));
        game.assertIllegal(
                "cannot choose Hill Giant", () -> game.activate(ALICE, "Trolls of Tel-Jilad", targeting("Hill Giant")));
        game.assertIllegal(
                "cannot choose Ornithopter",
                () -> game.activate(ALICE, "Trolls of Tel-Jilad", targeting("Ornithopter")));
        game.activate(ALICE, "Trolls of Tel-Jilad", targeting("Grizzly Bears"));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent("Trolls of Tel-Jilad")).isUntapped();

        game.pass();
        game.activate(BOB, "#first", paying("2 Swamp"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).isTapped().isControlledBy(ALICE);

        game.pass();
        game.activate(BOB, "#second", paying("2 Swamp"), targeting("Trolls of Tel-Jilad"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Trolls of Tel-Jilad");
        assertThat(game.battlefield(ALICE)).containsExactly("Grizzly Bears", "Glory Seeker", "Ornithopter");
    }

    @CardTest("Trolls of Tel-Jilad")
    @Rule({"601.2c", "701.19a"})
    void trollsOfTelJiladCanRegenerateThemselves(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Trolls of Tel-Jilad", "2 Forest"))
                .player(BOB, p -> p.battlefield("Eastern Paladin", "2 Swamp"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.activate(BOB, "Eastern Paladin", paying("2 Swamp"), targeting("Trolls of Tel-Jilad"));
        game.pass();
        game.activate(ALICE, "Trolls of Tel-Jilad", paying("2 Forest"), targeting("Trolls of Tel-Jilad"));
        game.resolveStack();

        assertThat(game.permanent("Trolls of Tel-Jilad")).isTapped().isControlledBy(ALICE);
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    @CardTest("Trolls of Tel-Jilad")
    @Rule({"115.1", "701.19a"})
    void trollsOfTelJiladCanRegenerateACreatureOfAnotherPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Trolls of Tel-Jilad", "2 Forest", "Mountain")
                                .hand("Lightning Bolt"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Trolls of Tel-Jilad", paying("2 Forest"), targeting("Grizzly Bears"));
        game.resolve();
        game.cast(ALICE, "Lightning Bolt", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).isTapped().hasDamage(0).isControlledBy(BOB);
        assertThat(game.graveyard(BOB)).isEmpty();
    }

    @CardTest({"Trolls of Tel-Jilad", "Troll Ascetic"})
    @Rule({"601.2c", "702.11b"})
    void trollsOfTelJiladCannotTargetTheTrollAsceticOfAnOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Trolls of Tel-Jilad", "Troll Ascetic#mine", "4 Forest"))
                .player(BOB, p -> p.battlefield("Troll Ascetic#theirs"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose",
                () -> game.activate(ALICE, "Trolls of Tel-Jilad", paying("2 Forest"), targeting("#theirs")));
        game.activate(ALICE, "Trolls of Tel-Jilad", paying("2 Forest"), targeting("#mine"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("#theirs")).isControlledBy(BOB);
    }

    @CardTest("Trolls of Tel-Jilad")
    @Rule({"118.3", "601.2h"})
    void trollsOfTelJiladNeedGreenMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Trolls of Tel-Jilad").mana("{C}{B}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot pay", () -> game.activate(ALICE, "Trolls of Tel-Jilad", targeting("Trolls of Tel-Jilad")));

        assertThat(game.stack()).isEmpty();
    }

    // ---------------------------------------------------------------- Nim Shambler

    @CardTest("Nim Shambler")
    @Rule({"611.3a", "613.4c"})
    void nimShamblerGetsPowerForEachArtifactItsControllerControls(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Nim Shambler", "Rod of Ruin", "Ornithopter", "Grizzly Bears", "Swamp"))
                .player(BOB, p -> p.battlefield("Spellbook", "Yotian Soldier"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Nim Shambler")).hasPowerToughness(4, 1);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Ornithopter")).hasPowerToughness(0, 2);

        game.activate(ALICE, "Nim Shambler", sacrificing("Ornithopter"));
        assertThat(game.permanent("Nim Shambler")).hasPowerToughness(3, 1);
        game.resolve();

        assertThat(game.permanent("Nim Shambler")).hasPowerToughness(3, 1);
        assertThat(game.graveyard(ALICE)).containsExactly("Ornithopter");
    }

    @CardTest("Nim Shambler")
    @Rule({"601.2h", "701.19a", "701.21a"})
    void nimShamblerRegeneratesForTheSacrificeOfACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Nim Shambler", "Grizzly Bears", "Rod of Ruin", "2 Mountain")
                                .hand("2 Shock"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Rod of Ruin", () -> game.activate(ALICE, "Nim Shambler", sacrificing("Rod of Ruin")));
        game.assertIllegal(
                "cannot choose Hill Giant", () -> game.activate(ALICE, "Nim Shambler", sacrificing("Hill Giant")));
        game.activate(ALICE, "Nim Shambler", sacrificing("Grizzly Bears"));
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        game.resolve();
        assertThat(game.permanent("Nim Shambler")).isUntapped();

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Nim Shambler"));
        game.resolve();
        assertThat(game.permanent("Nim Shambler")).isTapped().hasDamage(0).hasPowerToughness(3, 1);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Nim Shambler"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains("Nim Shambler");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    @CardTest("Nim Shambler")
    @Rule({"701.19a", "701.21a"})
    void nimShamblerCanBeSacrificedToItsOwnAbilityDespiteAShield(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Nim Shambler", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nim Shambler", sacrificing("Grizzly Bears"));
        game.resolve();
        game.activate(ALICE, "Nim Shambler", sacrificing("Nim Shambler"));
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Nim Shambler");
        game.resolve();

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.stack()).isEmpty();
    }

    // ---------------------------------------------------------------- Wall of Blood

    @CardTest("Wall of Blood")
    @Rule({"119.4", "514.2", "602.1a", "611.2a"})
    void wallOfBloodGetsPlusOnePlusOneForEachLifePaid(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Wall of Blood", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Wall of Blood");
        game.activate(ALICE, "Wall of Blood");
        game.activate(ALICE, "Wall of Blood");
        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.permanent("Wall of Blood")).hasPowerToughness(0, 2).isUntapped();
        game.resolve();
        assertThat(game.permanent("Wall of Blood")).hasPowerToughness(1, 3);
        game.resolveStack();
        assertThat(game.permanent("Wall of Blood")).hasPowerToughness(3, 5);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.life(BOB)).isEqualTo(20);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Wall of Blood")).hasPowerToughness(0, 2);
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    @CardTest("Wall of Blood")
    @Rule("702.3b")
    void wallOfBloodCannotAttackButBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Wall of Blood", "Glory Seeker"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Wall of Blood")).has("defender");

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Wall of Blood")));
        game.assertIllegal(
                "attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Wall of Blood", "Glory Seeker")));
        game.advanceTo(BOB, UPKEEP);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Blood", "Grizzly Bears"));
        game.pass();
        game.activate(ALICE, "Wall of Blood");
        game.activate(ALICE, "Wall of Blood");
        game.resolveStack();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Wall of Blood")).hasDamage(2).hasPowerToughness(2, 4);
        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Wall of Blood")
    @Rule({"104.3b", "119.4", "704.5a"})
    void wallOfBloodLetsItsControllerPayTheirLastLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Wall of Blood").life(1))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Wall of Blood");

        assertThat(game.winner()).contains(BOB);
    }

    // ---------------------------------------------------------------- Welding Jar

    @CardTest("Welding Jar")
    @Rule({"614.8", "701.19a", "701.21a"})
    void weldingJarRegeneratesTheTargetArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Welding Jar", "Rod of Ruin", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("2 Mountain").hand("Shatter"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Rod of Ruin"));
        game.pass();
        game.assertIllegal(
                "cannot choose Grizzly Bears", () -> game.activate(ALICE, "Welding Jar", targeting("Grizzly Bears")));
        game.activate(ALICE, "Welding Jar", targeting("Rod of Ruin"));
        assertThat(game.graveyard(ALICE)).containsExactly("Welding Jar");
        game.resolve();
        assertThat(game.permanent("Rod of Ruin")).isUntapped();
        game.resolve();

        assertThat(game.permanent("Rod of Ruin")).isTapped().isControlledBy(ALICE);
        assertThat(game.graveyard(ALICE)).containsExactly("Welding Jar");
        assertThat(game.graveyard(BOB)).containsExactly("Shatter");
    }

    @CardTest("Welding Jar")
    @Rule({"701.19a", "704.5g"})
    void weldingJarRegeneratesAnArtifactCreatureOfAnotherPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Welding Jar", "2 Mountain").hand("2 Shock"))
                .player(BOB, p -> p.battlefield("Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Welding Jar", targeting("Ornithopter"));
        game.resolve();
        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Ornithopter"));
        game.resolve();
        assertThat(game.permanent("Ornithopter")).isTapped().hasDamage(0).isControlledBy(BOB);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Ornithopter"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Ornithopter");
    }

    @CardTest("Welding Jar")
    @Rule({"514.2", "701.19a"})
    void weldingJarShieldLastsUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Welding Jar", "Rod of Ruin"))
                .player(BOB, p -> p.battlefield("2 Mountain").hand("Shatter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Welding Jar", targeting("Rod of Ruin"));
        game.resolve();
        game.advanceTo(BOB, UPKEEP);
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Welding Jar", "Rod of Ruin");
    }

    // ---------------------------------------------------------------- Titanium Golem

    @CardTest("Titanium Golem")
    @Rule({"510.4", "514.2", "611.2a", "702.7b"})
    void titaniumGolemGainsFirstStrikeUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Titanium Golem", "2 Plains", "Glory Seeker"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Titanium Golem")).doesNotHave("first strike");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Titanium Golem"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Titanium Golem"));
        game.activate(ALICE, "Titanium Golem", paying("2 Plains"));
        assertThat(game.permanent("Titanium Golem")).doesNotHave("first strike");
        game.resolve();
        assertThat(game.permanent("Titanium Golem")).has("first strike");
        assertThat(game.permanent("Glory Seeker")).doesNotHave("first strike");
        assertThat(game.permanent("Hill Giant")).doesNotHave("first strike");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.permanent("Titanium Golem")).hasDamage(0).has("first strike");

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Titanium Golem")).doesNotHave("first strike");
    }

    @CardTest("Titanium Golem")
    @Rule("510.2")
    void titaniumGolemWithoutFirstStrikeDealsDamageAtTheSameTime(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Titanium Golem", "2 Plains"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Titanium Golem"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Titanium Golem"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.graveyard(ALICE)).containsExactly("Titanium Golem");
    }

    @CardTest("Titanium Golem")
    @Rule({"118.3", "601.2h"})
    void titaniumGolemNeedsWhiteMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Titanium Golem").mana("{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Titanium Golem"));

        assertThat(game.permanent("Titanium Golem")).doesNotHave("first strike");
    }

    // ---------------------------------------------------------------- Tanglebloom

    @CardTest("Tanglebloom")
    @Rule({"119.3", "302.6", "602.5a"})
    void tanglebloomGainsOneLifeTheTurnItEnters(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Tanglebloom").battlefield("3 Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Tanglebloom", paying("Forest"));
        game.resolve();
        game.activate(ALICE, "Tanglebloom", paying("Forest"));
        assertThat(game.permanent("Tanglebloom")).isTapped();
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(21);
        assertThat(game.life(BOB)).isEqualTo(20);
        game.assertIllegal("already tapped", () -> game.activate(ALICE, "Tanglebloom", paying("Forest")));

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, "Tanglebloom", paying("Forest"));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(22);
    }

    @CardTest("Tanglebloom")
    @Rule({"118.3", "601.2h"})
    void tanglebloomNeedsOneMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Tanglebloom"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Tanglebloom"));

        assertThat(game.permanent("Tanglebloom")).isUntapped();
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Towers

    @CardTest(table = """
            Tower of Champions | Grizzly Bears
            Tower of Eons      | -
            Tower of Fortunes  | -
            Tower of Murmurs   | Bob
            """)
    @Rule({"118.3", "601.2h", "602.1a"})
    void towerCostsEightManaAndTaps(Scenario scenario, String card, String target) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Grizzly Bears", "16 Forest"))
                .player(BOB, p -> p.library("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        Answer[] seven = "-".equals(target)
                ? new Answer[] {paying("7 Forest")}
                : new Answer[] {paying("7 Forest"), targeting(target)};
        Answer[] eight = "-".equals(target)
                ? new Answer[] {paying("8 Forest")}
                : new Answer[] {paying("8 Forest"), targeting(target)};

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card, seven));
        assertThat(game.permanent(card)).isUntapped();
        game.activate(ALICE, card, eight);
        assertThat(game.permanent(card)).isTapped();
        assertThat(game.stack()).hasSize(1);
        game.resolve();

        game.assertIllegal("already tapped", () -> game.activate(ALICE, card, eight));
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Tower of Champions")
    @Rule({"514.2", "611.2a", "613.4c"})
    void towerOfChampionsGivesPlusSixPlusSixUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Tower of Champions", "Grizzly Bears", "Rod of Ruin")
                                .mana("{C}{C}{C}{C}{C}{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Rod of Ruin",
                () -> game.activate(ALICE, "Tower of Champions", targeting("Rod of Ruin")));
        game.assertIllegal("cannot choose Bob", () -> game.activate(ALICE, "Tower of Champions", targeting(BOB)));
        game.activate(ALICE, "Tower of Champions", targeting("Hill Giant"));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.permanent("Hill Giant")).hasPowerToughness(9, 9);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
    }

    @CardTest("Tower of Eons")
    @Rule("119.3")
    void towerOfEonsGainsTenLifeForItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Tower of Eons").mana("{C}{C}{C}{C}{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Tower of Eons");
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(30);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Tower of Fortunes")
    @Rule({"121.1", "121.2"})
    void towerOfFortunesDrawsFourCards(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Tower of Fortunes")
                                .mana("{C}{C}{C}{C}{C}{C}{C}{C}")
                                .library("Forest", "Island", "Swamp", "Mountain", "Plains"))
                .player(BOB, p -> p.library("Hill Giant", "Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Tower of Fortunes");
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Forest", "Island", "Swamp", "Mountain");
        assertThat(game.library(ALICE)).containsExactly("Plains");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.library(BOB)).containsExactly("Hill Giant", "Craw Wurm");
    }

    @CardTest("Tower of Fortunes")
    @Rule({"104.3c", "704.5b"})
    void towerOfFortunesLosesTheGameWithFewerThanFourCards(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Tower of Fortunes")
                                .mana("{C}{C}{C}{C}{C}{C}{C}{C}")
                                .library("Forest", "Island", "Swamp"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Tower of Fortunes");
        assertThat(game.winner()).isEmpty();
        game.resolve();

        assertThat(game.events()).contains("Swamp moves from library to hand");
        assertThat(game.winner()).contains(BOB);
    }

    @CardTest("Tower of Murmurs")
    @Rule({"115.1", "404.3", "701.17a"})
    void towerOfMurmursMillsEightCardsOfTheTargetPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Tower of Murmurs").mana("{C}{C}{C}{C}{C}{C}{C}{C}"))
                .player(
                        BOB,
                        p -> p.library(
                                "Forest",
                                "Island",
                                "Swamp",
                                "Mountain",
                                "Hill Giant",
                                "Craw Wurm",
                                "Shock",
                                "Grizzly Bears",
                                "Wind Drake",
                                "Plains"))
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Tower of Murmurs", targeting(BOB));
        assertThat(game.graveyard(BOB)).isEmpty();
        game.resolve(by(
                BOB,
                ordering(
                        "Forest", "Island", "Swamp", "Mountain", "Hill Giant", "Craw Wurm", "Shock", "Grizzly Bears")));

        assertThat(game.graveyard(BOB))
                .containsExactlyInAnyOrder(
                        "Forest", "Island", "Swamp", "Mountain", "Hill Giant", "Craw Wurm", "Shock", "Grizzly Bears");
        assertThat(game.library(BOB)).containsExactly("Wind Drake", "Plains");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.library(ALICE)).hasSize(20);
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.library(CAROL)).hasSize(20);
        assertThat(game.graveyard(CAROL)).isEmpty();
    }

    @CardTest("Tower of Murmurs")
    @Rule({"115.1", "701.17b"})
    void towerOfMurmursMillsItsControllerAsMuchAsPossible(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Tower of Murmurs")
                                .mana("{C}{C}{C}{C}{C}{C}{C}{C}")
                                .library("Forest", "Island", "Swamp"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Tower of Murmurs", targeting(ALICE));
        game.resolve(ordering("Forest", "Island", "Swamp"));

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Forest", "Island", "Swamp");
        assertThat(game.library(ALICE)).isEmpty();
        assertThat(game.library(BOB)).hasSize(20);
        assertThat(game.winner()).isEmpty();
    }
}
