package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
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
import static be.imgn.mtg.engine.testing.Step.END_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** Creatures with other abilities that matter in combat. */
class CreaturesACombatTest {
    @CardTest("Okk")
    @Rule("508.1c")
    void okkOnlyAttacksWithACreatureWithGreaterPower(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Okk", "Okk", "Hill Giant", "Spined Wurm"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Okk")));
        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("2 Okk")));
        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Okk", "Hill Giant")));
        game.advanceTo(DECLARE_ATTACKERS, attacking("Okk", "Spined Wurm"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(11);
    }

    @CardTest("Okk")
    @Rule("509.1b")
    void okkOnlyBlocksWithACreatureWithGreaterPower(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Okk", "Hill Giant", "Spined Wurm"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Fugitive Wizard"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Fugitive Wizard"));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Okk", "Grizzly Bears")));
        game.assertIllegal(
                "block",
                () -> game.advanceTo(
                        DECLARE_BLOCKERS, blocking("Okk", "Grizzly Bears"), blocking("Hill Giant", "Fugitive Wizard")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Okk", "Grizzly Bears"), blocking("Spined Wurm", "Fugitive Wizard"));

        assertThat(game.permanent("Okk")).isBlocking();
        assertThat(game.permanent("Spined Wurm")).isBlocking();
    }

    @CardTest("Sea Monster")
    @Rule({"508.1b", "508.1c"})
    void seaMonsterOnlyAttacksAPlayerWithAnIsland(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sea Monster", "Island"))
                .player(BOB, p -> p.battlefield("Forest"))
                .player(CAROL, p -> p.battlefield("Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking(BOB, "Sea Monster")));
        game.advanceTo(DECLARE_ATTACKERS, attacking(CAROL, "Sea Monster"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(CAROL)).isEqualTo(14);
    }

    @CardTest("Sea Monster")
    @Rule("509.1a")
    void seaMonsterBlocksWithoutAnIsland(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sea Monster"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Sea Monster", "Grizzly Bears"));

        assertThat(game.permanent("Sea Monster")).isBlocking();
    }

    @CardTest("Lesser Gargadon")
    @Rule({"508.1m", "701.21a"})
    void lesserGargadonSacrificesALandWhenItAttacks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Lesser Gargadon", "Forest", "Mountain"))
                .player(BOB, p -> p.battlefield("Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Lesser Gargadon"));
        assertThat(game.stack()).containsExactly("ability of Lesser Gargadon");
        game.resolve(sacrificing("Forest"));

        assertThat(game.battlefield(ALICE)).containsExactly("Lesser Gargadon", "Mountain");
        assertThat(game.graveyard(ALICE)).containsExactly("Forest");
        assertThat(game.battlefield(BOB)).containsExactly("Plains");
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(14);
    }

    @CardTest("Lesser Gargadon")
    @Rule({"509.3a", "701.21a"})
    void lesserGargadonSacrificesALandWhenItBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Lesser Gargadon", "Forest", "Mountain"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Plains"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Lesser Gargadon", "Grizzly Bears"));
        game.resolve(sacrificing("Mountain"));

        assertThat(game.battlefield(ALICE)).containsExactly("Lesser Gargadon", "Forest");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Plains");
    }

    @CardTest("Lesser Gargadon")
    @Rule("508.1m")
    void lesserGargadonAttacksWithoutLands(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Lesser Gargadon"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Lesser Gargadon"));
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.battlefield(ALICE)).containsExactly("Lesser Gargadon");
        assertThat(game.life(BOB)).isEqualTo(14);
    }

    @CardTest("Elite Javelineer")
    @Rule({"509.3a", "603.3d"})
    void eliteJavelineerDamagesAnyAttackingCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Elite Javelineer"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Fugitive Wizard", "Horned Turtle"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant", "Fugitive Wizard"));
        game.assertIllegal(
                "cannot choose Horned Turtle for TARGETS",
                () -> game.advanceTo(
                        DECLARE_BLOCKERS, blocking("Elite Javelineer", "Hill Giant"), targeting("Horned Turtle")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Elite Javelineer", "Hill Giant"), targeting("Fugitive Wizard"));
        assertThat(game.stack()).containsExactly("ability of Elite Javelineer");
        game.resolve();

        assertThat(game.events()).contains("Elite Javelineer deals 1 damage to Fugitive Wizard");
        assertThat(game.graveyard(BOB)).containsExactly("Fugitive Wizard");
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
    }

    @CardTest("Elite Javelineer")
    @Rule("509.3a")
    void eliteJavelineerDoesNotTriggerWhenItIsBlocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Elite Javelineer"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Elite Javelineer"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Elite Javelineer"));

        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Deathgazer")
    @Rule({"509.3d", "603.7a", "511.2"})
    void deathgazerDestroysANonblackCreatureThatBlocksIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Deathgazer"))
                .player(BOB, p -> p.battlefield("Horned Turtle", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Deathgazer"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Deathgazer"));
        assertThat(game.stack()).containsExactly("ability of Deathgazer");
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.permanent("Horned Turtle")).hasDamage(2);

        game.advanceTo(END_OF_COMBAT);
        assertThat(game.stack()).hasSize(1);
        assertThat(game.battlefield(BOB)).containsExactly("Horned Turtle", "Grizzly Bears");
        game.resolve();

        assertThat(game.events()).contains("Horned Turtle is destroyed");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Deathgazer");
    }

    @CardTest("Deathgazer")
    @Rule({"509.3b", "603.7a", "113.7a"})
    void deathgazerDestroysTheNonblackCreatureThatItBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Deathgazer"))
                .player(BOB, p -> p.battlefield("Moss Monster"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Moss Monster"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Deathgazer", "Moss Monster"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.graveyard(ALICE)).containsExactly("Deathgazer");
        assertThat(game.battlefield(BOB)).containsExactly("Moss Monster");
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(BOB)).containsExactly("Moss Monster");
    }

    @CardTest("Deathgazer")
    @Rule("509.3d")
    void deathgazerDestroysOnlyTheNonblackOneOfItsBlockers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Deathgazer"))
                .player(BOB, p -> p.battlefield("Horned Turtle", "Bog Wraith"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Deathgazer"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Deathgazer"), blocking("Bog Wraith", "Deathgazer"));
        assertThat(game.stack()).containsExactly("ability of Deathgazer");
        game.advanceTo(COMBAT_DAMAGE, assigning("Deathgazer", to("Horned Turtle", 1), to("Bog Wraith", 1)));
        assertThat(game.graveyard(BOB)).isEmpty();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(BOB)).containsExactly("Horned Turtle");
        assertThat(game.battlefield(BOB)).containsExactly("Bog Wraith");
    }

    @CardTest("Deathgazer")
    @Rule({"509.3d", "603.3b"})
    void deathgazerDestroysBothOfItsNonblackBlockers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Deathgazer"))
                .player(BOB, p -> p.battlefield("Horned Turtle", "Moss Monster"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Deathgazer"));
        game.advanceTo(
                DECLARE_BLOCKERS,
                blocking("Horned Turtle", "Deathgazer"),
                blocking("Moss Monster", "Deathgazer"),
                ordering("Deathgazer: 1", "Deathgazer: 2"));
        assertThat(game.stack()).containsExactly("ability of Deathgazer", "ability of Deathgazer");
        game.advanceTo(
                END_OF_COMBAT,
                assigning("Deathgazer", to("Horned Turtle", 1), to("Moss Monster", 1)),
                ordering("Deathgazer: 1", "Deathgazer: 2"));
        game.resolveStack();

        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Horned Turtle", "Moss Monster");
    }

    @CardTest("Deathgazer")
    @Rule({"603.7c", "400.7"})
    void deathgazerDoesNotDestroyACreatureThatLeftAndReturned(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Deathgazer"))
                .player(
                        BOB,
                        p -> p.battlefield("Horned Turtle", "Elvish Piper", "Island", "Forest")
                                .hand("Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Deathgazer"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Deathgazer"));
        game.resolve();
        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Horned Turtle"));
        game.resolve();
        assertThat(game.hand(BOB)).containsExactly("Horned Turtle");
        game.pass();
        game.activate(BOB, "Elvish Piper", paying("Forest"));
        game.resolve(accepting(), choosing("Horned Turtle"));
        assertThat(game.permanent("Horned Turtle")).isNotInCombat();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.battlefield(BOB)).contains("Horned Turtle");
        assertThat(game.graveyard(BOB)).containsExactly("Unsummon");
        assertThat(game.events()).doesNotContain("Horned Turtle is destroyed");
    }

    @CardTest("Deathgazer")
    @Rule("509.3d")
    void deathgazerDoesNotDestroyBlackCreatures(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Deathgazer"))
                .player(BOB, p -> p.battlefield("Bog Wraith"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Deathgazer"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Bog Wraith", "Deathgazer"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.permanent("Bog Wraith")).hasDamage(2);
    }

    @CardTest("Deathgazer")
    @Rule("509.3d")
    void deathgazerDoesNothingUnblocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Deathgazer"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Deathgazer"));
        game.advanceTo(DECLARE_BLOCKERS);
        assertThat(game.stack()).isEmpty();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest(table = """
            Thorn Elemental | 13
            Rhox            | 15
            """)
    @Rule({"510.1b", "510.1c", "608.2d"})
    void assignsItsDamageAsThoughItWereNotBlocked(Scenario scenario, String card, int life) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("2 Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", card), blocking("Grizzly Bears", card));
        game.advanceTo(COMBAT_DAMAGE, accepting());

        assertThat(game.life(BOB)).isEqualTo(life);
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Grizzly Bears");
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.permanent(card)).hasDamage(4);
    }

    @CardTest({"Thorn Elemental", "Rhox"})
    @Rule("510.1c")
    void assignsItsDamageToItsBlocker(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", card));
        game.advanceTo(COMBAT_DAMAGE, declining());

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest(table = """
            Horned Troll | 1 Forest
            Rhox         | 3 Forest
            """)
    @Rule({"701.19a", "614.8"})
    void regeneratesInCombat(Scenario scenario, String card, String lands) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, lands))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.advanceTo(DECLARE_BLOCKERS, blocking(card, "Craw Wurm"));
        game.pass();
        game.activate(ALICE, card, paying(lands));
        game.resolve();
        assertThat(game.permanent(card)).isUntapped();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.permanent(card)).isTapped().hasDamage(0);
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.events()).contains("Craw Wurm deals 6 damage to " + card);
    }

    @CardTest({"Horned Troll", "Rhox"})
    @Rule("704.5g")
    void diesWithoutRegenerating(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "3 Forest"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.advanceTo(COMBAT_DAMAGE, blocking(card, "Craw Wurm"));

        assertThat(game.graveyard(ALICE)).containsExactly(card);
    }

    @CardTest("Horned Troll")
    @Rule("701.19a")
    void hornedTrollRegeneratesOnlyTheNextTime(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("2 Shock").battlefield("Horned Troll").mana("{G}{R}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Horned Troll");
        game.resolve();
        game.cast(ALICE, "Shock", targeting("Horned Troll"));
        game.resolve();
        assertThat(game.permanent("Horned Troll")).isTapped().hasDamage(0);
        game.cast(ALICE, "Shock", targeting("Horned Troll"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).contains("Horned Troll");
    }

    @CardTest("Horned Troll")
    @Rule({"701.19a", "514.2"})
    void hornedTrollRegeneratesOnlyThisTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Shock").battlefield("Horned Troll", "Forest", "Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Horned Troll", paying("Forest"));
        game.resolve();
        game.advanceTo(BOB, UPKEEP);
        game.pass();
        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Horned Troll"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).contains("Horned Troll");
    }

    @CardTest("Two-Headed Dragon")
    @Rule({"702.111b", "702.9b"})
    void twoHeadedDragonNeedsTwoFlyingBlockers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Two-Headed Dragon"))
                .player(BOB, p -> p.battlefield("Storm Crow", "Canopy Spider", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Two-Headed Dragon")).has("flying", "menace");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Two-Headed Dragon"));
        game.assertIllegal(
                "block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Storm Crow", "Two-Headed Dragon")));
        game.assertIllegal(
                "block",
                () -> game.advanceTo(
                        DECLARE_BLOCKERS,
                        blocking("Storm Crow", "Two-Headed Dragon"),
                        blocking("Grizzly Bears", "Two-Headed Dragon")));
        game.advanceTo(
                DECLARE_BLOCKERS,
                blocking("Storm Crow", "Two-Headed Dragon"),
                blocking("Canopy Spider", "Two-Headed Dragon"));

        assertThat(game.permanent("Storm Crow")).isBlocking();
        assertThat(game.permanent("Canopy Spider")).isBlocking();
    }

    @CardTest("Two-Headed Dragon")
    @Rule({"509.1b", "510.1d"})
    void twoHeadedDragonBlocksTwoCreatures(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Two-Headed Dragon"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Glory Seeker", "Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Glory Seeker", "Hill Giant"));
        game.assertIllegal(
                "block",
                () -> game.advanceTo(
                        DECLARE_BLOCKERS,
                        blocking("Two-Headed Dragon", "Grizzly Bears", "Glory Seeker", "Hill Giant")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Two-Headed Dragon", "Grizzly Bears", "Glory Seeker"));
        game.advanceTo(
                COMBAT_DAMAGE,
                assigning("Two-Headed Dragon", to("Grizzly Bears", 2), to("Glory Seeker", 2)),
                ordering("1", "2"));

        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Grizzly Bears", "Glory Seeker");
        assertThat(game.graveyard(ALICE)).containsExactly("Two-Headed Dragon");
    }

    @CardTest("Two-Headed Dragon")
    @Rule({"602.2b", "514.2"})
    void twoHeadedDragonGetsPowerUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Two-Headed Dragon").mana("{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Two-Headed Dragon");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent("Two-Headed Dragon")).hasPowerToughness(6, 4);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Two-Headed Dragon")).hasPowerToughness(4, 4);
    }

    @CardTest("Crossbow Infantry")
    @Rule({"602.2b", "601.2c", "508.8"})
    void crossbowInfantryDamagesAnAttacker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Crossbow Infantry"))
                .player(BOB, p -> p.battlefield("Fugitive Wizard", "Storm Crow"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Fugitive Wizard"));
        game.pass();
        game.assertIllegal(
                "cannot choose Storm Crow for TARGETS",
                () -> game.activate(ALICE, "Crossbow Infantry", targeting("Storm Crow")));
        game.activate(ALICE, "Crossbow Infantry", targeting("Fugitive Wizard"));
        assertThat(game.permanent("Crossbow Infantry")).isTapped();
        game.resolve();

        assertThat(game.events()).contains("Crossbow Infantry deals 1 damage to Fugitive Wizard");
        assertThat(game.graveyard(BOB)).containsExactly("Fugitive Wizard");
        // A creature was declared as an attacker, so rule 508.8 does not skip these steps.
        game.advanceTo(DECLARE_BLOCKERS);
        game.advanceTo(COMBAT_DAMAGE);
    }

    @CardTest("Crossbow Infantry")
    @Rule({"602.2b", "601.2c"})
    void crossbowInfantryDamagesABlocker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Crossbow Infantry", "Glory Seeker"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Storm Crow"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Glory Seeker"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Glory Seeker"));
        game.assertIllegal(
                "cannot choose Storm Crow for TARGETS",
                () -> game.activate(ALICE, "Crossbow Infantry", targeting("Storm Crow")));
        game.activate(ALICE, "Crossbow Infantry", targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasDamage(1);
        assertThat(game.permanent("Glory Seeker")).hasDamage(0);
    }

    @CardTest("Angelic Page")
    @Rule({"601.2c", "514.2"})
    void angelicPageStrengthensAnAttackerUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Angelic Page", "Grizzly Bears", "Glory Seeker"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.assertIllegal(
                "cannot choose Glory Seeker for TARGETS",
                () -> game.activate(ALICE, "Angelic Page", targeting("Glory Seeker")));
        game.activate(ALICE, "Angelic Page", targeting("Grizzly Bears"));
        assertThat(game.permanent("Angelic Page")).isTapped();
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Angelic Page")
    @Rule("601.2c")
    void angelicPageStrengthensABlocker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Angelic Page", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Glory Seeker"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Glory Seeker"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Glory Seeker"));
        game.pass();
        game.activate(ALICE, "Angelic Page", targeting("Grizzly Bears"));
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3).hasDamage(2);
        assertThat(game.graveyard(BOB)).containsExactly("Glory Seeker");
    }

    @CardTest("Sword Dancer")
    @Rule({"601.2c", "514.2"})
    void swordDancerWeakensOnlyAttackers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sword Dancer", "Hill Giant", "4 Plains"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Craw Wurm"));
        game.pass();
        game.assertIllegal(
                "cannot choose Hill Giant for TARGETS",
                () -> game.activate(ALICE, "Sword Dancer", paying("2 Plains"), targeting("Hill Giant")));
        game.assertIllegal(
                "cannot choose Grizzly Bears for TARGETS",
                () -> game.activate(ALICE, "Sword Dancer", paying("2 Plains"), targeting("Grizzly Bears")));
        game.activate(ALICE, "Sword Dancer", paying("2 Plains"), targeting("Craw Wurm"));
        game.activate(ALICE, "Sword Dancer", paying("2 Plains"), targeting("Craw Wurm"));
        assertThat(game.permanent("Sword Dancer")).isUntapped();
        game.resolveStack();
        assertThat(game.permanent("Craw Wurm")).hasPowerToughness(4, 4);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Craw Wurm")).hasPowerToughness(6, 4);
    }
}
