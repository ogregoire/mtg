package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.finding;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.spending;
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

/** Cards of Mirrodin: creatures without abilities or with keywords, static abilities, and simple spells. */
class MirrodinSpellsAndStaticTest {
    private static String[] words(String list) {
        return list.isEmpty() ? new String[0] : list.split(", ");
    }

    // Printed values

    @CardTest(table = """
            Alpha Myr         | {C}{C}                | 2 | 1 |       | artifact, creature, myr
            Lumengrid Warden  | {C}{U}                | 1 | 3 | blue  | creature, human, wizard
            Omega Myr         | {C}{C}                | 1 | 2 |       | artifact, creature, myr
            Copperhoof Vorrac | {C}{C}{C}{G}{G}       | 2 | 2 | green | creature, boar, beast
            Dross Prowler     | {C}{C}{B}             | 2 | 1 | black | creature, zombie
            Fangren Hunter    | {C}{C}{C}{G}{G}       | 4 | 4 | green | creature, beast
            Goblin Striker    | {C}{R}                | 1 | 1 | red   | creature, goblin, berserker
            Leonin Abunas     | {C}{C}{C}{W}          | 2 | 5 | white | creature, cat, cleric
            Leonin Skyhunter  | {W}{W}                | 2 | 2 | white | creature, cat, knight
            Nim Lasher        | {C}{C}{B}             | 1 | 1 | black | creature, zombie
            Nim Shrieker      | {C}{C}{C}{B}          | 0 | 1 | black | creature, zombie
            Ornithopter       |                       | 0 | 2 |       | artifact, creature, thopter
            Plated Slagwurm   | {C}{C}{C}{C}{G}{G}{G} | 8 | 8 | green | creature, wurm
            Skyhunter Patrol  | {C}{C}{W}{W}          | 2 | 3 | white | creature, cat, knight
            Steel Wall        | {C}                   | 0 | 4 |       | artifact, creature, wall
            Vulshok Berserker | {C}{C}{C}{R}          | 3 | 2 | red   | creature, human, berserker
            Yotian Soldier    | {C}{C}{C}             | 1 | 4 |       | artifact, creature, soldier
            """)
    @Rule({"105.2", "105.2c", "202.1", "208.1", "601.2h"})
    void costsItsManaAndHasItsCharacteristics(
            Scenario scenario, String card, String mana, int power, int toughness, String color, String types) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);

        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.onStack(card))
                .hasPowerToughness(power, toughness)
                .hasExactColors(words(color))
                .hasExactTypes(words(types));
    }

    @CardTest(table = """
            Altar's Light        | {C}{C}{W}{W} | white | instant
            Annul                | {U}          | blue  | instant
            Barter in Blood      | {C}{C}{B}{B} | black | sorcery
            Battlegrowth         | {G}          | green | instant
            Fabricate            | {C}{C}{U}    | blue  | sorcery
            Fists of the Anvil   | {C}{R}       | red   | instant
            Inertia Bubble       | {C}{U}       | blue  | enchantment, aura
            Mass Hysteria        | {R}          | red   | enchantment
            Predator's Strike    | {C}{G}       | green | instant
            Raise the Alarm      | {C}{W}       | white | instant
            Regress              | {C}{C}{U}    | blue  | instant
            Sylvan Scrying       | {C}{G}       | green | sorcery
            Tempest of Light     | {C}{C}{W}    | white | instant
            Terror               | {C}{B}       | black | instant
            Thirst for Knowledge | {C}{C}{U}    | blue  | instant
            """)
    @Rule({"105.2", "202.1", "601.2c", "601.2h"})
    void spellCostsItsManaAndHasItsCharacteristics(
            Scenario scenario, String card, String mana, String color, String types) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card, "Ornithopter")
                                .battlefield("Alpha Myr")
                                .mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        switch (card) {
            case "Altar's Light",
                    "Battlegrowth",
                    "Fists of the Anvil",
                    "Inertia Bubble",
                    "Predator's Strike",
                    "Regress" -> game.cast(ALICE, card, targeting("Alpha Myr"));
            case "Annul" -> {
                game.cast(ALICE, "Ornithopter");
                game.cast(ALICE, card, targeting("Ornithopter"));
            }
            case "Terror" -> game.assertIllegal("no legal targets", () -> game.cast(ALICE, card));
            default -> game.cast(ALICE, card);
        }

        if (!"Terror".equals(card)) {
            assertThat(game.mana(ALICE)).isEmpty();
            assertThat(game.onStack(card)).hasExactColors(color).hasExactTypes(words(types));
        }
    }

    @CardTest({"Alpha Myr", "Lumengrid Warden", "Omega Myr"})
    @Rule({"302.6", "508.1a", "510.1b"})
    void hasNoAbilitiesAndAttacksFromTheNextTurnOfItsController(Scenario scenario, String card) {
        var game = scenario.player(
                        ALICE, p -> p.hand(card).battlefield("Grizzly Bears").mana("{C}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();
        assertThat(game.permanent(card)).hasNoAbilities().isControlledBy(ALICE).isUntapped();
        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking(card)));

        game.advanceTo(ALICE, UPKEEP);
        var power = "Alpha Myr".equals(card) ? 2 : 1;
        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        assertThat(game.permanent(card)).isAttacking().isTapped();
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(20 - power);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    // Keywords

    @CardTest(table = """
            Leonin Skyhunter | 1
            Ornithopter      | 1
            Skyhunter Patrol | 2
            Nim Shrieker     | 2
            """)
    @Rule({"702.9b", "702.17b"})
    void isOnlyBlockedByFlyingAndReach(Scenario scenario, String card, int abilities) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Storm Crow", "Canopy Spider"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).has("flying").hasAbilities(abilities);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", card)));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Storm Crow", card), blocking("Canopy Spider", card));

        assertThat(game.permanent("Storm Crow")).isBlocking();
        assertThat(game.permanent("Canopy Spider")).isBlocking();
    }

    @CardTest({"Leonin Skyhunter", "Ornithopter", "Skyhunter Patrol", "Nim Shrieker"})
    @Rule("702.9b")
    void blocksAFlyingCreature(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Storm Crow"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Storm Crow"));
        game.advanceTo(DECLARE_BLOCKERS, blocking(card, "Storm Crow"));

        assertThat(game.permanent(card)).isBlocking();
    }

    @CardTest("Dross Prowler")
    @Rule("702.36b")
    void drossProwlerIsOnlyBlockedByArtifactAndBlackCreatures(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Dross Prowler"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Alpha Myr", "Scathe Zombies"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Dross Prowler")).has("fear").hasAbilities(1);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Dross Prowler"));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Dross Prowler")));
        game.advanceTo(
                DECLARE_BLOCKERS, blocking("Alpha Myr", "Dross Prowler"), blocking("Scathe Zombies", "Dross Prowler"));

        assertThat(game.permanent("Alpha Myr")).isBlocking();
        assertThat(game.permanent("Scathe Zombies")).isBlocking();
    }

    @CardTest("Dross Prowler")
    @Rule("702.36b")
    void drossProwlerBlocksAnyCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Dross Prowler"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Dross Prowler", "Grizzly Bears"));

        assertThat(game.graveyard(ALICE)).containsExactly("Dross Prowler");
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest("Steel Wall")
    @Rule("702.3b")
    void steelWallCannotAttackButBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Steel Wall", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#attacker"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Steel Wall")).has("defender").hasAbilities(1);

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Steel Wall")));
        game.advanceTo(BOB, UPKEEP);
        game.advanceTo(DECLARE_ATTACKERS, attacking("#attacker"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Steel Wall", "#attacker"));

        assertThat(game.permanent("Steel Wall")).hasDamage(2);
        assertThat(game.permanent("#attacker")).hasDamage(0);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Yotian Soldier")
    @Rule("702.20b")
    void yotianSoldierAttacksWithoutTapping(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Yotian Soldier", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Yotian Soldier")).has("vigilance").hasAbilities(1);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Yotian Soldier", "Grizzly Bears"));
        assertThat(game.permanent("Yotian Soldier")).isAttacking().isUntapped();
        assertThat(game.permanent("Grizzly Bears")).isAttacking().isTapped();
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(17);

        game.advanceTo(BOB, UPKEEP);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Yotian Soldier", "Hill Giant"));
        assertThat(game.permanent("Yotian Soldier")).hasDamage(3);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest(table = """
            Goblin Striker    | {C}{R}       | 1 | 2
            Vulshok Berserker | {C}{C}{C}{R} | 3 | 1
            """)
    @Rule("702.10b")
    void attacksTheTurnItEnters(Scenario scenario, String card, String mana, int damage, int abilities) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolveStack();
        assertThat(game.permanent(card)).has("haste").hasAbilities(abilities);
        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        assertThat(game.permanent(card)).isAttacking().isTapped();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(20 - damage);
    }

    @CardTest(table = """
            Goblin Striker   | Eager Cadet
            Skyhunter Patrol | Balduvian Barbarians
            """)
    @Rule({"702.7b", "510.4"})
    void killsBeforeItIsDealtDamage(Scenario scenario, String card, String attacker) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield(attacker))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).has("first strike");

        game.advanceTo(DECLARE_ATTACKERS, attacking(attacker));
        game.advanceTo(COMBAT_DAMAGE, blocking(card, attacker));
        assertThat(game.graveyard(BOB)).containsExactly(attacker);

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.permanent(card)).hasDamage(0);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Goblin Striker")
    @Rule({"702.7b", "510.2"})
    void goblinStrikersStrikeEachOtherAtTheSameTime(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Goblin Striker"))
                .player(BOB, p -> p.battlefield("Goblin Striker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Goblin Striker"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Goblin Striker", "Goblin Striker"));

        assertThat(game.graveyard(ALICE)).containsExactly("Goblin Striker");
        assertThat(game.graveyard(BOB)).containsExactly("Goblin Striker");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Skyhunter Patrol")
    @Rule("510.4")
    void skyhunterPatrolDealsItsDamageOnlyOnce(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Skyhunter Patrol"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Skyhunter Patrol"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest("Fangren Hunter")
    @Rule("702.19b")
    void fangrenHunterTramplesOverItsBlocker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Fangren Hunter"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Fangren Hunter")).has("trample").hasAbilities(1);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Fangren Hunter"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Fangren Hunter"));
        game.assertIllegal(
                "lethal",
                () -> game.advanceTo(COMBAT_DAMAGE, assigning("Fangren Hunter", to("Grizzly Bears", 1), to("Bob", 3))));
        game.advanceTo(COMBAT_DAMAGE, assigning("Fangren Hunter", to("Grizzly Bears", 2), to("Bob", 2)));

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Fangren Hunter")).hasDamage(2);
    }

    @CardTest("Fangren Hunter")
    @Rule("702.19b")
    void fangrenHunterMayAssignAllItsDamageToItsBlocker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Fangren Hunter"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Fangren Hunter"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Fangren Hunter"));
        game.advanceTo(COMBAT_DAMAGE, assigning("Fangren Hunter", to("Grizzly Bears", 4)));

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest("Fangren Hunter")
    @Rule({"702.19b", "510.1c"})
    void fangrenHunterDoesNotTrampleOverABlockerItCannotKill(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Fangren Hunter"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Fangren Hunter"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Fangren Hunter"));
        game.assertIllegal(
                "lethal",
                () -> game.advanceTo(COMBAT_DAMAGE, assigning("Fangren Hunter", to("Horned Turtle", 3), to("Bob", 1))));
        game.advanceTo(COMBAT_DAMAGE, assigning("Fangren Hunter", to("Horned Turtle", 4)));

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactly("Horned Turtle");
    }

    @CardTest("Fangren Hunter")
    @Rule("702.19b")
    void fangrenHunterDoesNotTrampleWhenItBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Fangren Hunter"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Fangren Hunter", "Grizzly Bears"));

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Fangren Hunter")).hasDamage(2);
    }

    // Hexproof

    @CardTest("Plated Slagwurm")
    @Rule({"702.11b", "601.2c"})
    void platedSlagwurmCannotBeTheTargetOfOpponents(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Plated Slagwurm", "Grizzly Bears"))
                .player(
                        BOB,
                        p -> p.battlefield("Rod of Ruin")
                                .hand("Shock", "Pacifism")
                                .mana("{C}{C}{C}{R}{W}"))
                .player(CAROL, p -> p.hand("Shock").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Plated Slagwurm")).has("hexproof").hasAbilities(1);

        game.assertIllegal(
                "cannot choose Plated Slagwurm", () -> game.cast(BOB, "Shock", targeting("Plated Slagwurm")));
        game.assertIllegal(
                "cannot choose Plated Slagwurm", () -> game.cast(BOB, "Pacifism", targeting("Plated Slagwurm")));
        game.assertIllegal(
                "cannot choose Plated Slagwurm", () -> game.activate(BOB, "Rod of Ruin", targeting("Plated Slagwurm")));
        game.cast(BOB, "Shock", targeting("Grizzly Bears"));
        game.pass();
        game.assertIllegal(
                "cannot choose Plated Slagwurm", () -> game.cast(CAROL, "Shock", targeting("Plated Slagwurm")));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Plated Slagwurm")).hasDamage(0);
    }

    @CardTest("Plated Slagwurm")
    @Rule("702.11b")
    void platedSlagwurmCanBeTheTargetOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Plated Slagwurm")
                                .hand("Giant Growth")
                                .mana("{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Giant Growth", targeting("Plated Slagwurm"));
        game.resolve();

        assertThat(game.permanent("Plated Slagwurm")).hasPowerToughness(11, 11);
    }

    @CardTest("Plated Slagwurm")
    @Rule({"702.11b", "115.1a"})
    void platedSlagwurmIsNotProtectedFromWhatDoesNotTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Plated Slagwurm"))
                .player(BOB, p -> p.hand("Wrath of God").mana("{C}{C}{W}{W}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Wrath of God");
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Plated Slagwurm");
    }

    @CardTest("Plated Slagwurm")
    @Rule({"702.11b", "509.1a"})
    void platedSlagwurmIsBlockedAsUsual(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Plated Slagwurm"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Plated Slagwurm"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Grizzly Bears", "Plated Slagwurm"));

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Plated Slagwurm")).hasDamage(2);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest("Leonin Abunas")
    @Rule({"702.11b", "604.1", "601.2c"})
    void leoninAbunasProtectsTheArtifactsOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Leonin Abunas", "Rod of Ruin#alice", "Alpha Myr", "Grizzly Bears"))
                .player(
                        BOB,
                        p -> p.battlefield("Rod of Ruin#bob")
                                .hand("Shatter", "Shock")
                                .mana("{C}{C}{C}{C}{R}{R}"))
                .player(CAROL, p -> p.hand("Shatter").mana("{C}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("#alice")).has("hexproof");
        assertThat(game.permanent("Alpha Myr")).has("hexproof");

        game.assertIllegal("cannot choose", () -> game.cast(BOB, "Shatter", targeting("#alice")));
        game.assertIllegal("cannot choose", () -> game.cast(BOB, "Shatter", targeting("Alpha Myr")));
        game.assertIllegal("cannot choose", () -> game.cast(BOB, "Shock", targeting("Alpha Myr")));
        game.assertIllegal("cannot choose", () -> game.activate(BOB, "#bob", targeting("Alpha Myr")));
        game.cast(BOB, "Shock", targeting("Grizzly Bears"));
        game.pass();
        game.assertIllegal("cannot choose", () -> game.cast(CAROL, "Shatter", targeting("#alice")));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Leonin Abunas", "Rod of Ruin#alice", "Alpha Myr");
    }

    @CardTest("Leonin Abunas")
    @Rule("702.11b")
    void leoninAbunasDoesNotProtectItselfOrOtherPermanents(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Leonin Abunas", "Grizzly Bears", "Forest"))
                .player(BOB, p -> p.hand("Lightning Blast").mana("{C}{C}{C}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Leonin Abunas")).doesNotHave("hexproof").hasAbilities(1);
        assertThat(game.permanent("Grizzly Bears")).doesNotHave("hexproof").hasNoAbilities();
        assertThat(game.permanent("Forest")).doesNotHave("hexproof");

        game.cast(BOB, "Lightning Blast", targeting("Leonin Abunas"));
        game.resolve();

        assertThat(game.permanent("Leonin Abunas")).hasDamage(4);
    }

    @CardTest("Leonin Abunas")
    @Rule("702.11b")
    void leoninAbunasLetsItsControllerTargetTheirArtifacts(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Leonin Abunas", "Alpha Myr", "Rod of Ruin")
                                .hand("Giant Growth", "Shatter")
                                .mana("{G}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Giant Growth", targeting("Alpha Myr"));
        game.resolve();
        assertThat(game.permanent("Alpha Myr")).hasPowerToughness(5, 4);
        game.cast(ALICE, "Shatter", targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).contains("Rod of Ruin");
    }

    @CardTest("Leonin Abunas")
    @Rule({"702.11b", "109.5"})
    void leoninAbunasDoesNotProtectTheArtifactsOfOthers(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Leonin Abunas").hand("Shatter").mana("{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Alpha Myr"))
                .player(CAROL, p -> p.hand("Shock").mana("{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Rod of Ruin")).doesNotHave("hexproof");
        assertThat(game.permanent("Alpha Myr")).doesNotHave("hexproof");

        game.cast(ALICE, "Shatter", targeting("Rod of Ruin"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin");
        game.pass();
        game.pass();
        game.cast(CAROL, "Shock", targeting("Alpha Myr"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin", "Alpha Myr");
    }

    @CardTest("Leonin Abunas")
    @Rule({"702.11b", "115.1a"})
    void leoninAbunasDoesNotStopWhatDoesNotTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Leonin Abunas", "Alpha Myr"))
                .player(BOB, p -> p.hand("Pyroclasm").mana("{C}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Pyroclasm");
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Alpha Myr");
        assertThat(game.permanent("Leonin Abunas")).hasDamage(2);
    }

    @CardTest("Leonin Abunas")
    @Rule({"611.3a", "702.11b"})
    void leoninAbunasProtectsOnlyWhileItIsOnTheBattlefield(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Leonin Abunas", "Rod of Ruin"))
                .player(BOB, p -> p.hand("Dark Banishing", "Shatter").mana("{C}{C}{B}{C}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.assertIllegal("no legal targets", () -> game.cast(BOB, "Shatter", targeting("Rod of Ruin")));
        game.cast(BOB, "Dark Banishing", spending("{B}{C}{C}"), targeting("Leonin Abunas"));
        game.resolve();
        assertThat(game.permanent("Rod of Ruin")).doesNotHave("hexproof");
        game.cast(BOB, "Shatter", targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Leonin Abunas", "Rod of Ruin");
    }

    @CardTest("Leonin Abunas")
    @Rule({"611.3a", "608.2b"})
    void leoninAbunasProtectsAnArtifactThatArrivesLater(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Leonin Abunas").hand("Ornithopter"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Ornithopter");
        game.resolve();
        assertThat(game.permanent("Ornithopter")).has("hexproof", "flying");
        game.pass();

        game.assertIllegal("cannot choose Ornithopter", () -> game.cast(BOB, "Shock", targeting("Ornithopter")));
    }

    // Static abilities that count

    @CardTest("Copperhoof Vorrac")
    @Rule({"604.1", "613.4c", "109.5"})
    void copperhoofVorracCountsTheUntappedPermanentsOfOpponents(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Copperhoof Vorrac", "Forest", "Grizzly Bears#alice"))
                .player(
                        BOB,
                        p -> p.battlefield("2 Forest", "Grizzly Bears#bob", "Rod of Ruin", "Glorious Anthem")
                                .tapped("Mountain", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Copperhoof Vorrac")).hasPowerToughness(7, 7).hasAbilities(1);
    }

    @CardTest("Copperhoof Vorrac")
    @Rule("604.1")
    void copperhoofVorracIsSmallWithoutUntappedPermanents(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Copperhoof Vorrac", "3 Forest"))
                .player(BOB, p -> p.tapped("Mountain", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Copperhoof Vorrac")).hasPowerToughness(2, 2);
    }

    @CardTest("Copperhoof Vorrac")
    @Rule({"611.3a", "613.4c"})
    void copperhoofVorracChangesAsPermanentsTapAndUntap(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Copperhoof Vorrac"))
                .player(BOB, p -> p.battlefield("Forest#first", "Forest#second").tapped("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Copperhoof Vorrac")).hasPowerToughness(4, 4);

        game.pass();
        game.activate(BOB, "#first");
        assertThat(game.permanent("Copperhoof Vorrac")).hasPowerToughness(3, 3);
        game.activate(BOB, "#second");
        assertThat(game.permanent("Copperhoof Vorrac")).hasPowerToughness(2, 2);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Copperhoof Vorrac")).hasPowerToughness(5, 5);
    }

    @CardTest("Copperhoof Vorrac")
    @Rule({"102.2", "604.1"})
    void copperhoofVorracCountsThePermanentsOfEveryOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Copperhoof Vorrac", "Forest"))
                .player(BOB, p -> p.battlefield("2 Forest").tapped("Mountain"))
                .player(CAROL, p -> p.battlefield("Island", "Storm Crow").tapped("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Copperhoof Vorrac")).hasPowerToughness(6, 6);
    }

    @CardTest("Copperhoof Vorrac")
    @Rule({"611.3a", "704.5g", "508.1f"})
    void copperhoofVorracShrinksWhenTheOpponentAttacks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Copperhoof Vorrac"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Copperhoof Vorrac")).hasPowerToughness(3, 3);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        assertThat(game.permanent("Copperhoof Vorrac")).hasPowerToughness(2, 2);
        game.advanceTo(COMBAT_DAMAGE, blocking("Copperhoof Vorrac", "Hill Giant"));

        assertThat(game.graveyard(ALICE)).containsExactly("Copperhoof Vorrac");
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
    }

    @CardTest("Copperhoof Vorrac")
    @Rule({"611.3a", "704.5g"})
    void copperhoofVorracDiesWhenItShrinksBelowItsDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Copperhoof Vorrac"))
                .player(
                        BOB,
                        p -> p.battlefield("Mountain#first", "Mountain#second").hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Copperhoof Vorrac")).hasPowerToughness(4, 4);

        game.cast(BOB, "Shock", paying("#first"), targeting("Copperhoof Vorrac"));
        assertThat(game.permanent("Copperhoof Vorrac")).hasPowerToughness(3, 3);
        game.resolve();
        assertThat(game.permanent("Copperhoof Vorrac")).hasDamage(2);
        game.activate(BOB, "#second");

        assertThat(game.graveyard(ALICE)).containsExactly("Copperhoof Vorrac");
    }

    @CardTest(table = """
            Nim Lasher   | 1 | 1
            Nim Shrieker | 0 | 1
            """)
    @Rule({"604.1", "613.4c", "109.5"})
    void getsPowerForEachArtifactOfItsController(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, "Rod of Ruin", "Alpha Myr", "Forest", "Grizzly Bears")
                                .tapped("Ornithopter"))
                .player(BOB, p -> p.battlefield("Phyrexian Hulk", "Omega Myr"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent(card)).hasPowerToughness(power + 3, toughness);
    }

    @CardTest(table = """
            Nim Lasher   | 1 | 1
            Nim Shrieker | 0 | 1
            """)
    @Rule("604.1")
    void hasItsPrintedPowerWithoutArtifacts(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Forest", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Phyrexian Hulk"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
    }

    @CardTest(table = """
            Nim Lasher   | 1 | 1
            Nim Shrieker | 0 | 1
            """)
    @Rule({"611.3a", "613.4c"})
    void followsTheNumberOfArtifacts(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, "Rod of Ruin")
                                .hand("Ornithopter", "Alpha Myr")
                                .mana("{C}{C}"))
                .player(BOB, p -> p.hand("Shatter").mana("{C}{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).hasPowerToughness(power + 1, toughness);

        game.cast(ALICE, "Ornithopter");
        assertThat(game.permanent(card)).hasPowerToughness(power + 1, toughness);
        game.resolve();
        assertThat(game.permanent(card)).hasPowerToughness(power + 2, toughness);
        game.cast(ALICE, "Alpha Myr");
        game.resolve();
        assertThat(game.permanent(card)).hasPowerToughness(power + 3, toughness);

        game.pass();
        game.cast(BOB, "Shatter", targeting("Rod of Ruin"));
        game.resolve();
        assertThat(game.permanent(card)).hasPowerToughness(power + 2, toughness);
    }

    @CardTest(table = """
            Nim Lasher   | 3
            Nim Shrieker | 2
            """)
    @Rule({"510.1a", "604.1"})
    void dealsCombatDamageEqualToItsIncreasedPower(Scenario scenario, String card, int damage) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Rod of Ruin", "Steel Wall"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(20 - damage);
    }

    @CardTest(table = """
            Nim Lasher   | 1 | 1
            Nim Shrieker | 0 | 1
            """)
    @Rule({"109.5", "611.3a"})
    void countsAnArtifactThatItsControllerTookFromAnOpponent(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card + "#mine").attached("Confiscate", "Rod of Ruin"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", card + "#theirs", "Alpha Myr"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Rod of Ruin")).isControlledBy(ALICE);

        assertThat(game.permanent("#mine")).hasPowerToughness(power + 1, toughness);
        assertThat(game.permanent("#theirs")).hasPowerToughness(power + 1, toughness);
    }

    // Mass Hysteria

    @CardTest("Mass Hysteria")
    @Rule({"702.10b", "604.1", "613.1f"})
    void massHysteriaGivesHasteToTheCreaturesOfEveryPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Mass Hysteria", "Glory Seeker", "Plains")
                                .hand("Hill Giant")
                                .mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Eager Cadet", "2 Forest").hand("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Glory Seeker")).has("haste");
        assertThat(game.permanent("Eager Cadet")).has("haste");
        assertThat(game.permanent("Plains")).doesNotHave("haste");
        assertThat(game.permanent("Mass Hysteria")).doesNotHave("haste");

        game.cast(ALICE, "Hill Giant");
        game.resolve();
        assertThat(game.permanent("Hill Giant")).has("haste").hasAbilities(1);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(17);

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Grizzly Bears", paying("2 Forest"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).has("haste").isControlledBy(BOB);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Mass Hysteria")
    @Rule({"702.10c", "302.6"})
    void massHysteriaLetsANewCreatureTapForItsAbility(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mass Hysteria"))
                .player(BOB, p -> p.hand("Fyndhorn Elder").mana("{C}{C}{G}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Fyndhorn Elder");
        game.resolve();
        game.activate(BOB, "Fyndhorn Elder");

        assertThat(game.mana(BOB)).isEqualTo("{G}{G}");
        assertThat(game.permanent("Fyndhorn Elder")).isTapped();
    }

    @CardTest("Mass Hysteria")
    @Rule({"611.3a", "302.6"})
    void massHysteriaGivesNothingOnceItIsGone(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Mass Hysteria", "Grizzly Bears")
                                .hand("Hill Giant")
                                .mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.hand("Tempest of Light").mana("{C}{C}{W}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Hill Giant");
        game.resolve();
        assertThat(game.permanent("Hill Giant")).has("haste");
        game.pass();
        game.cast(BOB, "Tempest of Light");
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Mass Hysteria");
        assertThat(game.permanent("Hill Giant")).doesNotHave("haste").hasNoAbilities();
        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant")));
    }

    @CardTest("Mass Hysteria")
    @Rule({"702.10b", "702.3b"})
    void massHysteriaDoesNotLetADefenderAttack(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mass Hysteria", "Steel Wall", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Steel Wall")).has("haste", "defender");

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Steel Wall")));
    }

    // Inertia Bubble

    @CardTest(table = """
            Inertia Bubble | Rod of Ruin
            Inertia Bubble | Phyrexian Hulk
            Inertia Bubble | Ornithopter
            """)
    @Rule({"502.3", "303.4a"})
    void inertiaBubbleKeepsAnArtifactTapped(Scenario scenario, String card, String artifact) {
        var game = scenario.player(ALICE, p -> p.hand("Inertia Bubble").mana("{C}{U}"))
                .player(BOB, p -> p.tapped(artifact, "Yotian Soldier", "Grizzly Bears", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Inertia Bubble", targeting(artifact));
        game.resolve();
        assertThat(game.permanent("Inertia Bubble")).isAttachedTo(artifact).isControlledBy(ALICE);
        assertThat(game.permanent(artifact)).isTapped();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent(artifact)).isTapped();
        assertThat(game.permanent("Yotian Soldier")).isUntapped();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();
        assertThat(game.permanent("Forest")).isUntapped();

        game.advanceTo(ALICE, UPKEEP);
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent(artifact)).isTapped();
    }

    @CardTest("Inertia Bubble")
    @Rule({"702.5a", "303.4a", "601.2c"})
    void inertiaBubbleOnlyEnchantsAnArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Inertia Bubble")
                                .battlefield("Grizzly Bears", "Forest", "Glorious Anthem", "Alpha Myr")
                                .mana("{C}{U}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Grizzly Bears", () -> game.cast(ALICE, "Inertia Bubble", targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose Forest", () -> game.cast(ALICE, "Inertia Bubble", targeting("Forest")));
        game.assertIllegal(
                "cannot choose Glorious Anthem",
                () -> game.cast(ALICE, "Inertia Bubble", targeting("Glorious Anthem")));
        game.assertIllegal("cannot choose Bob", () -> game.cast(ALICE, "Inertia Bubble", targeting(BOB)));
        game.cast(ALICE, "Inertia Bubble", targeting("Alpha Myr"));
        game.resolve();

        assertThat(game.permanent("Inertia Bubble")).isAttachedTo("Alpha Myr");
    }

    @CardTest("Inertia Bubble")
    @Rule("502.3")
    void inertiaBubbleDoesNotTapTheArtifactOrStopItsUse(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.attached("Inertia Bubble", "Rod of Ruin"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "3 Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Rod of Ruin")).isUntapped().isControlledBy(BOB);

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Rod of Ruin")).isUntapped();
        game.activate(BOB, "Rod of Ruin", paying("3 Forest"), targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.permanent("Rod of Ruin")).isTapped();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Rod of Ruin")).isTapped();
        assertThat(game.permanent("Forest")).isUntapped();
    }

    @CardTest("Inertia Bubble")
    @Rule("502.3")
    void inertiaBubbleOnlyStopsTheUntapStep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.attached("Inertia Bubble", "Rod of Ruin"))
                .player(BOB, p -> p.tapped("Rod of Ruin").hand("Twiddle").mana("{U}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Twiddle", targeting("Rod of Ruin"));
        game.resolve(accepting());

        assertThat(game.permanent("Rod of Ruin")).isUntapped();
        assertThat(game.permanent("Inertia Bubble")).isAttachedTo("Rod of Ruin");
    }

    @CardTest("Inertia Bubble")
    @Rule({"502.3", "611.3a"})
    void inertiaBubbleOnOwnArtifactKeepsItTappedInOwnUntapStep(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.tapped("Rod of Ruin", "Yotian Soldier").attached("Inertia Bubble", "Rod of Ruin"))
                .player(BOB, p -> p.tapped("Phyrexian Hulk"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Phyrexian Hulk")).isUntapped();
        game.advanceTo(ALICE, UPKEEP);

        assertThat(game.permanent("Rod of Ruin")).isTapped();
        assertThat(game.permanent("Yotian Soldier")).isUntapped();
    }

    @CardTest("Inertia Bubble")
    @Rule({"611.3a", "502.3"})
    void inertiaBubbleThatLeftLetsTheArtifactUntap(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.attached("Inertia Bubble", "Rod of Ruin")
                                .hand("Tempest of Light")
                                .mana("{C}{C}{W}"))
                .player(BOB, p -> p.tapped("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Tempest of Light");
        game.resolve();
        assertThat(game.permanent("Rod of Ruin")).isTapped();
        game.advanceTo(BOB, UPKEEP);

        assertThat(game.permanent("Rod of Ruin")).isUntapped();
    }

    @CardTest("Inertia Bubble")
    @Rule({"704.5m", "303.4c"})
    void inertiaBubbleGoesToTheGraveyardWithItsArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.attached("Inertia Bubble", "Rod of Ruin")
                                .hand("Shatter")
                                .mana("{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shatter", targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Shatter", "Inertia Bubble");
    }

    // Spells that remove

    @CardTest(table = """
            Altar's Light | Rod of Ruin
            Altar's Light | Glorious Anthem
            Altar's Light | Phyrexian Hulk
            Altar's Light | Steel Wall
            """)
    @Rule({"701.13a", "601.2c"})
    void altarsLightExilesAnArtifactOrEnchantment(Scenario scenario, String card, String target) {
        var game = scenario.player(ALICE, p -> p.hand("Altar's Light").mana("{C}{C}{W}{W}"))
                .player(BOB, p -> p.battlefield(target, "Grizzly Bears", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Altar's Light", targeting(target));
        game.resolve();

        assertThat(game.exile(BOB)).containsExactly(target);
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Forest");
        assertThat(game.graveyard(ALICE)).containsExactly("Altar's Light");
        assertThat(game.events()).doesNotContain(target + " is destroyed");
    }

    @CardTest("Altar's Light")
    @Rule("601.2c")
    void altarsLightCannotTargetOtherPermanents(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Altar's Light")
                                .battlefield("Plains", "Rod of Ruin")
                                .mana("{C}{C}{W}{W}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Grizzly Bears", () -> game.cast(ALICE, "Altar's Light", targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose Forest", () -> game.cast(ALICE, "Altar's Light", targeting("Forest")));
        game.assertIllegal("cannot choose Plains", () -> game.cast(ALICE, "Altar's Light", targeting("Plains")));
        game.assertIllegal("cannot choose Bob", () -> game.cast(ALICE, "Altar's Light", targeting(BOB)));
        game.cast(ALICE, "Altar's Light", targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.exile(ALICE)).containsExactly("Rod of Ruin");
    }

    @CardTest("Altar's Light")
    @Rule({"701.13a", "704.5m"})
    void altarsLightExilesAnAuraAndLeavesWhatItEnchants(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Altar's Light").mana("{C}{C}{W}{W}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").attached("Holy Strength", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 4);

        game.cast(ALICE, "Altar's Light", targeting("Holy Strength"));
        game.resolve();

        assertThat(game.exile(BOB)).containsExactly("Holy Strength");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Altar's Light")
    @Rule({"701.13a", "701.19a", "704.5m"})
    void altarsLightIsNotStoppedByRegeneration(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Altar's Light").mana("{C}{C}{W}{W}"))
                .player(BOB, p -> p.battlefield("Phyrexian Hulk", "Forest").attached("Regeneration", "Phyrexian Hulk"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Altar's Light", targeting("Phyrexian Hulk"));
        game.pass();
        game.activate(BOB, "Regeneration", paying("Forest"));
        game.resolve();
        game.resolve();

        assertThat(game.exile(BOB)).containsExactly("Phyrexian Hulk");
        assertThat(game.graveyard(BOB)).containsExactly("Regeneration");
        assertThat(game.battlefield(BOB)).containsExactly("Forest");
    }

    @CardTest(table = """
            Annul | {C}{C}{C}{C} | Rod of Ruin
            Annul | {C}{W}{W}    | Glorious Anthem
            Annul | {C}{C}       | Alpha Myr
            Annul |              | Ornithopter
            """)
    @Rule({"701.6a", "601.2c"})
    void annulCountersAnArtifactOrEnchantmentSpell(Scenario scenario, String card, String mana, String spell) {
        var game = scenario.player(ALICE, p -> p.hand(spell).mana(mana))
                .player(BOB, p -> p.hand("Annul").mana("{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, spell);
        game.pass();
        game.cast(BOB, "Annul", targeting(spell));
        assertThat(game.stack()).containsExactly("Annul", spell);
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly(spell);
        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Annul");
    }

    @CardTest("Annul")
    @Rule({"701.6a", "303.4a"})
    void annulCountersAnAuraSpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Holy Strength")
                                .battlefield("Grizzly Bears")
                                .mana("{W}"))
                .player(BOB, p -> p.hand("Annul").mana("{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Holy Strength", targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Annul", targeting("Holy Strength"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Holy Strength");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Annul")
    @Rule({"601.2c", "112.1"})
    void annulCannotTargetOtherSpellsOrPermanents(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Alpha Myr", "Shock")
                                .battlefield("Rod of Ruin")
                                .mana("{C}{C}{R}"))
                .player(BOB, p -> p.hand("Annul").mana("{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Alpha Myr", spending("{C}{C}"));
        game.cast(ALICE, "Shock", targeting(BOB));
        game.pass();
        game.assertIllegal("cannot choose Shock", () -> game.cast(BOB, "Annul", targeting("Shock")));
        game.assertIllegal("cannot choose Rod of Ruin", () -> game.cast(BOB, "Annul", targeting("Rod of Ruin")));
        game.cast(BOB, "Annul", targeting("Alpha Myr"));
        game.resolve();
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Alpha Myr", "Shock");
        assertThat(game.battlefield(ALICE)).containsExactly("Rod of Ruin");
    }

    @CardTest("Annul")
    @Rule("601.2c")
    void annulCannotTargetACreatureSpellThatIsNotAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Grizzly Bears").mana("{C}{G}"))
                .player(BOB, p -> p.hand("Annul").mana("{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears");
        game.pass();
        game.assertIllegal("no legal targets", () -> game.cast(BOB, "Annul", targeting("Grizzly Bears")));
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Grizzly Bears");
    }

    @CardTest("Terror")
    @Rule({"701.8a", "601.2c"})
    void terrorDestroysACreatureThatIsNeitherArtifactNorBlack(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Terror")
                                .battlefield("Swamp", "Dross Prowler")
                                .mana("{C}{B}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Alpha Myr", "Scathe Zombies", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Alpha Myr", () -> game.cast(ALICE, "Terror", targeting("Alpha Myr")));
        game.assertIllegal(
                "cannot choose Scathe Zombies", () -> game.cast(ALICE, "Terror", targeting("Scathe Zombies")));
        game.assertIllegal("cannot choose Dross Prowler", () -> game.cast(ALICE, "Terror", targeting("Dross Prowler")));
        game.assertIllegal("cannot choose Rod of Ruin", () -> game.cast(ALICE, "Terror", targeting("Rod of Ruin")));
        game.assertIllegal("cannot choose Swamp", () -> game.cast(ALICE, "Terror", targeting("Swamp")));
        game.cast(ALICE, "Terror", targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.events()).contains("Grizzly Bears is destroyed");
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Alpha Myr", "Scathe Zombies", "Rod of Ruin");
        assertThat(game.graveyard(ALICE)).containsExactly("Terror");
    }

    @CardTest("Terror")
    @Rule({"701.19c", "608.2c"})
    void terrorIgnoresRegeneration(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Terror").mana("{C}{B}"))
                .player(BOB, p -> p.battlefield("Horned Troll", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Terror", targeting("Horned Troll"));
        game.pass();
        game.activate(BOB, "Horned Troll", paying("Forest"));
        game.resolve();
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Horned Troll");
    }

    @CardTest("Terror")
    @Rule("601.2c")
    void terrorDestroysACreatureOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Terror").battlefield("Glory Seeker").mana("{C}{B}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Terror", targeting("Glory Seeker"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Glory Seeker", "Terror");
    }

    @CardTest("Tempest of Light")
    @Rule({"701.8a", "704.5m"})
    void tempestOfLightDestroysTheEnchantmentsOfEveryPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Tempest of Light")
                                .battlefield("Glorious Anthem", "Grizzly Bears", "Plains", "Rod of Ruin")
                                .mana("{C}{C}{W}"))
                .player(BOB, p -> p.battlefield("Mass Hysteria", "Hill Giant").attached("Pacifism", "Grizzly Bears"))
                .player(CAROL, p -> p.battlefield("Ivory Mask", "Alpha Myr"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Tempest of Light");
        game.resolve(by(BOB, ordering("Mass Hysteria", "Pacifism")));

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Glorious Anthem", "Tempest of Light");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Mass Hysteria", "Pacifism");
        assertThat(game.graveyard(CAROL)).containsExactly("Ivory Mask");
        assertThat(game.battlefield(ALICE)).containsExactly("Grizzly Bears", "Plains", "Rod of Ruin");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
        assertThat(game.battlefield(CAROL)).containsExactly("Alpha Myr");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.events()).contains("Glorious Anthem is destroyed", "Ivory Mask is destroyed");
    }

    @CardTest("Tempest of Light")
    @Rule("608.2c")
    void tempestOfLightResolvesWithoutEnchantments(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Tempest of Light")
                                .battlefield("Rod of Ruin")
                                .mana("{C}{C}{W}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, UPKEEP);

        game.pass();
        game.cast(ALICE, "Tempest of Light");
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Tempest of Light");
        assertThat(game.battlefield(ALICE)).containsExactly("Rod of Ruin");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    @CardTest(table = """
            Regress | Forest
            Regress | Rod of Ruin
            Regress | Grizzly Bears
            Regress | Glorious Anthem
            """)
    @Rule({"601.2c", "400.3"})
    void regressReturnsAnyPermanentToHand(Scenario scenario, String card, String target) {
        var game = scenario.player(ALICE, p -> p.hand("Regress").mana("{C}{C}{U}"))
                .player(BOB, p -> p.battlefield(target, "Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Regress", targeting(target));
        game.resolve();

        assertThat(game.hand(BOB)).containsExactly(target);
        assertThat(game.battlefield(BOB)).containsExactly("Mountain");
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Regress");
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Regress")
    @Rule({"601.2c", "115.1a"})
    void regressCannotTargetAPlayerOrASpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Regress").battlefield("Island").mana("{C}{C}{U}"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", targeting(ALICE));
        game.pass();
        game.assertIllegal("cannot choose Shock", () -> game.cast(ALICE, "Regress", targeting("Shock")));
        game.assertIllegal("cannot choose Bob", () -> game.cast(ALICE, "Regress", targeting(BOB)));
        game.cast(ALICE, "Regress", targeting("Island"));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Island");
        assertThat(game.stack()).containsExactly("Shock");
    }

    @CardTest("Regress")
    @Rule({"400.3", "108.3", "704.5m"})
    void regressReturnsAStolenPermanentToItsOwner(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Hill Giant"))
                .player(
                        BOB,
                        p -> p.attached("Confiscate", "Hill Giant")
                                .hand("Regress")
                                .mana("{C}{C}{U}"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB);

        game.cast(BOB, "Regress", targeting("Hill Giant"));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Hill Giant");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Regress", "Confiscate");
        assertThat(game.battlefield(BOB)).isEmpty();
    }

    @CardTest("Regress")
    @Rule({"111.7", "704.5d"})
    void regressMakesATokenCeaseToExist(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Raise the Alarm").mana("{C}{W}"))
                .player(BOB, p -> p.hand("Regress").mana("{C}{C}{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Raise the Alarm");
        game.resolve();
        game.pass();
        game.cast(BOB, "Regress", targeting("Soldier Token"));
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Soldier Token");
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Raise the Alarm");
    }

    @CardTest("Regress")
    @Rule({"400.7", "122.2"})
    void regressMakesThePermanentForgetItsCounters(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Battlegrowth", "Regress")
                                .battlefield("Grizzly Bears")
                                .mana("{G}{C}{C}{U}{C}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Battlegrowth", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
        game.cast(ALICE, "Regress", spending("{U}{C}{C}"), targeting("Grizzly Bears"));
        game.resolve();
        game.cast(ALICE, "Grizzly Bears");
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2).hasCounters(0, "+1/+1");
    }

    @CardTest("Barter in Blood")
    @Rule({"701.21a", "101.4"})
    void barterInBloodMakesEachPlayerSacrificeTwoCreaturesOfTheirChoice(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Barter in Blood")
                                .battlefield("Eager Cadet", "Grizzly Bears", "Hill Giant", "Swamp")
                                .mana("{C}{C}{B}{B}"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Horned Turtle", "Glory Seeker", "Forest", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Barter in Blood");
        game.resolve(
                by(ALICE, sacrificing("Eager Cadet", "Grizzly Bears")),
                by(BOB, sacrificing("Horned Turtle", "Glory Seeker")),
                by(ALICE, ordering("Eager Cadet", "Grizzly Bears")),
                by(BOB, ordering("Horned Turtle", "Glory Seeker")));

        assertThat(game.battlefield(ALICE)).containsExactly("Hill Giant", "Swamp");
        assertThat(game.battlefield(BOB)).containsExactly("Craw Wurm", "Forest", "Rod of Ruin");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Eager Cadet", "Grizzly Bears", "Barter in Blood");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Horned Turtle", "Glory Seeker");
    }

    @CardTest("Barter in Blood")
    @Rule("701.21a")
    void barterInBloodOnlyTakesCreaturesAndExactlyTwo(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Barter in Blood").mana("{C}{C}{B}{B}"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Horned Turtle", "Glory Seeker", "Forest", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Barter in Blood");
        game.assertIllegal("cannot choose Forest", () -> game.resolve(by(BOB, sacrificing("Craw Wurm", "Forest"))));
        game.assertIllegal(
                "cannot choose Rod of Ruin", () -> game.resolve(by(BOB, sacrificing("Craw Wurm", "Rod of Ruin"))));
        game.assertIllegal("must choose", () -> game.resolve(by(BOB, sacrificing("Craw Wurm"))));
        game.assertIllegal(
                "must choose", () -> game.resolve(by(BOB, sacrificing("Craw Wurm", "Horned Turtle", "Glory Seeker"))));
        game.resolve(
                by(BOB, sacrificing("Craw Wurm", "Horned Turtle")), by(BOB, ordering("Craw Wurm", "Horned Turtle")));

        assertThat(game.battlefield(BOB)).containsExactly("Glory Seeker", "Forest", "Rod of Ruin");
        assertThat(game.graveyard(ALICE)).containsExactly("Barter in Blood");
    }

    @CardTest("Barter in Blood")
    @Rule({"701.21a", "608.2d"})
    void barterInBloodTakesWhatAPlayerHasWhenTheyHaveFewerThanTwo(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Barter in Blood").battlefield("Swamp").mana("{C}{C}{B}{B}"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Forest"))
                .player(CAROL, p -> p.battlefield("Eager Cadet", "Glory Seeker", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Barter in Blood");
        game.resolve(by(CAROL, ordering("Eager Cadet", "Glory Seeker")));

        assertThat(game.battlefield(ALICE)).containsExactly("Swamp");
        assertThat(game.battlefield(BOB)).containsExactly("Forest");
        assertThat(game.battlefield(CAROL)).containsExactly("Rod of Ruin");
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.graveyard(CAROL)).containsExactlyInAnyOrder("Eager Cadet", "Glory Seeker");
    }

    @CardTest("Barter in Blood")
    @Rule({"701.21a", "702.11b", "115.1a"})
    void barterInBloodIsNotStoppedByHexproofOrRegeneration(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Barter in Blood").mana("{C}{C}{B}{B}"))
                .player(BOB, p -> p.battlefield("Plated Slagwurm", "Horned Troll", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Barter in Blood");
        game.pass();
        game.activate(BOB, "Horned Troll", paying("Forest"));
        game.resolve();
        game.resolve(by(BOB, ordering("Plated Slagwurm", "Horned Troll")));

        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Plated Slagwurm", "Horned Troll");
        assertThat(game.battlefield(BOB)).containsExactly("Forest");
        assertThat(game.events()).doesNotContain("Horned Troll is destroyed", "Plated Slagwurm is destroyed");
    }

    @CardTest("Barter in Blood")
    @Rule("307.1")
    void barterInBloodIsCastOnlyAtSorcerySpeed(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Barter in Blood").battlefield("4 Swamp"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(ALICE, UPKEEP);

        game.assertIllegal("cannot do this now", () -> game.cast(ALICE, "Barter in Blood", paying("4 Swamp")));
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.pass();
        game.assertIllegal("cannot do this now", () -> game.cast(ALICE, "Barter in Blood", paying("4 Swamp")));
        game.resolve();
        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, "Barter in Blood", paying("4 Swamp"));

        assertThat(game.stack()).containsExactly("Barter in Blood");
    }

    // Spells that change creatures

    @CardTest("Battlegrowth")
    @Rule({"122.1a", "613.4c"})
    void battlegrowthPutsACounterThatStays(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("2 Battlegrowth")
                                .battlefield("Grizzly Bears", "Glory Seeker", "Forest")
                                .mana("{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Battlegrowth", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasCounters(1, "+1/+1").hasPowerToughness(3, 3);
        assertThat(game.permanent("Glory Seeker")).hasCounters(0, "+1/+1").hasPowerToughness(2, 2);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasCounters(1, "+1/+1").hasPowerToughness(3, 3);

        game.pass();
        game.cast(ALICE, "Battlegrowth", paying("Forest"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasCounters(2, "+1/+1").hasPowerToughness(4, 4);
        assertThat(game.graveyard(ALICE)).containsExactly("Battlegrowth", "Battlegrowth");
    }

    @CardTest("Battlegrowth")
    @Rule("601.2c")
    void battlegrowthOnlyTargetsACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Battlegrowth")
                                .battlefield("Forest", "Rod of Ruin")
                                .mana("{G}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Forest", () -> game.cast(ALICE, "Battlegrowth", targeting("Forest")));
        game.assertIllegal(
                "cannot choose Rod of Ruin", () -> game.cast(ALICE, "Battlegrowth", targeting("Rod of Ruin")));
        game.assertIllegal("cannot choose Alice", () -> game.cast(ALICE, "Battlegrowth", targeting(ALICE)));
        game.cast(ALICE, "Battlegrowth", targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Hill Giant"))
                .hasCounters(1, "+1/+1")
                .hasPowerToughness(4, 4)
                .isControlledBy(BOB);
    }

    @CardTest("Battlegrowth")
    @Rule({"122.1a", "704.5g"})
    void battlegrowthSavesACreatureInCombat(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Battlegrowth").battlefield("Grizzly Bears#mine", "Forest"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#theirs"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("#mine"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("#theirs", "#mine"));
        game.cast(ALICE, "Battlegrowth", paying("Forest"), targeting("#mine"));
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears#theirs");
        assertThat(game.permanent("#mine")).hasDamage(2).hasPowerToughness(3, 3);
    }

    @CardTest("Battlegrowth")
    @Rule("608.2b")
    void battlegrowthDoesNothingIfItsTargetLeft(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Battlegrowth")
                                .battlefield("Grizzly Bears", "Glory Seeker")
                                .mana("{G}"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Battlegrowth", targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Shock", targeting("Grizzly Bears"));
        game.resolve();
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Battlegrowth");
        assertThat(game.permanent("Glory Seeker")).hasCounters(0, "+1/+1");
    }

    @CardTest("Fists of the Anvil")
    @Rule({"514.2", "613.4c"})
    void fistsOfTheAnvilGivesPowerUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Fists of the Anvil")
                                .battlefield("Grizzly Bears", "Glory Seeker")
                                .mana("{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Fists of the Anvil", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(6, 2).hasNoAbilities();
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(2, 2);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(14);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Fists of the Anvil")
    @Rule("601.2c")
    void fistsOfTheAnvilOnlyTargetsACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Fists of the Anvil")
                                .battlefield("Mountain", "Rod of Ruin")
                                .mana("{C}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Mountain", () -> game.cast(ALICE, "Fists of the Anvil", targeting("Mountain")));
        game.assertIllegal(
                "cannot choose Rod of Ruin", () -> game.cast(ALICE, "Fists of the Anvil", targeting("Rod of Ruin")));
        game.assertIllegal("cannot choose Bob", () -> game.cast(ALICE, "Fists of the Anvil", targeting(BOB)));
        game.cast(ALICE, "Fists of the Anvil", targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Hill Giant")).hasPowerToughness(7, 3);
    }

    @CardTest("Fists of the Anvil")
    @Rule({"613.4c", "704.5g"})
    void fistsOfTheAnvilDoesNotProtectTheCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Fists of the Anvil").battlefield("Grizzly Bears", "2 Mountain"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", "Grizzly Bears"));
        game.cast(ALICE, "Fists of the Anvil", paying("2 Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.permanent("Grizzly Bears")).hasDamage(1).hasPowerToughness(6, 2);
    }

    @CardTest("Predator's Strike")
    @Rule({"702.19b", "613.4c", "613.1f"})
    void predatorsStrikeMakesACreatureBiggerAndTrample(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Predator's Strike").battlefield("Grizzly Bears", "Glory Seeker", "2 Forest"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", "Grizzly Bears"));
        game.cast(ALICE, "Predator's Strike", paying("2 Forest"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears"))
                .hasPowerToughness(5, 5)
                .has("trample")
                .hasAbilities(1);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(2, 2).hasNoAbilities();
        game.advanceTo(COMBAT_DAMAGE, assigning("Grizzly Bears", to("Eager Cadet", 1), to("Bob", 4)));

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.permanent("Grizzly Bears")).hasDamage(1);
    }

    @CardTest("Predator's Strike")
    @Rule("514.2")
    void predatorsStrikeLastsUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Predator's Strike")
                                .battlefield("Grizzly Bears")
                                .mana("{C}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Predator's Strike", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(5, 5).has("trample");

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears"))
                .hasPowerToughness(2, 2)
                .doesNotHave("trample")
                .hasNoAbilities();
    }

    @CardTest("Predator's Strike")
    @Rule("601.2c")
    void predatorsStrikeOnlyTargetsACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Predator's Strike")
                                .battlefield("Forest", "Rod of Ruin")
                                .mana("{C}{G}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Forest", () -> game.cast(ALICE, "Predator's Strike", targeting("Forest")));
        game.assertIllegal(
                "cannot choose Rod of Ruin", () -> game.cast(ALICE, "Predator's Strike", targeting("Rod of Ruin")));
        game.cast(ALICE, "Predator's Strike", targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Hill Giant")).hasPowerToughness(6, 6).has("trample");
    }

    @CardTest("Predator's Strike")
    @Rule({"514.2", "704.5g"})
    void predatorsStrikeSavesACreatureFromDamageOnlyThisTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Predator's Strike")
                                .battlefield("Grizzly Bears")
                                .mana("{C}{G}"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Shock", targeting("Grizzly Bears"));
        game.pass();
        game.cast(ALICE, "Predator's Strike", targeting("Grizzly Bears"));
        game.resolve();
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasDamage(2).hasPowerToughness(5, 5);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0).hasPowerToughness(2, 2);
    }

    // Tokens

    @CardTest("Raise the Alarm")
    @Rule({"111.2", "111.3", "111.4"})
    void raiseTheAlarmCreatesTwoSoldiers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Raise the Alarm").mana("{C}{W}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Raise the Alarm");
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Soldier Token", "Soldier Token");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Soldier Token"))
                .hasPowerToughness(1, 1)
                .hasExactColors("white")
                .hasExactTypes("creature", "soldier")
                .hasNoAbilities()
                .isControlledBy(ALICE)
                .isUntapped();
        assertThat(game.graveyard(ALICE)).containsExactly("Raise the Alarm");
    }

    @CardTest("Raise the Alarm")
    @Rule({"302.6", "508.1a"})
    void raiseTheAlarmSoldiersAttackFromTheNextTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Raise the Alarm")
                                .battlefield("Grizzly Bears")
                                .mana("{C}{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Raise the Alarm");
        game.resolve();
        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Soldier Token")));

        game.advanceTo(ALICE, UPKEEP);
        game.advanceTo(DECLARE_ATTACKERS, attacking("2 Soldier Token"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest("Raise the Alarm")
    @Rule({"117.1a", "509.1a"})
    void raiseTheAlarmSoldiersBlockTheTurnTheyAreCreated(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Raise the Alarm").battlefield("2 Plains"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.pass();
        game.cast(ALICE, "Raise the Alarm", paying("2 Plains"));
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE, blocking("Soldier Token", "Hill Giant"));

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.battlefield(ALICE)).containsExactly("Plains", "Plains", "Soldier Token");
        assertThat(game.graveyard(ALICE)).containsExactly("Raise the Alarm");
        assertThat(game.permanent("Hill Giant")).hasDamage(1);
    }

    // Searching

    @CardTest(table = """
            Fabricate      | {C}{C}{U} | Rod of Ruin   | Alpha Myr     | Forest
            Sylvan Scrying | {C}{G}    | Forest        | Coastal Tower | Rod of Ruin
            """)
    @Rule({"701.23a", "701.20a", "701.24a"})
    void searchesForACardOfAType(
            Scenario scenario, String card, String mana, String found, String alsoLegal, String wrong) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card)
                                .library(wrong, "Shock", found, "Grizzly Bears", alsoLegal)
                                .mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.assertIllegal("cannot choose " + wrong + " for SEARCH", () -> game.resolve(finding(wrong)));
        game.assertIllegal("cannot choose Shock for SEARCH", () -> game.resolve(finding("Shock")));
        game.assertIllegal("cannot choose Grizzly Bears for SEARCH", () -> game.resolve(finding("Grizzly Bears")));
        game.assertIllegal("must choose from 0 to 1 for SEARCH, not 2", () -> game.resolve(finding(found, alsoLegal)));
        game.resolve(finding(found));

        assertThat(game.hand(ALICE)).containsExactly(found);
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder(wrong, "Shock", "Grizzly Bears", alsoLegal);
        assertThat(game.graveyard(ALICE)).containsExactly(card);
        assertThat(game.events()).contains(found + " is revealed", "Alice shuffles their library");
        assertThat(game.events()).doesNotContain(alsoLegal + " is revealed", "Shock is revealed");
        assertThat(game.battlefield(ALICE)).isEmpty();
    }

    @CardTest(table = """
            Fabricate      | {C}{C}{U} | Alpha Myr
            Sylvan Scrying | {C}{G}    | Coastal Tower
            """)
    @Rule("701.23a")
    void findsAnyCardOfTheType(Scenario scenario, String card, String mana, String found) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card)
                                .library("Shock", found, "Grizzly Bears")
                                .mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve(finding(found));

        assertThat(game.hand(ALICE)).containsExactly(found);
        assertThat(game.events()).contains(found + " is revealed");
    }

    @CardTest(table = """
            Fabricate      | {C}{C}{U} | Rod of Ruin
            Sylvan Scrying | {C}{G}    | Forest
            """)
    @Rule({"701.23b", "701.24a"})
    void mayFindNothing(Scenario scenario, String card, String mana, String present) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card)
                                .library("Shock", present, "Grizzly Bears")
                                .mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve(finding());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Shock", present, "Grizzly Bears");
        assertThat(game.events()).contains("Alice shuffles their library").doesNotContain(present + " is revealed");
        assertThat(game.graveyard(ALICE)).containsExactly(card);
    }

    @CardTest(table = """
            Fabricate      | {C}{C}{U}
            Sylvan Scrying | {C}{G}
            """)
    @Rule({"701.23b", "701.24a"})
    void findsNothingInALibraryWithoutSuchACard(Scenario scenario, String card, String mana) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card)
                                .library("Shock", "Grizzly Bears", "Glorious Anthem")
                                .mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Shock", "Grizzly Bears", "Glorious Anthem");
        assertThat(game.events()).contains("Alice shuffles their library");
    }

    @CardTest(table = """
            Fabricate      | {C}{C}{U} | Rod of Ruin | Alpha Myr
            Sylvan Scrying | {C}{G}    | Forest      | Coastal Tower
            """)
    @Rule({"701.23a", "109.5"})
    void searchesOnlyTheLibraryOfItsController(
            Scenario scenario, String card, String mana, String wanted, String inLibrary) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card)
                                .library("Shock", inLibrary)
                                .graveyard(wanted)
                                .mana(mana))
                .player(BOB, p -> p.library(wanted, "Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.assertIllegal("cannot choose " + wanted, () -> game.resolve(finding(wanted)));
        game.resolve(finding(inLibrary));

        assertThat(game.hand(ALICE)).containsExactly(inLibrary);
        assertThat(game.library(BOB)).containsExactly(wanted, "Shock");
        assertThat(game.graveyard(ALICE)).containsExactly(wanted, card);
    }

    @CardTest(table = """
            Fabricate      | {C}{C}{U}
            Sylvan Scrying | {C}{G}
            """)
    @Rule("307.1")
    void isCastOnlyAtSorcerySpeed(Scenario scenario, String card, String mana) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", targeting(ALICE));
        game.pass();
        game.assertIllegal("cannot do this now", () -> game.cast(ALICE, card));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly(card);
    }

    // Thirst for Knowledge

    @CardTest("Thirst for Knowledge")
    @Rule({"121.1", "118.12a", "701.9a"})
    void thirstForKnowledgeDrawsThreeAndDiscardsAnArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thirst for Knowledge", "Ornithopter", "Shock")
                                .library("Forest", "Island", "Swamp", "Mountain")
                                .mana("{C}{C}{U}"))
                .player(BOB, p -> p.hand("Plains").library("Plains", "Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thirst for Knowledge");
        game.resolve(accepting(), discarding("Ornithopter"));

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Shock", "Forest", "Island", "Swamp");
        assertThat(game.library(ALICE)).containsExactly("Mountain");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Ornithopter", "Thirst for Knowledge");
        assertThat(game.hand(BOB)).containsExactly("Plains");
        assertThat(game.library(BOB)).hasSize(2);
    }

    @CardTest("Thirst for Knowledge")
    @Rule({"118.12a", "701.9b"})
    void thirstForKnowledgeDiscardsTwoCardsWithoutAnArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thirst for Knowledge", "Shock")
                                .library("Forest", "Island", "Swamp", "Mountain")
                                .mana("{C}{C}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thirst for Knowledge");
        game.resolve(discarding("Shock", "Island"), ordering("Shock", "Island"));

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Forest", "Swamp");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Shock", "Island", "Thirst for Knowledge");
    }

    @CardTest("Thirst for Knowledge")
    @Rule("118.12a")
    void thirstForKnowledgeMayDiscardTwoCardsDespiteAnArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thirst for Knowledge", "Ornithopter", "Shock")
                                .library("Forest", "Island", "Swamp", "Mountain")
                                .mana("{C}{C}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thirst for Knowledge");
        game.resolve(declining(), discarding("Shock", "Forest"), ordering("Shock", "Forest"));

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Ornithopter", "Island", "Swamp");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Shock", "Forest", "Thirst for Knowledge");
    }

    @CardTest("Thirst for Knowledge")
    @Rule("118.12a")
    void thirstForKnowledgeMayDiscardTwoArtifacts(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thirst for Knowledge", "Ornithopter", "Alpha Myr")
                                .library("Forest", "Island", "Swamp", "Mountain")
                                .mana("{C}{C}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thirst for Knowledge");
        game.resolve(declining(), discarding("Ornithopter", "Alpha Myr"), ordering("Ornithopter", "Alpha Myr"));

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Forest", "Island", "Swamp");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Ornithopter", "Alpha Myr", "Thirst for Knowledge");
    }

    @CardTest("Thirst for Knowledge")
    @Rule({"118.12a", "608.2c"})
    void thirstForKnowledgeMayDiscardAnArtifactThatItDrew(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thirst for Knowledge", "Shock")
                                .library("Forest", "Rod of Ruin", "Swamp", "Mountain")
                                .mana("{C}{C}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thirst for Knowledge");
        game.resolve(accepting(), discarding("Rod of Ruin"));

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Shock", "Forest", "Swamp");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Rod of Ruin", "Thirst for Knowledge");
    }

    @CardTest("Thirst for Knowledge")
    @Rule({"118.12a", "701.9a"})
    void thirstForKnowledgeCannotDiscardOneCardThatIsNotAnArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thirst for Knowledge", "Ornithopter", "Shock")
                                .library("Forest", "Island", "Swamp", "Mountain")
                                .mana("{C}{C}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thirst for Knowledge");
        game.assertIllegal("cannot choose Shock", () -> game.resolve(accepting(), discarding("Shock")));
        game.assertIllegal("must choose", () -> game.resolve(declining(), discarding("Shock")));
        game.resolve(accepting(), discarding("Ornithopter"));

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Ornithopter", "Thirst for Knowledge");
    }

    @CardTest("Thirst for Knowledge")
    @Rule({"117.1a", "121.1"})
    void thirstForKnowledgeIsCastInTheTurnOfAnOpponent(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thirst for Knowledge")
                                .library("Rod of Ruin", "Island", "Swamp", "Mountain")
                                .mana("{C}{C}{U}"))
                .player(BOB)
                .startAt(BOB, UPKEEP);

        game.pass();
        game.cast(ALICE, "Thirst for Knowledge");
        game.resolve(accepting(), discarding("Rod of Ruin"));

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Island", "Swamp");
        assertThat(game.library(ALICE)).containsExactly("Mountain");
    }
}
