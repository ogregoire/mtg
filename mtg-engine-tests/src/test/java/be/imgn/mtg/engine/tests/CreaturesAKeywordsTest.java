package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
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

/** Creatures with keyword abilities, and with simple restrictions on attacking and blocking. */
class CreaturesAKeywordsTest {
    @CardTest({
        "Dusk Imp",
        "Sea Eagle",
        "Wind Drake",
        "Diving Griffin",
        "Goblin Glider",
        "Birds of Paradise",
        "Angel of Mercy",
        "Vampiric Spirit",
        "Shivan Dragon",
        "Serra Angel",
        "Fallen Angel",
        "Angelic Page",
        "Mahamoti Djinn",
        "Aven Fisher",
        "Fleeting Image",
        "Aven Cloudchaser",
        "Thieving Magpie",
        "Spiketail Hatchling",
        "Razorfoot Griffin"
    })
    @Rule({"702.9b", "702.17b"})
    void isOnlyBlockedByFlyingAndReach(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Storm Crow", "Canopy Spider"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).has("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", card)));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Storm Crow", card), blocking("Canopy Spider", card));

        assertThat(game.permanent("Storm Crow")).isBlocking();
        assertThat(game.permanent("Canopy Spider")).isBlocking();
    }

    @CardTest({"Wall of Air", "Wall of Spears", "Vine Trellis"})
    @Rule("702.3b")
    void cannotAttackWithDefender(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#attacker"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).has("defender");

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking(card)));
        game.advanceTo(BOB, UPKEEP);
        game.advanceTo(DECLARE_ATTACKERS, attacking("#attacker"));
        game.advanceTo(DECLARE_BLOCKERS, blocking(card, "#attacker"));

        assertThat(game.permanent(card)).isBlocking();
    }

    @CardTest("Wall of Air")
    @Rule("702.9b")
    void wallOfAirBlocksAFlyingCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Wall of Air"))
                .player(BOB, p -> p.battlefield("Wind Drake"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Wall of Air")).has("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Wind Drake"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Wall of Air", "Wind Drake"));

        assertThat(game.permanent("Wall of Air")).hasDamage(2);
        assertThat(game.permanent("Wind Drake")).hasDamage(1);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Giant Spider")
    @Rule("702.17b")
    void giantSpiderBlocksAFlyingCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Giant Spider"))
                .player(BOB, p -> p.battlefield("Wind Drake"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Wind Drake"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Giant Spider", "Wind Drake"));

        assertThat(game.permanent("Giant Spider")).hasDamage(2);
        assertThat(game.graveyard(BOB)).containsExactly("Wind Drake");
    }

    @CardTest("Giant Spider")
    @Rule("702.17b")
    void giantSpiderDoesNotFly(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Giant Spider"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Giant Spider")).has("reach").doesNotHave("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Giant Spider"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Giant Spider"));

        assertThat(game.permanent("Grizzly Bears")).isBlocking();
    }

    @CardTest({"Standing Troops", "Diving Griffin", "Serra Angel"})
    @Rule("702.20b")
    void attacksWithoutTapping(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).has("vigilance");

        game.advanceTo(DECLARE_ATTACKERS, attacking(card, "Grizzly Bears"));

        assertThat(game.permanent(card)).isAttacking().isUntapped();
        assertThat(game.permanent("Grizzly Bears")).isAttacking().isTapped();
    }

    @CardTest(table = """
            Goblin Chariot | {C}{C}{R}    | 2
            Raging Goblin  | {R}          | 1
            Lava Hounds    | {C}{C}{R}{R} | 4
            """)
    @Rule("702.10b")
    void attacksTheTurnItEnters(Scenario scenario, String card, String mana, int damage) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolveStack();
        assertThat(game.permanent(card)).has("haste");
        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(20 - damage);
    }

    @CardTest(table = """
            Goblin Raider   | 2
            Ogre Taskmaster | 4
            Goblin Glider   | 1
            """)
    @Rule({"509.1b", "508.1a"})
    void attacksButCannotBlock(Scenario scenario, String card, int power) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking(card, "Grizzly Bears")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Grizzly Bears"));
        assertThat(game.permanent("Hill Giant")).isBlocking();

        game.advanceTo(ALICE, UPKEEP);
        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(20 - power);
    }

    @CardTest("Phantom Warrior")
    @Rule("509.1b")
    void phantomWarriorCannotBeBlocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Phantom Warrior", "Glory Seeker"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Storm Crow"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Phantom Warrior", "Glory Seeker"));
        game.assertIllegal(
                "block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Phantom Warrior")));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Storm Crow", "Phantom Warrior")));
        game.advanceTo(COMBAT_DAMAGE, blocking("Grizzly Bears", "Glory Seeker"));

        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest("Phantom Warrior")
    @Rule("509.1a")
    void phantomWarriorCanBlock(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Phantom Warrior"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Phantom Warrior", "Grizzly Bears"));

        assertThat(game.graveyard(ALICE)).containsExactly("Phantom Warrior");
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest("Bog Wraith")
    @Rule("702.14c")
    void bogWraithCannotBeBlockedByAPlayerWithASwamp(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Bog Wraith", "Glory Seeker"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Bog Wraith")).has("swampwalk");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Bog Wraith", "Glory Seeker"));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Bog Wraith")));
        game.advanceTo(COMBAT_DAMAGE, blocking("Grizzly Bears", "Glory Seeker"));

        assertThat(game.life(BOB)).isEqualTo(17);
    }

    @CardTest("Bog Wraith")
    @Rule("702.14c")
    void bogWraithIgnoresTheSwampsOfOtherPlayers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Bog Wraith", "Swamp"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Forest"))
                .player(CAROL, p -> p.battlefield("Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(BOB, "Bog Wraith"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Bog Wraith"));

        assertThat(game.permanent("Grizzly Bears")).isBlocking();
    }

    @CardTest({"Gluttonous Zombie", "Severed Legion"})
    @Rule("702.36b")
    void isOnlyBlockedByArtifactAndBlackCreatures(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Phyrexian Hulk", "Scathe Zombies"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).has("fear");

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", card)));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Phyrexian Hulk", card), blocking("Scathe Zombies", card));

        assertThat(game.permanent("Phyrexian Hulk")).isBlocking();
        assertThat(game.permanent("Scathe Zombies")).isBlocking();
    }

    @CardTest({"Razorfoot Griffin", "Wall of Spears"})
    @Rule({"702.7b", "510.4"})
    void killsBeforeItIsDealtDamage(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Balduvian Barbarians"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).has("first strike");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Balduvian Barbarians"));
        game.advanceTo(COMBAT_DAMAGE, blocking(card, "Balduvian Barbarians"));
        assertThat(game.graveyard(BOB)).containsExactly("Balduvian Barbarians");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.permanent(card)).hasDamage(0);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }
}
