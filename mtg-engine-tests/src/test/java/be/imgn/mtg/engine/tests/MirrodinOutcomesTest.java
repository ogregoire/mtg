package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.finding;
import static be.imgn.mtg.engine.testing.Answers.modes;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.spending;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.x;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;
import be.imgn.mtg.engine.testing.TestGame;
import java.util.List;

/**
 * Cards of Mirrodin whose effect depends on what happened or on what a player could do: a cost that is reduced, an
 * instruction that replaces another one, a payment during the resolution, a number that is counted when the effect
 * applies, and abilities that trigger only for some events.
 */
class MirrodinOutcomesTest {
    private static final String SHUFFLE_OF_ALICE = "Alice shuffles their library";
    private static final String REIVER_DEMON_MANA = "{B}{B}{B}{B}{C}{C}{C}{C}";

    private static long count(List<String> names, String name) {
        return names.stream().filter(name::equals).count();
    }

    // ---------------------------------------------------------------- Auriok Steelshaper

    /** The player has exactly the printed cost in their pool: one mana stays. */
    @CardTest(table = """
            Auriok Steelshaper | Bonesplitter      | 1
            Auriok Steelshaper | Fireshrieker      | 2
            Auriok Steelshaper | Loxodon Warhammer | 3
            Auriok Steelshaper | Worldslayer       | 5
            """)
    @Rule({"118.7", "118.7a", "702.6a"})
    void auriokSteelshaperMakesEquipCostOneLess(Scenario scenario, String card, String equipment, int cost) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, equipment, "Grizzly Bears").mana("{C}".repeat(cost)))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, equipment, targeting("Grizzly Bears"));
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        game.resolve();

        assertThat(game.permanent(equipment)).isAttachedTo("Grizzly Bears");
    }

    /** A cost of {0} has nothing left to reduce: the player keeps their mana and gains none. */
    @CardTest("Auriok Steelshaper")
    @Rule({"118.7", "118.5"})
    void auriokSteelshaperLeavesAnEquipCostOfNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Auriok Steelshaper", "Lightning Greaves", "Grizzly Bears")
                                .mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Lightning Greaves", targeting("Grizzly Bears"));
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        game.resolve();

        assertThat(game.permanent("Lightning Greaves")).isAttachedTo("Grizzly Bears");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
    }

    @CardTest("Auriok Steelshaper")
    @Rule("118.7")
    void twoAuriokSteelshapersMakeEquipCostTwoLessButNotLessThanNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("2 Auriok Steelshaper", "Loxodon Warhammer", "Bonesplitter", "Grizzly Bears")
                                .mana("{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Loxodon Warhammer", targeting("Grizzly Bears"));
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}");
        game.resolve();
        game.activate(ALICE, "Bonesplitter", targeting("Grizzly Bears"));
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}");
        game.resolve();

        assertThat(game.permanent("Loxodon Warhammer")).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Bonesplitter")).isAttachedTo("Grizzly Bears");
    }

    /** The equip cost of Nightmare Lash is 3 life: there is no mana to reduce, and the life is paid in full. */
    @CardTest("Auriok Steelshaper")
    @Rule({"118.7a", "118.3b"})
    void auriokSteelshaperDoesNotReduceAnEquipCostOfLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Auriok Steelshaper", "Nightmare Lash", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nightmare Lash", targeting("Grizzly Bears"));
        assertThat(game.life(ALICE)).isEqualTo(17);
        game.resolve();

        assertThat(game.permanent("Nightmare Lash")).isAttachedTo("Grizzly Bears");
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    /** "Equip costs you pay": Bob pays his in full, whoever controls a Steelshaper. */
    @CardTest("Auriok Steelshaper")
    @Rule({"118.7", "702.6a"})
    void auriokSteelshaperDoesNotReduceTheEquipCostsOfAnOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Auriok Steelshaper"))
                .player(BOB, p -> p.battlefield("Loxodon Warhammer", "Grizzly Bears", "3 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot pay",
                () -> game.activate(BOB, "Loxodon Warhammer", paying("2 Forest"), targeting("Grizzly Bears")));
        game.activate(BOB, "Loxodon Warhammer", paying("3 Forest"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.permanent("Loxodon Warhammer")).isAttachedTo("Grizzly Bears");
        assertThat(count(game.battlefield(BOB), "Forest")).isEqualTo(3);
        assertThat(game.permanent("Forest")).isTapped();
    }

    /** Only equip costs: another activated ability and an Equipment spell keep their cost. */
    @CardTest("Auriok Steelshaper")
    @Rule({"118.7", "601.2h"})
    void auriokSteelshaperReducesNoOtherCost(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Auriok Steelshaper", "Rod of Ruin")
                                .hand("Bonesplitter")
                                .mana("{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Rod of Ruin", targeting(BOB)));
        game.cast(ALICE, "Bonesplitter");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        game.resolve();

        assertThat(game.battlefield(ALICE)).contains("Bonesplitter");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** Equipped, it raises itself and the other Soldiers and Knights of its controller, and nobody else. */
    @CardTest("Auriok Steelshaper")
    @Rule({"301.5", "611.3a", "613.4c"})
    void equippedAuriokSteelshaperRaisesTheSoldiersAndKnightsOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(
                                        "Auriok Steelshaper",
                                        "Glory Seeker",
                                        "Leonin Skyhunter",
                                        "Yotian Soldier",
                                        "Grizzly Bears")
                                .attached("Bonesplitter", "Auriok Steelshaper"))
                .player(BOB, p -> p.battlefield("Eager Cadet", "Skyhunter Patrol"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Auriok Steelshaper")).hasPowerToughness(4, 2);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Leonin Skyhunter")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Yotian Soldier")).hasPowerToughness(2, 5);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Eager Cadet")).hasPowerToughness(1, 1);
        assertThat(game.permanent("Skyhunter Patrol")).hasPowerToughness(2, 3);
    }

    /** The bonus follows the Equipment: on another Soldier it gives nothing, and it ends when the Equipment goes. */
    @CardTest("Auriok Steelshaper")
    @Rule({"301.5", "611.3a"})
    void auriokSteelshaperRaisesOnlyWhileItIsEquipped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Auriok Steelshaper", "Glory Seeker", "Leonin Skyhunter")
                                .attached("Leonin Scimitar", "Glory Seeker")
                                .hand("Shatter")
                                .mana("{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Auriok Steelshaper")).hasPowerToughness(1, 1);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Leonin Skyhunter")).hasPowerToughness(2, 2);

        game.activate(ALICE, "Leonin Scimitar", targeting("Auriok Steelshaper"));
        assertThat(game.mana(ALICE)).isEqualTo("{R}{C}");
        game.resolve();
        assertThat(game.permanent("Auriok Steelshaper")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Leonin Skyhunter")).hasPowerToughness(3, 3);

        game.cast(ALICE, "Shatter", targeting("Leonin Scimitar"));
        game.resolve();
        assertThat(game.permanent("Auriok Steelshaper")).hasPowerToughness(1, 1);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Leonin Skyhunter")).hasPowerToughness(2, 2);
    }

    /** One of two is equipped: each of them is a Soldier and gets +1/+1 once, from the equipped one. */
    @CardTest("Auriok Steelshaper")
    @Rule("611.3a")
    void equippedAuriokSteelshaperRaisesAnotherSteelshaperOnce(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Auriok Steelshaper#worn", "Auriok Steelshaper#bare")
                                .attached("Leonin Scimitar", "#worn"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("#worn")).hasPowerToughness(3, 3);
        assertThat(game.permanent("#bare")).hasPowerToughness(2, 2);
    }

    // ---------------------------------------------------------------- Molten Rain

    @CardTest("Molten Rain")
    @Rule({"205.4c", "701.8a"})
    void moltenRainDestroysABasicLandWithoutDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Molten Rain").mana("{C}{R}{R}"))
                .player(BOB, p -> p.battlefield("Forest", "Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Molten Rain", targeting("Forest"));
        game.resolve();

        assertThat(game.battlefield(BOB)).containsExactly("Island");
        assertThat(game.graveyard(BOB)).containsExactly("Forest");
        assertThat(game.graveyard(ALICE)).containsExactly("Molten Rain");
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** The land is in the graveyard when the question is asked: what it was on the battlefield answers it. */
    @CardTest(table = """
            Molten Rain | City of Brass
            Molten Rain | Coastal Tower
            Molten Rain | Stalking Stones
            Molten Rain | Glimmervoid
            Molten Rain | Blinkmoth Well
            """)
    @Rule({"205.4c", "608.2h", "120.3"})
    void moltenRainDeals2DamageToTheControllerOfANonbasicLand(Scenario scenario, String card, String land) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana("{C}{R}{R}"))
                .player(BOB, p -> p.battlefield(land, "Forest"))
                .player(CAROL, p -> p.battlefield("Salt Marsh"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Molten Rain", targeting(land));
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();

        assertThat(game.battlefield(BOB)).containsExactly("Forest");
        assertThat(game.graveyard(BOB)).containsExactly(land);
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(CAROL)).isEqualTo(20);
        assertThat(game.battlefield(CAROL)).containsExactly("Salt Marsh");
        assertThat(game.events()).contains("Molten Rain deals 2 damage to Bob");
    }

    /** The damage goes to the land's controller, also when that is the player who cast the spell. */
    @CardTest("Molten Rain")
    @Rule({"205.4c", "608.2h"})
    void moltenRainDamagesItsControllerForTheirOwnNonbasicLand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Molten Rain").battlefield("City of Brass").mana("{C}{R}{R}"))
                .player(BOB, p -> p.battlefield("Coastal Tower"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Molten Rain", targeting("City of Brass"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("City of Brass", "Molten Rain");
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.battlefield(BOB)).containsExactly("Coastal Tower");
    }

    /**
     * The ruling of 2021-03-19: a land that is a legal target and is not destroyed still costs its controller 2 life,
     * because the condition is about the land and not about its destruction.
     */
    @CardTest("Molten Rain")
    @Rule({"701.19a", "608.2c", "205.4c"})
    void moltenRainDamagesTheControllerOfANonbasicLandThatRegenerates(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Molten Rain")
                                .battlefield("Stalking Stones", "Loxodon Mender", "3 Mountain")
                                .mana("{C}{C}{C}{C}{C}{C}{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Stalking Stones: 2", spending("{C}{C}{C}{C}{C}{C}"));
        game.resolve();
        assertThat(game.permanent("Stalking Stones")).hasPowerToughness(3, 3);
        game.activate(ALICE, "Loxodon Mender", targeting("Stalking Stones"));
        game.resolve();
        assertThat(game.mana(ALICE)).isEmpty();

        game.cast(ALICE, "Molten Rain", paying("3 Mountain"), targeting("Stalking Stones"));
        game.resolve();

        assertThat(game.permanent("Stalking Stones")).isTapped().isControlledBy(ALICE);
        assertThat(game.graveyard(ALICE)).containsExactly("Molten Rain");
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** The ruling of 2021-03-19: with an illegal target, the spell does not resolve and no damage is dealt. */
    @CardTest("Molten Rain")
    @Rule({"608.2b", "702.16b"})
    void moltenRainDealsNoDamageWhenItsTargetBecameIllegal(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Molten Rain").mana("{C}{R}{R}"))
                .player(BOB, p -> p.battlefield("City of Brass", "2 Plains").hand("Razor Barrier"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Molten Rain", targeting("City of Brass"));
        game.pass();
        game.cast(BOB, "Razor Barrier", paying("2 Plains"), targeting("City of Brass"));
        game.resolve(choosing("2"), choosing("red"));
        assertThat(game.stack()).containsExactly("Molten Rain");
        game.resolve();

        assertThat(game.battlefield(BOB)).contains("City of Brass");
        assertThat(game.graveyard(ALICE)).containsExactly("Molten Rain");
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Molten Rain")
    @Rule("115.1a")
    void moltenRainTargetsOnlyALand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Molten Rain").mana("{C}{R}{R}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Spellbook", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Molten Rain", targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Molten Rain", targeting("Spellbook")));
        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Molten Rain", targeting(BOB)));
        game.cast(ALICE, "Molten Rain", targeting("Forest"));
    }

    // ---------------------------------------------------------------- Electrostatic Bolt

    /** An instant, cast here in the upkeep of the opponent. */
    @CardTest("Electrostatic Bolt")
    @Rule({"120.3", "304.1"})
    void electrostaticBoltDeals2DamageToACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Electrostatic Bolt").battlefield("Mountain"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears"))
                .startAt(BOB, UPKEEP);

        game.pass();
        game.cast(ALICE, "Electrostatic Bolt", paying("Mountain"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).containsExactly("Electrostatic Bolt");
        assertThat(game.events()).contains("Electrostatic Bolt deals 2 damage to Hill Giant");
    }

    /** "Instead": 4 damage, not 2 and then 4. A 4/6 survives it with exactly 4 damage. */
    @CardTest("Electrostatic Bolt")
    @Rule({"608.2c", "120.3"})
    void electrostaticBoltDeals4DamageToAnArtifactCreatureInstead(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Electrostatic Bolt").mana("{R}"))
                .player(BOB, p -> p.battlefield("Grid Monitor", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Electrostatic Bolt", targeting("Grid Monitor"));
        game.resolve();

        assertThat(game.permanent("Grid Monitor")).hasDamage(4);
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        assertThat(game.events())
                .contains("Electrostatic Bolt deals 4 damage to Grid Monitor")
                .doesNotContain("Electrostatic Bolt deals 2 damage to Grid Monitor");
    }

    /** Two creatures that are 1/4: the artifact one dies, the other one survives. */
    @CardTest("Electrostatic Bolt")
    @Rule({"608.2c", "704.5g"})
    void electrostaticBoltKillsAnArtifactCreatureWithToughness4Only(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("2 Electrostatic Bolt").mana("{R}{R}"))
                .player(BOB, p -> p.battlefield("Yotian Soldier", "Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Electrostatic Bolt", targeting("Yotian Soldier"));
        game.resolve();
        game.cast(ALICE, "Electrostatic Bolt", targeting("Horned Turtle"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Yotian Soldier");
        assertThat(game.permanent("Horned Turtle")).hasDamage(2);
    }

    /** A creature that carries an artifact is not an artifact creature. */
    @CardTest("Electrostatic Bolt")
    @Rule({"608.2c", "301.5"})
    void electrostaticBoltDeals2DamageToACreatureWithAnEquipment(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Electrostatic Bolt").mana("{R}"))
                .player(BOB, p -> p.battlefield("Horned Turtle").attached("Bonesplitter", "Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Electrostatic Bolt", targeting("Horned Turtle"));
        game.resolve();

        assertThat(game.permanent("Horned Turtle")).hasDamage(2).hasPowerToughness(3, 4);
        assertThat(game.permanent("Bonesplitter")).isAttachedTo("Horned Turtle");
    }

    /** What the creature is when the spell resolves counts: a land that became a 3/3 artifact creature dies. */
    @CardTest("Electrostatic Bolt")
    @Rule({"608.2h", "704.5g"})
    void electrostaticBoltDeals4DamageToALandThatBecameAnArtifactCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Electrostatic Bolt")
                                .battlefield("Stalking Stones")
                                .mana("{C}{C}{C}{C}{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "no legal targets", () -> game.cast(ALICE, "Electrostatic Bolt", targeting("Stalking Stones")));
        game.activate(ALICE, "Stalking Stones: 2", spending("{C}{C}{C}{C}{C}{C}"));
        game.resolve();
        game.cast(ALICE, "Electrostatic Bolt", targeting("Stalking Stones"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Stalking Stones", "Electrostatic Bolt");
        assertThat(game.events()).contains("Electrostatic Bolt deals 4 damage to Stalking Stones");
    }

    @CardTest("Electrostatic Bolt")
    @Rule("115.1a")
    void electrostaticBoltTargetsOnlyACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Electrostatic Bolt").mana("{R}"))
                .player(BOB, p -> p.battlefield("Spellbook", "Forest", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Electrostatic Bolt", targeting("Spellbook")));
        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Electrostatic Bolt", targeting("Forest")));
        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Electrostatic Bolt", targeting(BOB)));
        game.cast(ALICE, "Electrostatic Bolt", targeting("Ornithopter"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Ornithopter");
    }

    // ---------------------------------------------------------------- Wrench Mind

    /** The target player decides, and one artifact card is enough. */
    @CardTest("Wrench Mind")
    @Rule({"118.12a", "701.9b"})
    void wrenchMindLetsThePlayerDiscardOneArtifactCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Wrench Mind", "Spellbook", "Shock").mana("{B}{B}"))
                .player(BOB, p -> p.hand("Ornithopter", "Shock", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrench Mind", targeting(BOB));
        game.resolve(by(BOB, accepting()), by(BOB, discarding("Ornithopter")));

        assertThat(game.hand(BOB)).containsExactlyInAnyOrder("Shock", "Forest");
        assertThat(game.graveyard(BOB)).containsExactly("Ornithopter");
        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Spellbook", "Shock");
        assertThat(game.graveyard(ALICE)).containsExactly("Wrench Mind");
    }

    /** The card that replaces the two must be an artifact card. */
    @CardTest("Wrench Mind")
    @Rule("118.12a")
    void wrenchMindDoesNotAcceptACardThatIsNoArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Wrench Mind").mana("{B}{B}"))
                .player(BOB, p -> p.hand("Ornithopter", "Shock", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrench Mind", targeting(BOB));
        game.assertIllegal("cannot choose", () -> game.resolve(accepting(), discarding("Shock")));

        assertThat(game.hand(BOB)).hasSize(3);
    }

    /** The ruling of 2004-12-01: the player may keep the artifact card and discard two cards. */
    @CardTest("Wrench Mind")
    @Rule("118.12a")
    void wrenchMindLetsThePlayerDiscardTwoCardsDespiteAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Wrench Mind").mana("{B}{B}"))
                .player(BOB, p -> p.hand("Ornithopter", "Shock", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrench Mind", targeting(BOB));
        game.resolve(declining(), discarding("Shock", "Forest"), ordering("Shock", "Forest"));

        assertThat(game.hand(BOB)).containsExactly("Ornithopter");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Shock", "Forest");
    }

    /** The ruling of 2004-12-01: "If you really want to, you can discard two artifact cards." */
    @CardTest("Wrench Mind")
    @Rule("118.12a")
    void wrenchMindLetsThePlayerDiscardTwoArtifactCards(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Wrench Mind").mana("{B}{B}"))
                .player(BOB, p -> p.hand("Ornithopter", "Spellbook", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrench Mind", targeting(BOB));
        game.resolve(declining(), discarding("Ornithopter", "Spellbook"), ordering("Ornithopter", "Spellbook"));

        assertThat(game.hand(BOB)).containsExactly("Forest");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Ornithopter", "Spellbook");
    }

    /** Without an artifact card there is nothing to decide but which two cards. */
    @CardTest("Wrench Mind")
    @Rule({"118.12a", "118.3"})
    void wrenchMindMakesAPlayerWithoutArtifactCardDiscardTwoCards(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Wrench Mind").mana("{B}{B}"))
                .player(BOB, p -> p.hand("Grizzly Bears", "Shock", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrench Mind", targeting(BOB));
        game.resolve(discarding("Shock", "Grizzly Bears"), ordering("Shock", "Grizzly Bears"));

        assertThat(game.hand(BOB)).containsExactly("Forest");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Shock", "Grizzly Bears");
    }

    /** A player with one card that is no artifact discards it; a player without cards discards nothing. */
    @CardTest("Wrench Mind")
    @Rule("609.3")
    void wrenchMindTakesAsManyCardsAsThePlayerHas(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("2 Wrench Mind").mana("{B}{B}{B}{B}"))
                .player(BOB, p -> p.hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrench Mind", targeting(BOB));
        game.resolve();
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Shock");

        game.cast(ALICE, "Wrench Mind", targeting(BOB));
        game.resolve();
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
        assertThat(game.graveyard(ALICE)).containsExactly("Wrench Mind", "Wrench Mind");
    }

    /** "Target player" may be the one who casts it: the spell has left their hand by then. */
    @CardTest("Wrench Mind")
    @Rule({"115.1a", "118.12a"})
    void wrenchMindMayTargetItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Wrench Mind", "Spellbook", "Shock").mana("{B}{B}"))
                .player(BOB, p -> p.hand("Ornithopter", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrench Mind", targeting(ALICE));
        game.resolve(accepting(), discarding("Spellbook"));

        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Spellbook", "Wrench Mind");
        assertThat(game.hand(BOB)).containsExactlyInAnyOrder("Ornithopter", "Forest");
    }

    // ---------------------------------------------------------------- Rust Elemental

    /** The ruling of 2004-12-01: the sacrifice is not optional. Nobody is asked, and nothing else happens. */
    @CardTest("Rust Elemental")
    @Rule({"118.12", "701.21a"})
    void rustElementalSacrificesTheOnlyOtherArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rust Elemental", "Spellbook", "Grizzly Bears"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Rust Elemental");
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Rust Elemental", "Grizzly Bears");
        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook");
        assertThat(game.permanent("Rust Elemental")).isUntapped().hasPowerToughness(4, 4);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Rust Elemental")
    @Rule({"118.12", "118.3"})
    void rustElementalIsTappedAndCosts4LifeWithoutAnotherArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rust Elemental", "Grizzly Bears", "Forest"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Rust Elemental")).isUntapped();
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve();

        assertThat(game.permanent("Rust Elemental")).isTapped();
        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.battlefield(ALICE)).containsExactly("Rust Elemental", "Grizzly Bears", "Forest");
    }

    /** With several other artifacts, its controller chooses one, and it cannot be the Elemental itself. */
    @CardTest("Rust Elemental")
    @Rule({"118.12", "701.21a"})
    void rustElementalSacrificesOneOtherArtifactOfTheChoiceOfItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rust Elemental", "Spellbook", "Ornithopter"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.assertIllegal("cannot choose", () -> game.resolve(sacrificing("Rust Elemental")));
        game.assertIllegal("cannot choose", () -> game.resolve(sacrificing("Rod of Ruin")));
        game.resolve(sacrificing("Ornithopter"));

        assertThat(game.battlefield(ALICE)).containsExactly("Rust Elemental", "Spellbook");
        assertThat(game.graveyard(ALICE)).containsExactly("Ornithopter");
        assertThat(game.permanent("Rust Elemental")).isUntapped();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
    }

    /** An artifact of an opponent cannot be sacrificed: the Elemental is tapped and the life is lost. */
    @CardTest("Rust Elemental")
    @Rule({"701.21a", "118.12"})
    void rustElementalDoesNotTakeAnArtifactOfAnOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rust Elemental"))
                .player(BOB, p -> p.battlefield("Spellbook", "Ornithopter"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve();

        assertThat(game.battlefield(BOB)).containsExactly("Spellbook", "Ornithopter");
        assertThat(game.permanent("Rust Elemental")).isTapped();
        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** "Your upkeep": nothing in the upkeep of an opponent, and again in the next upkeep of its controller. */
    @CardTest("Rust Elemental")
    @Rule("503.1a")
    void rustElementalTriggersInEachUpkeepOfItsControllerOnly(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rust Elemental", "Spellbook"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(20);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Rust Elemental");
        game.resolve();
        assertThat(game.permanent("Rust Elemental")).isTapped();
        assertThat(game.life(ALICE)).isEqualTo(16);
    }

    /**
     * Each of two Rust Elementals is another artifact for the other one. The first ability sacrifices the other
     * Elemental; the ability of that one still resolves, and the Elemental that is left is another artifact than its
     * source.
     */
    @CardTest("Rust Elemental")
    @Rule({"113.7a", "608.2h", "118.12"})
    void twoRustElementalsSacrificeEachOther(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rust Elemental#first", "Rust Elemental#second", "Forest"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP, ordering("#first", "#second"));
        assertThat(game.stack()).hasSize(2);
        game.resolve();
        assertThat(game.battlefield(ALICE)).hasSize(2).contains("Forest");
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Forest");
        assertThat(game.graveyard(ALICE)).hasSize(2);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** The Elemental left the battlefield: it cannot be tapped, and its controller still loses 4 life. */
    @CardTest("Rust Elemental")
    @Rule({"113.7a", "609.3", "118.12"})
    void rustElementalThatLeftStillCosts4Life(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rust Elemental"))
                .player(BOB, p -> p.hand("Dark Banishing").battlefield("3 Swamp"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.pass();
        game.cast(BOB, "Dark Banishing", paying("3 Swamp"), targeting("Rust Elemental"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Rust Elemental");
        assertThat(game.stack()).containsExactly("ability of Rust Elemental");
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Rust Elemental")
    @Rule("702.9b")
    void rustElementalFlies(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rust Elemental"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Giant Spider"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Rust Elemental")).has("flying").hasPowerToughness(4, 4);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Rust Elemental"));
        game.assertIllegal(
                "block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Rust Elemental")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Giant Spider", "Rust Elemental"));

        assertThat(game.permanent("Giant Spider")).isBlocking();
    }

    // ---------------------------------------------------------------- Arc-Slogger

    /** The ten cards are exiled when the ability is activated, from the top, and the damage comes when it resolves. */
    @CardTest("Arc-Slogger")
    @Rule({"602.2b", "601.2h", "120.3"})
    void arcSloggerExilesTheTopTenCardsAndDeals2Damage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Arc-Slogger")
                                .library("10 Island", "Mountain", "Swamp")
                                .mana("{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Arc-Slogger")).hasPowerToughness(4, 5);
        game.activate(ALICE, "Arc-Slogger", targeting(BOB));
        assertThat(game.exile(ALICE)).hasSize(10).containsOnly("Island");
        assertThat(game.library(ALICE)).containsExactly("Mountain", "Swamp");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.permanent("Arc-Slogger")).isUntapped();
        assertThat(game.events()).contains("Arc-Slogger deals 2 damage to Bob");
    }

    /** Nine cards cannot pay a cost of ten, and none of them is exiled. */
    @CardTest("Arc-Slogger")
    @Rule({"118.3", "601.2h"})
    void arcSloggerNeedsTenCardsInTheLibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Arc-Slogger").library("9 Island").mana("{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot exile", () -> game.activate(ALICE, "Arc-Slogger", targeting(BOB)));

        assertThat(game.library(ALICE)).hasSize(9);
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.mana(ALICE)).isEqualTo("{R}");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** It does not tap: with twenty cards it works twice, on a creature and on a player, and empties the library. */
    @CardTest("Arc-Slogger")
    @Rule({"602.2b", "118.3"})
    void arcSloggerWorksTwiceWithTwentyCards(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Arc-Slogger").mana("{R}{R}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Arc-Slogger", targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.library(ALICE)).hasSize(10);

        game.activate(ALICE, "Arc-Slogger", targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.library(ALICE)).isEmpty();
        assertThat(game.exile(ALICE)).hasSize(20);
        assertThat(game.winner()).isEmpty();

        game.assertIllegal("cannot exile", () -> game.activate(ALICE, "Arc-Slogger", targeting(BOB)));
        assertThat(game.mana(ALICE)).isEqualTo("{R}");
    }

    @CardTest("Arc-Slogger")
    @Rule({"118.3", "601.2h"})
    void arcSloggerNeedsRedMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Arc-Slogger").mana("{G}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Arc-Slogger", targeting(BOB)));

        assertThat(game.library(ALICE)).hasSize(20);
        assertThat(game.exile(ALICE)).isEmpty();
    }

    /** The cards are a cost: they stay exiled when the ability does not resolve for want of a legal target. */
    @CardTest("Arc-Slogger")
    @Rule({"608.2b", "702.16b", "601.2h"})
    void arcSloggerKeepsItsCostWhenTheTargetBecameIllegal(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Arc-Slogger").mana("{R}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "2 Plains").hand("Razor Barrier"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Arc-Slogger", targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Razor Barrier", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve(choosing("2"), choosing("red"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.exile(ALICE)).hasSize(10);
        assertThat(game.library(ALICE)).hasSize(10);
        assertThat(game.stack()).isEmpty();
    }

    // ---------------------------------------------------------------- Taj-Nar Swordsmith

    private static TestGame tajNarSwordsmith(Scenario scenario, String... library) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Taj-Nar Swordsmith")
                                .battlefield("3 Plains")
                                .library(library)
                                .mana("{C}{C}{C}{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, "Taj-Nar Swordsmith");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Taj-Nar Swordsmith");
        assertThat(game.permanent("Plains")).isUntapped();
        return game;
    }

    /** X is chosen and paid while the ability resolves, and the Equipment arrives attached to nothing. */
    @CardTest("Taj-Nar Swordsmith")
    @Rule({"107.3f", "118.12", "608.2g", "701.23a"})
    void tajNarSwordsmithPaysXAndFindsAnEquipment(Scenario scenario) {
        var game = tajNarSwordsmith(scenario, "Forest", "Bonesplitter", "Loxodon Warhammer", "Island");

        game.resolve(accepting(), x(1), paying("Plains"), finding("Bonesplitter"));

        assertThat(game.permanent("Bonesplitter")).isControlledBy(ALICE).isNotAttached();
        assertThat(game.permanent("Taj-Nar Swordsmith")).hasPowerToughness(2, 3);
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Forest", "Loxodon Warhammer", "Island");
        assertThat(game.battlefield(ALICE).stream().filter("Plains"::equals)).hasSize(3);
        assertThat(game.events()).contains(SHUFFLE_OF_ALICE);
        assertThat(game.stack()).isEmpty();
    }

    /** "Mana value X or less": X = 3 finds a card of mana value 3 or of mana value 1. */
    @CardTest(table = """
            Taj-Nar Swordsmith | Loxodon Warhammer
            Taj-Nar Swordsmith | Bonesplitter
            """)
    @Rule({"107.3f", "202.3"})
    void tajNarSwordsmithFindsAnEquipmentOfManaValueXOrLess(Scenario scenario, String card, String equipment) {
        var game = tajNarSwordsmith(scenario, "Forest", "Bonesplitter", "Loxodon Warhammer", "Worldslayer");

        game.resolve(accepting(), x(3), paying("3 Plains"), finding(equipment));

        assertThat(game.permanent(equipment)).isControlledBy(ALICE).isNotAttached();
        assertThat(game.permanent(card)).isControlledBy(ALICE);
        assertThat(game.library(ALICE)).hasSize(3).doesNotContain(equipment);
    }

    /** A mana value above X, and a card that is no Equipment, cannot be found. */
    @CardTest(table = """
            Taj-Nar Swordsmith | Loxodon Warhammer
            Taj-Nar Swordsmith | Spellbook
            Taj-Nar Swordsmith | Ornithopter
            Taj-Nar Swordsmith | Forest
            """)
    @Rule({"107.3f", "701.23a"})
    void tajNarSwordsmithDoesNotFindAnotherCard(Scenario scenario, String card, String other) {
        var game =
                tajNarSwordsmith(scenario, "Bonesplitter", "Forest", "Loxodon Warhammer", "Spellbook", "Ornithopter");

        game.assertIllegal(
                "cannot choose " + other, () -> game.resolve(accepting(), x(2), paying("2 Plains"), finding(other)));

        assertThat(game.library(ALICE)).hasSize(5);
        assertThat(game.stack()).containsExactly("ability of " + card);
    }

    /** The player who declines pays nothing, does not search and does not shuffle. */
    @CardTest("Taj-Nar Swordsmith")
    @Rule("118.12")
    void tajNarSwordsmithDoesNothingWhenItsControllerDeclines(Scenario scenario) {
        var game = tajNarSwordsmith(scenario, "Forest", "Bonesplitter", "Island");

        game.resolve(declining());

        assertThat(game.library(ALICE)).containsExactly("Forest", "Bonesplitter", "Island");
        assertThat(game.events()).doesNotContain(SHUFFLE_OF_ALICE);
        assertThat(game.battlefield(ALICE)).containsExactly("Plains", "Plains", "Plains", "Taj-Nar Swordsmith");
        assertThat(game.permanent("Plains")).isUntapped();
    }

    /** Paying {0} is paying: the player searches, finds no Equipment of mana value 0, and shuffles. */
    @CardTest("Taj-Nar Swordsmith")
    @Rule({"118.3a", "118.12", "701.23b"})
    void tajNarSwordsmithSearchesAndShufflesForXEqualTo0(Scenario scenario) {
        var game = tajNarSwordsmith(scenario, "Forest", "Bonesplitter", "Island");

        // No card of the library can be found, so there is nothing to choose.
        game.resolve(accepting(), x(0));

        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Forest", "Bonesplitter", "Island");
        assertThat(game.events()).contains(SHUFFLE_OF_ALICE);
        assertThat(game.permanent("Plains")).isUntapped();
    }

    /** The player may find nothing although an Equipment is there; the mana stays paid. */
    @CardTest("Taj-Nar Swordsmith")
    @Rule("701.23b")
    void tajNarSwordsmithMayFindNothing(Scenario scenario) {
        var game = tajNarSwordsmith(scenario, "Forest", "Bonesplitter", "Island");

        game.resolve(accepting(), x(1), paying("Plains"), finding());

        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Forest", "Bonesplitter", "Island");
        assertThat(game.events()).contains(SHUFFLE_OF_ALICE);
        assertThat(game.battlefield(ALICE).stream().filter("Plains"::equals)).hasSize(3);
    }

    @CardTest("Taj-Nar Swordsmith")
    @Rule({"118.3", "107.3f"})
    void tajNarSwordsmithCannotPayMoreThanItsControllerHas(Scenario scenario) {
        var game = tajNarSwordsmith(scenario, "Forest", "Worldslayer", "Island");

        game.assertIllegal(
                "cannot pay", () -> game.resolve(accepting(), x(5), paying("3 Plains"), finding("Worldslayer")));

        assertThat(game.library(ALICE)).containsExactly("Forest", "Worldslayer", "Island");
        assertThat(game.permanent("Plains")).isUntapped();
    }

    // ---------------------------------------------------------------- Promise of Power

    @CardTest("Promise of Power")
    @Rule({"700.2a", "121.1", "119.3"})
    void promiseOfPowerDrawsFiveCardsAndCosts5Life(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Promise of Power", "Shock")
                                .library("Forest", "Island", "Swamp", "Mountain", "Plains", "Spellbook")
                                .mana("{C}{C}{B}{B}{B}"))
                .player(BOB, p -> p.hand("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Promise of Power", modes(1));
        game.resolve();

        assertThat(game.hand(ALICE))
                .containsExactlyInAnyOrder("Shock", "Forest", "Island", "Swamp", "Mountain", "Plains");
        assertThat(game.library(ALICE)).containsExactly("Spellbook");
        assertThat(game.life(ALICE)).isEqualTo(15);
        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.hand(BOB)).containsExactly("Forest");
    }

    /**
     * The rulings of 2004: X is counted when the spell resolves, when the spell is no longer in the hand, and the token
     * keeps that size when the hand changes.
     */
    @CardTest("Promise of Power")
    @Rule({"107.3c", "608.2h", "111.1"})
    void promiseOfPowerCreatesADemonOfTheSizeOfTheHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Promise of Power", "Forest", "Shock", "Spellbook")
                                .mana("{C}{C}{B}{B}{B}"))
                .player(BOB, p -> p.hand("5 Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Promise of Power", modes(2));
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Demon Token");
        assertThat(game.permanent("Demon Token"))
                .hasPowerToughness(3, 3)
                .hasExactColors("black")
                .hasExactTypes("creature", "demon")
                .has("flying")
                .isControlledBy(ALICE);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.hand(ALICE)).hasSize(3);

        game.play(ALICE, "Forest");
        game.cast(ALICE, "Spellbook");
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.permanent("Demon Token")).hasPowerToughness(3, 3);
    }

    /** The ruling of 2004-12-01: entwined, the five cards are drawn first and count for the Demon. */
    @CardTest("Promise of Power")
    @Rule({"702.42a", "702.42b", "608.2c"})
    void promiseOfPowerEntwinedCountsTheFiveCardsThatItDrew(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Promise of Power", "Shock", "Spellbook")
                                .library("Forest", "Island", "Swamp", "Mountain", "Plains", "Hill Giant")
                                .mana("{C}{C}{B}{B}{B}{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Promise of Power", modes(1, 2));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.hand(ALICE)).hasSize(7);
        assertThat(game.life(ALICE)).isEqualTo(15);
        assertThat(game.permanent("Demon Token")).hasPowerToughness(7, 7).has("flying");
        assertThat(game.library(ALICE)).containsExactly("Hill Giant");
    }

    /** With an empty hand the token is 0/0 and is put into the graveyard at once, where it ceases to exist. */
    @CardTest("Promise of Power")
    @Rule({"704.5f", "111.7"})
    void promiseOfPowerCreatesADemonThatDiesWithAnEmptyHand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Promise of Power").mana("{C}{C}{B}{B}{B}"))
                .player(BOB, p -> p.hand("3 Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Promise of Power", modes(2));
        game.resolve();

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Promise of Power");
    }

    @CardTest("Promise of Power")
    @Rule({"702.42a", "601.2h", "118.3"})
    void promiseOfPowerCannotHaveBothModesWithoutTheEntwineCost(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Promise of Power").mana("{C}{C}{B}{B}{B}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.cast(ALICE, "Promise of Power", modes(1, 2)));

        assertThat(game.hand(ALICE)).containsExactly("Promise of Power");
    }

    // ---------------------------------------------------------------- Lightning Coils

    @CardTest("Lightning Coils")
    @Rule({"700.4", "603.2"})
    void lightningCoilsGetsACounterWhenACreatureOfItsControllerDies(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lightning Coils", "Grizzly Bears", "Hill Giant")
                                .hand("Shock")
                                .mana("{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Lightning Coils");
        assertThat(game.permanent("Lightning Coils")).hasCounters(0, "charge");
        game.resolve();

        assertThat(game.permanent("Lightning Coils")).hasCounters(1, "charge");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Shock");
    }

    /** Creatures that die together give a counter each; the creature of an opponent gives none. */
    @CardTest("Lightning Coils")
    @Rule({"603.2", "603.10a"})
    void lightningCoilsGetsACounterForEachCreatureThatDiesTogether(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lightning Coils", "Grizzly Bears", "Hill Giant", "Ornithopter")
                                .hand("Wrath of God")
                                .mana("{C}{C}{W}{W}"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Wind Drake"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrath of God");
        game.resolve(
                by(ALICE, ordering("Grizzly Bears", "Hill Giant", "Ornithopter")),
                by(BOB, ordering("Craw Wurm", "Wind Drake")),
                by(ALICE, ordering("1", "2", "3")));
        assertThat(game.stack()).hasSize(3);
        game.resolveStack();

        assertThat(game.permanent("Lightning Coils")).hasCounters(3, "charge");
        assertThat(game.battlefield(BOB)).isEmpty();
    }

    /** Not a creature of an opponent, not a token, not an artifact that is no creature, not a creature that leaves. */
    @CardTest("Lightning Coils")
    @Rule({"700.4", "111.1"})
    void lightningCoilsGetsNoCounterForAnythingElse(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lightning Coils", "Grizzly Bears", "Spellbook")
                                .hand("Raise the Alarm", "2 Shock", "Shatter", "Unsummon")
                                .mana("{C}{W}{R}{R}{C}{R}{U}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Raise the Alarm", spending("{W}{C}"));
        game.resolve();
        assertThat(count(game.battlefield(ALICE), "Soldier Token")).isEqualTo(2);
        game.cast(ALICE, "Shock", spending("{R}"), targeting("Soldier Token"));
        game.resolve();
        assertThat(count(game.battlefield(ALICE), "Soldier Token")).isEqualTo(1);
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Shock", spending("{R}"), targeting("Eager Cadet"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Shatter", spending("{R}{C}"), targeting("Spellbook"));
        game.resolve();
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Unsummon", spending("{U}"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.stack()).isEmpty();

        assertThat(game.permanent("Lightning Coils")).hasCounters(0, "charge");
    }

    private static TestGame lightningCoilsInUpkeep(Scenario scenario, int counters) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lightning Coils", "Grizzly Bears", "2 Mountain")
                                .hand("Shatter")
                                .counters("Lightning Coils", counters, "charge"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, END);
        game.advanceTo(ALICE, UPKEEP);
        return game;
    }

    /** All the counters are removed, and there are as many tokens as counters, five or more. */
    @CardTest(table = """
            Lightning Coils | 5
            Lightning Coils | 7
            """)
    @Rule({"603.4", "111.1", "122.1"})
    void lightningCoilsTurnsItsCountersIntoElementals(Scenario scenario, String card, int counters) {
        var game = lightningCoilsInUpkeep(scenario, counters);
        assertThat(game.stack()).containsExactly("ability of " + card);
        assertThat(game.permanent(card)).hasCounters(counters, "charge");
        game.resolve();

        assertThat(game.permanent(card)).hasCounters(0, "charge");
        assertThat(count(game.battlefield(ALICE), "Elemental Token")).isEqualTo(counters);
        assertThat(game.permanent("Elemental Token"))
                .hasPowerToughness(3, 1)
                .hasExactColors("red")
                .hasExactTypes("creature", "elemental")
                .has("haste")
                .isControlledBy(ALICE);
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    /** The intervening "if": four counters are not enough, and they stay. */
    @CardTest("Lightning Coils")
    @Rule("603.4")
    void lightningCoilsDoesNotTriggerWithFourCounters(Scenario scenario) {
        var game = lightningCoilsInUpkeep(scenario, 4);

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Lightning Coils")).hasCounters(4, "charge");
        assertThat(game.battlefield(ALICE)).doesNotContain("Elemental Token");
    }

    /** "Your upkeep": nothing happens in the upkeep of an opponent. */
    @CardTest("Lightning Coils")
    @Rule("503.1a")
    void lightningCoilsDoesNotTriggerInTheUpkeepOfAnOpponent(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Lightning Coils").counters("Lightning Coils", 5, "charge"))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Lightning Coils")).hasCounters(5, "charge");
    }

    /**
     * The tokens have haste and attack in the turn in which they arrive. They are exiled when the end step of that turn
     * begins, not before, and nothing else is: exile is not death, so the Coils gets no counter either.
     */
    @CardTest("Lightning Coils")
    @Rule({"603.7a", "603.7b", "702.10b", "513.1"})
    void lightningCoilsExilesItsTokensAtTheBeginningOfTheNextEndStep(Scenario scenario) {
        var game = lightningCoilsInUpkeep(scenario, 5);
        game.resolve();

        game.advanceTo(DECLARE_ATTACKERS, attacking("Elemental Token"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(count(game.battlefield(ALICE), "Elemental Token")).isEqualTo(5);

        game.advanceTo(ALICE, END);
        assertThat(game.stack()).hasSize(1);
        assertThat(count(game.battlefield(ALICE), "Elemental Token")).isEqualTo(5);
        game.resolve();

        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder("Lightning Coils", "Grizzly Bears", "Mountain", "Mountain");
        assertThat(game.permanent("Lightning Coils")).hasCounters(0, "charge");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
        assertThat(game.stack()).isEmpty();
    }

    /** The delayed ability was created when the tokens were: it exiles them although the Coils has left. */
    @CardTest("Lightning Coils")
    @Rule({"603.7a", "603.7c", "113.7a"})
    void lightningCoilsThatLeftStillHasItsTokensExiled(Scenario scenario) {
        var game = lightningCoilsInUpkeep(scenario, 5);
        game.resolve();

        game.cast(ALICE, "Shatter", paying("2 Mountain"), targeting("Lightning Coils"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Lightning Coils", "Shatter");
        assertThat(count(game.battlefield(ALICE), "Elemental Token")).isEqualTo(5);

        game.advanceTo(ALICE, END);
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Mountain", "Mountain");
    }

    /**
     * "You control" is who controlled the creature when it died, not who owns it: a creature taken with Grab the Reins
     * and sacrificed gives a counter to the Coils of the player who took it, and none to its owner's.
     */
    @CardTest("Lightning Coils")
    @Rule({"603.10a", "700.4", "110.2"})
    void lightningCoilsCountsACreatureThatItsControllerTookFromAnOpponent(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lightning Coils#taker", "7 Mountain")
                                .hand("Grab the Reins"))
                .player(BOB, p -> p.battlefield("Lightning Coils#owner", "Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grab the Reins", modes(1, 2), paying("7 Mountain"), targeting("Craw Wurm"), targeting(BOB));
        game.resolve(sacrificing("Craw Wurm"));
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.stack()).hasSize(1);
        game.resolve();

        assertThat(game.permanent("#taker")).hasCounters(1, "charge");
        assertThat(game.permanent("#owner")).hasCounters(0, "charge");
        assertThat(game.life(BOB)).isEqualTo(14);
    }

    /** A token that dies before the end step gives the Coils no counter, and the other tokens are still exiled. */
    @CardTest("Lightning Coils")
    @Rule({"603.7c", "700.4"})
    void lightningCoilsGetsNoCounterForItsOwnTokenThatDies(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Lightning Coils").counters("Lightning Coils", 5, "charge"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(BOB, END);
        game.advanceTo(ALICE, UPKEEP);
        game.resolve();

        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Elemental Token"));
        game.resolve();
        assertThat(count(game.battlefield(ALICE), "Elemental Token")).isEqualTo(4);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(ALICE, END);
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Lightning Coils");
        assertThat(game.permanent("Lightning Coils")).hasCounters(0, "charge");
    }

    // ---------------------------------------------------------------- Grab the Reins

    /** The creature attacks at once, and goes back, without haste, when the turn ends. */
    @CardTest("Grab the Reins")
    @Rule({"700.2a", "702.10b", "514.2", "611.2a"})
    void grabTheReinsTakesACreatureWithHasteUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Grab the Reins").mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grab the Reins", modes(1), targeting("Hill Giant"));
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB);
        game.resolve();
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE).has("haste");
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB).doesNotHave("haste");
        assertThat(game.graveyard(ALICE)).containsExactly("Grab the Reins");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB).doesNotHave("haste");
    }

    /**
     * The ruling of 2004-12-01: the target of the damage is chosen when the spell is cast, the creature when it
     * resolves, among the creatures that its controller controls.
     */
    @CardTest("Grab the Reins")
    @Rule({"701.21a", "608.2h", "601.2c"})
    void grabTheReinsSacrificesACreatureAndDealsItsPower(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Grab the Reins")
                                .battlefield("Craw Wurm", "Grizzly Bears")
                                .mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grab the Reins", modes(2), targeting(BOB));
        assertThat(game.battlefield(ALICE)).containsExactly("Craw Wurm", "Grizzly Bears");
        game.assertIllegal("cannot choose", () -> game.resolve(sacrificing("Hill Giant")));
        game.resolve(sacrificing("Craw Wurm"));

        assertThat(game.battlefield(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Craw Wurm", "Grab the Reins");
        assertThat(game.life(BOB)).isEqualTo(14);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB).hasDamage(0);
        assertThat(game.events()).contains("Grab the Reins deals 6 damage to Bob");
    }

    /** "Any target": the damage may go to a creature. */
    @CardTest("Grab the Reins")
    @Rule({"701.21a", "120.3"})
    void grabTheReinsDealsThePowerToACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Grab the Reins")
                                .battlefield("Grizzly Bears")
                                .mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grab the Reins", modes(2), targeting("Hill Giant"));
        game.resolve(sacrificing("Grizzly Bears"));

        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** The creature is in the graveyard when the damage is dealt: its power is the one that it had last. */
    @CardTest("Grab the Reins")
    @Rule({"608.2h", "113.7a"})
    void grabTheReinsUsesThePowerThatTheCreatureHadOnTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Grab the Reins")
                                .battlefield("Grizzly Bears")
                                .attached("Bonesplitter", "Grizzly Bears")
                                .mana("{C}{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 2);
        game.cast(ALICE, "Grab the Reins", modes(2), targeting(BOB));
        game.resolve(sacrificing("Grizzly Bears"));

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.permanent("Bonesplitter")).isNotAttached();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Grab the Reins");
    }

    /** The ruling of 2004-12-01: without a creature to sacrifice, the spell deals no damage. */
    @CardTest("Grab the Reins")
    @Rule({"609.3", "701.21a"})
    void grabTheReinsDealsNoDamageWithoutACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Grab the Reins").mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grab the Reins", modes(2), targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
        assertThat(game.graveyard(ALICE)).containsExactly("Grab the Reins");
    }

    /** The ruling of 2004-12-01: the sacrifice is not optional. The only creature goes, without a question. */
    @CardTest("Grab the Reins")
    @Rule("701.21a")
    void grabTheReinsSacrificesTheOnlyCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Grab the Reins").battlefield("Serra Angel").mana("{C}{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grab the Reins", modes(2), targeting(BOB));
        game.resolve();

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(16);
    }

    /**
     * The ruling of 2004-12-01: entwined, the creature that was just taken can be sacrificed. It goes to the graveyard
     * of its owner.
     */
    @CardTest("Grab the Reins")
    @Rule({"702.42a", "702.42b", "701.21a", "608.2c"})
    void grabTheReinsEntwinedSacrificesTheCreatureThatItTook(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Grab the Reins").battlefield("7 Mountain"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grab the Reins", modes(1, 2), paying("7 Mountain"), targeting("Craw Wurm"), targeting(BOB));
        game.assertIllegal("cannot choose", () -> game.resolve(sacrificing("Grizzly Bears")));
        game.resolve(sacrificing("Craw Wurm"));

        assertThat(game.life(BOB)).isEqualTo(14);
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.graveyard(ALICE)).containsExactly("Grab the Reins");
        assertThat(game.battlefield(ALICE)).hasSize(7).containsOnly("Mountain");
    }

    /** Entwined, another creature may be sacrificed: the one that was taken stays until the turn ends. */
    @CardTest("Grab the Reins")
    @Rule({"702.42b", "514.2"})
    void grabTheReinsEntwinedMaySacrificeAnotherCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Grab the Reins").battlefield("Grizzly Bears", "7 Mountain"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grab the Reins", modes(1, 2), paying("7 Mountain"), targeting("Craw Wurm"), targeting(BOB));
        game.resolve(sacrificing("Grizzly Bears"));

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.permanent("Craw Wurm")).isControlledBy(ALICE).has("haste");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Grab the Reins");

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Craw Wurm")).isControlledBy(BOB).doesNotHave("haste");
    }

    @CardTest("Grab the Reins")
    @Rule({"702.42a", "601.2h", "118.3"})
    void grabTheReinsCannotHaveBothModesWithoutTheEntwineCost(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Grab the Reins").mana("{C}{C}{C}{R}{C}{C}"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot pay",
                () -> game.cast(ALICE, "Grab the Reins", modes(1, 2), targeting("Craw Wurm"), targeting(BOB)));

        assertThat(game.hand(ALICE)).containsExactly("Grab the Reins");
    }

    // ---------------------------------------------------------------- Razor Barrier

    /** The protection is chosen when the spell resolves: the spell that it answers loses its target. */
    @CardTest("Razor Barrier")
    @Rule({"702.16b", "608.2b"})
    void razorBarrierProtectsFromTheChosenColor(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Razor Barrier").battlefield("Grizzly Bears", "Hill Giant", "2 Plains"))
                .player(BOB, p -> p.hand("2 Shock").battlefield("2 Mountain"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.pass();
        game.cast(ALICE, "Razor Barrier", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve(choosing("2"), choosing("red"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
        game.assertIllegal(
                "cannot choose", () -> game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears")));
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
    }

    /** One quality only: protection from blue does not stop a red spell. */
    @CardTest("Razor Barrier")
    @Rule("702.16b")
    void razorBarrierProtectsFromNothingElse(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Razor Barrier").battlefield("Grizzly Bears", "2 Plains"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain", "Rod of Ruin", "3 Island"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.pass();
        game.cast(ALICE, "Razor Barrier", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve(choosing("2"), choosing("blue"));
        game.activate(BOB, "Rod of Ruin", paying("3 Island"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasDamage(1);
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Razor Barrier");
    }

    /** It lasts until end of turn. */
    @CardTest("Razor Barrier")
    @Rule({"514.2", "611.2a"})
    void razorBarrierLastsUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Razor Barrier").battlefield("Grizzly Bears", "2 Plains"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Razor Barrier", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve(choosing("2"), choosing("red"));
        game.pass();
        game.assertIllegal(
                "cannot choose", () -> game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears")));

        game.advanceTo(BOB, UPKEEP);
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Razor Barrier");
    }

    /** Protection from red prevents the combat damage of a red creature, and lets the blocker deal its own. */
    @CardTest("Razor Barrier")
    @Rule({"702.16e", "510.2"})
    void razorBarrierPreventsTheDamageOfASourceOfTheChosenColor(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Razor Barrier").battlefield("Grizzly Bears", "2 Plains"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.pass();
        game.cast(ALICE, "Razor Barrier", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve(choosing("2"), choosing("red"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Hill Giant"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** Protection from white: a white Aura falls off, and an Aura of another colour stays. */
    @CardTest("Razor Barrier")
    @Rule({"702.16c", "704.5m"})
    void razorBarrierMakesAnAuraOfTheChosenColorFallOff(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Razor Barrier")
                                .battlefield("Grizzly Bears", "2 Plains")
                                .attached("Holy Strength", "Grizzly Bears")
                                .attached("Regeneration", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 4);
        game.cast(ALICE, "Razor Barrier", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve(choosing("2"), choosing("white"));

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Holy Strength", "Razor Barrier");
        assertThat(game.permanent("Regeneration")).isAttachedTo("Grizzly Bears");
    }

    /**
     * Protection from artifacts: an Equipment becomes unattached and stays on the battlefield, it cannot be attached
     * again, and the ability of an artifact cannot target the creature.
     */
    @CardTest("Razor Barrier")
    @Rule({"702.16b", "702.16d", "704.5n"})
    void razorBarrierProtectsFromArtifacts(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Razor Barrier")
                                .battlefield("Grizzly Bears", "Hill Giant", "3 Plains")
                                .attached("Bonesplitter", "Grizzly Bears"))
                .player(
                        BOB,
                        p -> p.battlefield("Rod of Ruin", "3 Island", "Mountain")
                                .hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Razor Barrier", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve(choosing("1"));

        assertThat(game.permanent("Bonesplitter")).isNotAttached().isControlledBy(ALICE);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        game.assertIllegal(
                "cannot choose",
                () -> game.activate(ALICE, "Bonesplitter", paying("Plains"), targeting("Grizzly Bears")));
        game.pass();
        game.assertIllegal(
                "cannot choose",
                () -> game.activate(BOB, "Rod of Ruin", paying("3 Island"), targeting("Grizzly Bears")));
        game.activate(BOB, "Rod of Ruin", paying("3 Island"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasDamage(1);

        // Protection from artifacts is not protection from a colour: a red spell still reaches the creature.
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Razor Barrier");
    }

    /** Protection from artifacts: an artifact creature cannot block the creature, another creature can. */
    @CardTest("Razor Barrier")
    @Rule({"702.16f", "509.1b"})
    void razorBarrierKeepsArtifactCreaturesFromBlocking(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Razor Barrier").battlefield("Grizzly Bears", "2 Plains"))
                .player(BOB, p -> p.battlefield("Yotian Soldier", "Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Razor Barrier", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve(choosing("1"));
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.assertIllegal(
                "block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Yotian Soldier", "Grizzly Bears")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Grizzly Bears"));

        assertThat(game.permanent("Horned Turtle")).isBlocking();
    }

    /** "Target permanent you control": any kind of permanent, and none of an opponent. */
    @CardTest("Razor Barrier")
    @Rule({"115.1a", "702.16b", "608.2b"})
    void razorBarrierTargetsAnyPermanentOfItsControllerOnly(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Razor Barrier").battlefield("Spellbook", "2 Plains"))
                .player(BOB, p -> p.hand("Shatter").battlefield("2 Mountain", "Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Spellbook"));
        game.pass();
        game.assertIllegal(
                "cannot choose",
                () -> game.cast(ALICE, "Razor Barrier", paying("2 Plains"), targeting("Grizzly Bears")));
        game.assertIllegal(
                "cannot choose", () -> game.cast(ALICE, "Razor Barrier", paying("2 Plains"), targeting(ALICE)));
        game.cast(ALICE, "Razor Barrier", paying("2 Plains"), targeting("Spellbook"));
        game.resolve(choosing("2"), choosing("red"));
        game.resolve();

        assertThat(game.battlefield(ALICE)).contains("Spellbook");
        assertThat(game.graveyard(BOB)).containsExactly("Shatter");
    }

    // ---------------------------------------------------------------- Reiver Demon

    /** Every player's creatures that are neither artifact nor black, and not the Demon, which is black. */
    @CardTest("Reiver Demon")
    @Rule({"603.4", "603.6a", "701.8a"})
    void reiverDemonCastFromTheHandDestroysNonartifactNonblackCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Reiver Demon")
                                .battlefield("Grizzly Bears", "Scathe Zombies", "Yotian Soldier", "Swamp")
                                .mana(REIVER_DEMON_MANA))
                .player(BOB, p -> p.battlefield("Hill Giant", "Drudge Skeletons", "Ornithopter", "Spellbook"))
                .player(CAROL, p -> p.battlefield("Serra Angel", "Dusk Imp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Reiver Demon");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Reiver Demon");
        assertThat(game.battlefield(BOB)).contains("Hill Giant");
        game.resolve();

        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder("Reiver Demon", "Scathe Zombies", "Yotian Soldier", "Swamp");
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactlyInAnyOrder("Drudge Skeletons", "Ornithopter", "Spellbook");
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.battlefield(CAROL)).containsExactly("Dusk Imp");
        assertThat(game.graveyard(CAROL)).containsExactly("Serra Angel");
        assertThat(game.permanent("Reiver Demon")).hasPowerToughness(6, 6).has("flying");
    }

    /** "They can't be regenerated": the shield of Horned Troll is not used. */
    @CardTest("Reiver Demon")
    @Rule({"701.19c", "608.2c"})
    void reiverDemonDestroysACreatureThatWouldRegenerate(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Reiver Demon").mana(REIVER_DEMON_MANA))
                .player(BOB, p -> p.battlefield("Horned Troll", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Reiver Demon");
        game.resolve();
        game.pass();
        game.activate(BOB, "Horned Troll", paying("Forest"));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Reiver Demon");
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Horned Troll");
        assertThat(game.battlefield(BOB)).containsExactly("Forest");
    }

    /** Put onto the battlefield from the hand without being cast: the ability does not trigger. */
    @CardTest("Reiver Demon")
    @Rule("603.4")
    void reiverDemonPutOntoTheBattlefieldFromTheHandDestroysNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Reiver Demon").battlefield("Elvish Piper", "Forest", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Elvish Piper", paying("Forest"));
        game.resolve(accepting(), choosing("Reiver Demon"));

        assertThat(game.permanent("Reiver Demon")).isControlledBy(ALICE);
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder("Elvish Piper", "Forest", "Grizzly Bears", "Reiver Demon");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    /** Returned from the graveyard by a spell: it was not cast, and the ability does not trigger. */
    @CardTest("Reiver Demon")
    @Rule({"603.4", "400.7"})
    void reiverDemonReturnedFromTheGraveyardDestroysNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Zombify")
                                .graveyard("Reiver Demon")
                                .battlefield("Grizzly Bears")
                                .mana("{C}{C}{C}{B}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Zombify", targeting("Reiver Demon"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Reiver Demon");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    /**
     * A Demon that was cast from the hand, died and came back is a new object: it does not remember that it was cast,
     * and destroys nothing the second time.
     */
    @CardTest("Reiver Demon")
    @Rule({"400.7", "603.4"})
    void reiverDemonThatWasCastAndCameBackDestroysNothingTheSecondTime(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Reiver Demon", "Wrath of God", "Zombify", "Grizzly Bears")
                                .mana(REIVER_DEMON_MANA + "{W}{W}{W}{W}" + "{G}{G}" + "{B}{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Reiver Demon", spending(REIVER_DEMON_MANA));
        game.resolveStack();
        assertThat(game.battlefield(BOB)).isEmpty();
        game.cast(ALICE, "Wrath of God", spending("{W}{W}{W}{W}"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Reiver Demon", "Wrath of God");

        game.cast(ALICE, "Grizzly Bears", spending("{G}{G}"));
        game.resolve();
        game.cast(ALICE, "Zombify", targeting("Reiver Demon"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears", "Reiver Demon");
    }

    /** A Demon spell that is countered never enters. */
    @CardTest("Reiver Demon")
    @Rule({"603.6a", "701.6a"})
    void reiverDemonThatIsCounteredDestroysNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Reiver Demon").battlefield("Grizzly Bears").mana(REIVER_DEMON_MANA))
                .player(BOB, p -> p.hand("Remove Soul").battlefield("Hill Giant", "2 Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Reiver Demon");
        game.pass();
        game.cast(BOB, "Remove Soul", paying("2 Island"), targeting("Reiver Demon"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Reiver Demon");
        assertThat(game.battlefield(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).contains("Hill Giant");
    }

    // ---------------------------------------------------------------- Lumengrid Augur

    /** The artifact card untaps the Augur, which can then be used again in the same turn. */
    @CardTest("Lumengrid Augur")
    @Rule({"608.2c", "701.9b", "701.26b"})
    void lumengridAugurUntapsWhenAnArtifactCardIsDiscarded(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lumengrid Augur")
                                .hand("Ornithopter")
                                .library("Forest", "Island", "Swamp")
                                .mana("{C}{C}"))
                .player(BOB, p -> p.hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Lumengrid Augur")).hasPowerToughness(2, 2);
        game.activate(ALICE, "Lumengrid Augur", targeting(ALICE));
        assertThat(game.permanent("Lumengrid Augur")).isTapped();
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        game.resolve(discarding("Ornithopter"));
        assertThat(game.permanent("Lumengrid Augur")).isUntapped();
        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.graveyard(ALICE)).containsExactly("Ornithopter");

        game.activate(ALICE, "Lumengrid Augur", targeting(ALICE));
        game.resolve(discarding("Forest"));
        assertThat(game.permanent("Lumengrid Augur")).isTapped();
        assertThat(game.hand(ALICE)).containsExactly("Island");
        assertThat(game.library(ALICE)).containsExactly("Swamp");
        assertThat(game.hand(BOB)).containsExactly("Shock");
    }

    /** The card is drawn first: an artifact card that was just drawn can be the one that is discarded. */
    @CardTest("Lumengrid Augur")
    @Rule({"608.2c", "121.1"})
    void lumengridAugurUntapsForAnArtifactCardThatWasJustDrawn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lumengrid Augur")
                                .library("Spellbook", "Island")
                                .mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Lumengrid Augur", targeting(ALICE));
        game.resolve();

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook");
        assertThat(game.permanent("Lumengrid Augur")).isUntapped();
    }

    /** The target player draws and chooses; an artifact card of theirs untaps the Augur of its controller. */
    @CardTest(table = """
            Lumengrid Augur | Ornithopter | untapped
            Lumengrid Augur | Shock       | tapped
            """)
    @Rule({"701.9b", "608.2c"})
    void lumengridAugurLooksAtTheCardOfTheTargetPlayer(Scenario scenario, String card, String discarded, String state) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card)
                                .hand("Spellbook")
                                .library("Rod of Ruin")
                                .mana("{C}"))
                .player(BOB, p -> p.hand("Ornithopter", "Shock").library("Forest", "Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, targeting(BOB));
        game.resolve(by(BOB, discarding(discarded)));

        assertThat(game.hand(BOB)).hasSize(2).contains("Forest").doesNotContain(discarded);
        assertThat(game.graveyard(BOB)).containsExactly(discarded);
        assertThat(game.library(BOB)).containsExactly("Island");
        assertThat(game.hand(ALICE)).containsExactly("Spellbook");
        assertThat(game.library(ALICE)).containsExactly("Rod of Ruin");
        if ("tapped".equals(state)) {
            assertThat(game.permanent(card)).isTapped();
        } else {
            assertThat(game.permanent(card)).isUntapped();
        }
    }

    @CardTest("Lumengrid Augur")
    @Rule("118.3")
    void lumengridAugurNeedsItsManaAndToBeUntapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lumengrid Augur#ready")
                                .tapped("Lumengrid Augur#used")
                                .mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("already tapped", () -> game.activate(ALICE, "#used", targeting(BOB)));
        game.activate(ALICE, "#ready", targeting(ALICE));
        game.resolve(discarding("Plains"));
        assertThat(game.permanent("#ready")).isTapped();
        assertThat(game.permanent("#used")).isTapped();
    }

    @CardTest("Lumengrid Augur")
    @Rule({"118.3", "601.2h"})
    void lumengridAugurCannotBeUsedWithoutMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Lumengrid Augur"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Lumengrid Augur", targeting(ALICE)));

        assertThat(game.permanent("Lumengrid Augur")).isUntapped();
        assertThat(game.library(ALICE)).hasSize(20);
    }

    // ---------------------------------------------------------------- Psychogenic Probe

    @CardTest("Psychogenic Probe")
    @Rule({"701.24a", "603.2"})
    void psychogenicProbeDeals2DamageToThePlayerWhoShuffles(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Psychogenic Probe")
                                .hand("Rampant Growth")
                                .library("Island", "Forest")
                                .mana("{C}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Rampant Growth");
        game.resolve(finding("Forest"));
        assertThat(game.stack()).containsExactly("ability of Psychogenic Probe");
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.events()).contains("Psychogenic Probe deals 2 damage to Alice");
    }

    /** "A player": an opponent who shuffles because of their own spell is dealt the damage. */
    @CardTest("Psychogenic Probe")
    @Rule({"701.24a", "603.2"})
    void psychogenicProbeDamagesAnOpponentWhoShuffles(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Psychogenic Probe"))
                .player(
                        BOB,
                        p -> p.hand("Diabolic Tutor")
                                .library("Island", "Forest")
                                .mana("{C}{C}{B}{B}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Diabolic Tutor");
        game.resolve(finding("Island"));
        assertThat(game.stack()).containsExactly("ability of Psychogenic Probe");
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.hand(BOB)).containsExactly("Island");
    }

    /** "That player" is the one who shuffles, not the one whose spell it is. */
    @CardTest("Psychogenic Probe")
    @Rule({"701.24a", "608.2h"})
    void psychogenicProbeDamagesThePlayerWhoShufflesForTheSpellOfAnother(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Psychogenic Probe").hand("Bribery").mana("{U}{U}{U}{U}{U}"))
                .player(BOB, p -> p.library("Island", "Hill Giant", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Bribery", targeting(BOB));
        game.resolve(finding("Hill Giant"));
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
        assertThat(game.stack()).containsExactly("ability of Psychogenic Probe");
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** Every player shuffles: the ability triggers once for each of them. */
    @CardTest("Psychogenic Probe")
    @Rule({"701.24a", "603.2"})
    void psychogenicProbeDamagesEachPlayerWhoShuffles(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Psychogenic Probe")
                                .hand("Temporal Cascade", "Forest")
                                .mana("{C}{C}{C}{C}{C}{U}{U}"))
                .player(BOB, p -> p.hand("Island").graveyard("Shock"))
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Temporal Cascade", modes(1));
        game.resolve(ordering("1", "2", "3"));
        assertThat(game.stack()).hasSize(3);
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(CAROL)).isEqualTo(18);
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.library(BOB)).hasSize(22);
    }

    /** The ruling of 2009-02-01: an empty library is shuffled too. Here an ability causes it. */
    @CardTest("Psychogenic Probe")
    @Rule({"701.24e", "603.2"})
    void psychogenicProbeTriggersForAnAbilityAndAnEmptyLibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Psychogenic Probe", "Myr Mindservant")
                                .library()
                                .mana("{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Myr Mindservant");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Psychogenic Probe");
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** Each Probe triggers, whoever controls it. */
    @CardTest("Psychogenic Probe")
    @Rule({"603.2", "603.3b"})
    void twoPsychogenicProbesDeal2DamageEach(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Psychogenic Probe", "Myr Mindservant")
                                .mana("{C}{C}"))
                .player(BOB, p -> p.battlefield("Psychogenic Probe"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Myr Mindservant");
        game.resolve();
        assertThat(game.stack()).hasSize(2);
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** No shuffle, no damage: a search that is declined, and a card that is drawn. */
    @CardTest("Psychogenic Probe")
    @Rule({"701.24a", "118.12"})
    void psychogenicProbeDoesNotTriggerWithoutAShuffle(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Psychogenic Probe", "Lumengrid Augur", "Plains")
                                .hand("Taj-Nar Swordsmith")
                                .library("Bonesplitter", "Forest", "Island")
                                .mana("{C}{C}{C}{W}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Taj-Nar Swordsmith", spending("{W}{C}{C}{C}"));
        game.resolve();
        game.resolve(declining());
        assertThat(game.stack()).isEmpty();
        game.activate(ALICE, "Lumengrid Augur", targeting(ALICE));
        game.resolve(discarding("Bonesplitter"));
        assertThat(game.stack()).isEmpty();

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.events()).doesNotContain(SHUFFLE_OF_ALICE);
    }

    /** A search of Taj-Nar Swordsmith that finds nothing still shuffles, and still costs 2 life. */
    @CardTest("Psychogenic Probe")
    @Rule({"701.24a", "701.23b"})
    void psychogenicProbeTriggersForAShuffleAfterASearchThatFoundNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Psychogenic Probe")
                                .hand("Taj-Nar Swordsmith")
                                .library("Forest", "Island")
                                .mana("{C}{C}{C}{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Taj-Nar Swordsmith");
        game.resolve();
        game.resolve(accepting(), x(0));
        assertThat(game.stack()).containsExactly("ability of Psychogenic Probe");
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(18);
    }
}
