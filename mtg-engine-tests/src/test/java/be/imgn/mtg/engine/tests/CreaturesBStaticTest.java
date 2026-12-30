package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.spending;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.DRAW;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** Creatures with static abilities, and with a power and toughness that depend on the game. */
class CreaturesBStaticTest {
    @CardTest("Gaea's Herald")
    @Rule({"101.2", "701.6a"})
    void gaeasHeraldProtectsCreatureSpellsOfEverybody(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Gaea's Herald").hand("Remove Soul").mana("{C}{U}"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{C}{G}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.cast(ALICE, "Remove Soul", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Remove Soul");
        assertThat(game.stack()).containsExactly("Grizzly Bears");
        game.resolve();

        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest("Gaea's Herald")
    @Rule("101.2")
    void gaeasHeraldDoesNotProtectOtherSpells(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Gaea's Herald").hand("Shock").mana("{R}"))
                .player(BOB, p -> p.hand("Flash Counter").mana("{C}{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting(BOB));
        game.pass();
        game.cast(BOB, "Flash Counter", targeting("Shock"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Shock");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Gaea's Herald")
    @Rule({"113.6", "701.6a"})
    void gaeasHeraldItselfCanBeCountered(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Gaea's Herald").mana("{C}{G}"))
                .player(BOB, p -> p.hand("Remove Soul").mana("{C}{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Gaea's Herald");
        game.pass();
        game.cast(BOB, "Remove Soul", targeting("Gaea's Herald"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Gaea's Herald");
    }

    @CardTest("Swarm of Rats")
    @Rule({"208.2a", "604.3"})
    void swarmOfRatsCountsRatsOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Swarm of Rats", "Ravenous Rats", "Ravenous Rats#own", "Grizzly Bears")
                                .hand("Shock")
                                .mana("{R}"))
                .player(BOB, p -> p.battlefield("Ravenous Rats#other"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Swarm of Rats")).hasPowerToughness(3, 1);

        game.cast(ALICE, "Shock", targeting("Ravenous Rats#own"));
        game.resolve();

        assertThat(game.permanent("Swarm of Rats")).hasPowerToughness(2, 1);
    }

    @CardTest("Maro")
    @Rule({"208.2a", "604.3"})
    void maroCountsCardsInItsControllersHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Maro", "2 Forest", "Shock").mana("{C}{C}{G}{G}{R}"))
                .player(BOB, p -> p.hand("5 Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Maro", spending("{G}{G}{C}{C}"));
        game.resolve();
        assertThat(game.permanent("Maro"))
                .hasPowerToughness(3, 3)
                .hasExactColors("green")
                .hasExactTypes("creature", "elemental");

        game.play(ALICE, "Forest");
        assertThat(game.permanent("Maro")).hasPowerToughness(2, 2);
        game.cast(ALICE, "Shock", targeting(BOB));
        assertThat(game.permanent("Maro")).hasPowerToughness(1, 1);

        game.advanceTo(ALICE, DRAW);
        assertThat(game.permanent("Maro")).hasPowerToughness(2, 2);
    }

    @CardTest("Maro")
    @Rule("704.5f")
    void maroDiesWithAnEmptyHand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Maro").hand("Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Forest");

        assertThat(game.battlefield(ALICE)).containsExactly("Forest");
        assertThat(game.graveyard(ALICE)).containsExactly("Maro");
    }

    @CardTest("Beast of Burden")
    @Rule({"208.2a", "604.3"})
    void beastOfBurdenCountsAllCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Beast of Burden", "Eager Cadet", "Rod of Ruin", "Forest")
                                .hand("Shock", "Grizzly Bears")
                                .mana("{C}{G}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Wind Drake"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Beast of Burden")).hasPowerToughness(4, 4);

        game.cast(ALICE, "Shock", targeting("Wind Drake"));
        game.resolve();
        assertThat(game.permanent("Beast of Burden")).hasPowerToughness(3, 3);

        game.cast(ALICE, "Grizzly Bears");
        assertThat(game.permanent("Beast of Burden")).hasPowerToughness(3, 3);
        game.resolve();
        assertThat(game.permanent("Beast of Burden")).hasPowerToughness(4, 4);
    }

    @CardTest("Lord of the Undead")
    @Rule("611.3a")
    void lordOfTheUndeadPumpsOtherZombiesOfEverybody(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lord of the Undead", "Maggot Carrier", "Grizzly Bears")
                                .hand("Shock")
                                .mana("{R}"))
                .player(BOB, p -> p.battlefield("Scathe Zombies"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Lord of the Undead")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Maggot Carrier")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Scathe Zombies")).hasPowerToughness(3, 3);

        game.cast(ALICE, "Shock", targeting("Lord of the Undead"));
        game.resolve();
        assertThat(game.permanent("Maggot Carrier")).hasPowerToughness(1, 1);
        assertThat(game.permanent("Scathe Zombies")).hasPowerToughness(2, 2);
    }

    @CardTest("Lord of the Undead")
    @Rule("611.3a")
    void twoLordsOfTheUndeadPumpEachOther(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("2 Lord of the Undead", "Maggot Carrier"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Lord of the Undead")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Maggot Carrier")).hasPowerToughness(3, 3);
    }

    @CardTest("Lord of the Undead")
    @Rule("602.2b")
    void lordOfTheUndeadReturnsZombieCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lord of the Undead", "2 Swamp")
                                .graveyard("Maggot Carrier", "Grizzly Bears", "Deepwood Ghoul"))
                .player(BOB, p -> p.graveyard("Scathe Zombies"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose",
                () -> game.activate(ALICE, "Lord of the Undead", paying("2 Swamp"), targeting("Grizzly Bears")));
        game.assertIllegal(
                "cannot choose",
                () -> game.activate(ALICE, "Lord of the Undead", paying("2 Swamp"), targeting("Scathe Zombies")));
        game.activate(ALICE, "Lord of the Undead", paying("2 Swamp"), targeting("Deepwood Ghoul"));
        assertThat(game.permanent("Lord of the Undead")).isTapped();
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Deepwood Ghoul");
        assertThat(game.graveyard(ALICE)).containsExactly("Maggot Carrier", "Grizzly Bears");
    }

    @CardTest("Lord of the Undead")
    @Rule("107.5")
    void tappedLordOfTheUndeadCannotReturnZombie(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.tapped("Lord of the Undead").mana("{C}{B}").graveyard("Maggot Carrier"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "already tapped", () -> game.activate(ALICE, "Lord of the Undead", targeting("Maggot Carrier")));
    }

    @CardTest("Nightmare")
    @Rule({"208.2a", "604.3"})
    void nightmareCountsSwampsOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(
                                        "Nightmare", "Eager Cadet", "2 Swamp", "Swamp#gone", "Forest", "Urborg Volcano")
                                .hand("Swamp", "Stone Rain")
                                .mana("{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("2 Swamp", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Nightmare"))
                .hasPowerToughness(3, 3)
                .hasExactColors("black")
                .hasExactTypes("creature", "nightmare", "horse")
                .has("flying");

        game.play(ALICE, "Swamp");
        assertThat(game.permanent("Nightmare")).hasPowerToughness(4, 4);
        game.cast(ALICE, "Stone Rain", targeting("Swamp#gone"));
        game.resolve();
        assertThat(game.permanent("Nightmare")).hasPowerToughness(3, 3);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Nightmare", "Eager Cadet"));
        game.assertIllegal(
                "cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Nightmare")));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(16);
    }

    @CardTest("Nightmare")
    @Rule("704.5f")
    void nightmareDiesWithoutSwamps(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Nightmare").mana("{C}{C}{C}{C}{C}{B}").battlefield("Forest"))
                .player(BOB, p -> p.battlefield("Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Nightmare");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Nightmare");
    }

    @CardTest("Avatar of Hope")
    @Rule("601.2f")
    void avatarOfHopeCostsLessWithThreeLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Avatar of Hope").mana("{W}{W}").life(3))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Avatar of Hope");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.permanent("Avatar of Hope")).hasPowerToughness(4, 9);
    }

    @CardTest("Avatar of Hope")
    @Rule("601.2f")
    void avatarOfHopeCostsItsManaCostWithFourLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Avatar of Hope")
                                .mana("{W}{W}{W}{W}{W}{W}{W}")
                                .life(4))
                .player(BOB, p -> p.life(3))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.cast(ALICE, "Avatar of Hope"));
    }
}
