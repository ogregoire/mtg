package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.keeping;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.to;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.BEGINNING_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.Answer;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;
import be.imgn.mtg.engine.testing.TestGame;

/** The Equipment of Mirrodin: what the equip ability and rule 301.5 say for each of them, then what each one does. */
class MirrodinEquipmentTest {
    private static final String NOT_NOW_OR_NOT_YOURS = "this player, zone or time";

    /** Every Equipment of this class, with the generic mana of its equip cost. Nightmare Lash costs life instead. */
    private static final String EQUIPMENT = """
            Bonesplitter         | 1
            Leonin Scimitar      | 1
            Slagwurm Armor       | 3
            Vulshok Battlegear   | 3
            Neurok Hoversail     | 2
            Fireshrieker         | 2
            Loxodon Warhammer    | 3
            Lightning Greaves    | 0
            Empyrial Plate       | 2
            Nightmare Lash       | 0
            Golem-Skin Gauntlets | 2
            Viridian Longbow     | 3
            Vulshok Gauntlets    | 3
            Vorrac Battlehorns   | 1
            Mask of Memory       | 1
            Worldslayer          | 5
            Sword of Kaldra      | 4
            Dead-Iron Sledge     | 2
            """;

    /** The answers of an equip ability that is paid with lands. */
    private static Answer[] equipping(int cost, String land, String target) {
        if (cost == 0) {
            return new Answer[] {targeting(target)};
        }
        return new Answer[] {paying(cost == 1 ? land : cost + " " + land), targeting(target)};
    }

    private static void assertUnattached(TestGame game, String equipment) {
        assertThat(game.permanent(equipment).toString()).doesNotContain("attached to");
    }

    // Equip, for every Equipment

    @CardTest(table = EQUIPMENT)
    @Rule({"702.6a", "602.5d", "307.1"})
    void equipOnlyAsASorcery(Scenario scenario, String card, int cost) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, "Grizzly Bears", "Hill Giant", "12 Mountain")
                                .hand("Shock"))
                .player(BOB)
                .startAt(ALICE, UPKEEP);

        // Not outside a main phase.
        game.assertIllegal(
                NOT_NOW_OR_NOT_YOURS, () -> game.activate(ALICE, card, equipping(cost, "Mountain", "Grizzly Bears")));

        // Not while something is on the stack.
        game.advanceTo(PRECOMBAT_MAIN);
        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.assertIllegal(
                NOT_NOW_OR_NOT_YOURS, () -> game.activate(ALICE, card, equipping(cost, "Mountain", "Grizzly Bears")));
        game.resolve();

        game.activate(ALICE, card, equipping(cost, "Mountain", "Grizzly Bears"));
        assertThat(game.stack()).containsExactly("ability of " + card);
        assertUnattached(game, card);
        game.resolve();
        assertThat(game.permanent(card)).isAttachedTo("Grizzly Bears").isControlledBy(ALICE);

        // Not during combat.
        game.advanceTo(BEGINNING_OF_COMBAT);
        game.assertIllegal(
                NOT_NOW_OR_NOT_YOURS, () -> game.activate(ALICE, card, equipping(cost, "Mountain", "Hill Giant")));

        // Not on the turn of another player.
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.pass();
        game.assertIllegal(
                NOT_NOW_OR_NOT_YOURS, () -> game.activate(ALICE, card, equipping(cost, "Mountain", "Hill Giant")));
        assertThat(game.permanent(card)).isAttachedTo("Grizzly Bears");
    }

    @CardTest(table = EQUIPMENT)
    @Rule({"702.6a", "301.5", "301.5c", "115.1"})
    void equipTargetsOnlyACreatureYouControl(Scenario scenario, String card, int cost) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(card, "Grizzly Bears", "Rod of Ruin", "Forest", "6 Mountain"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        // Not the creature of another player, not an artifact, not a land, not itself.
        for (var target : new String[] {"Hill Giant", "Rod of Ruin", "Forest", card}) {
            game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, equipping(cost, "Mountain", target)));
        }
        assertUnattached(game, card);

        game.activate(ALICE, card, equipping(cost, "Mountain", "Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent(card)).isAttachedTo("Grizzly Bears");
    }

    /** The cost is paid when the ability is activated, and the Equipment moves when it resolves. */
    @CardTest(table = EQUIPMENT)
    @Rule({"702.6a", "301.5c", "602.2b", "701.3c"})
    void equipMovesToAnotherCreature(Scenario scenario, String card, int cost) {
        var game = scenario.player(ALICE, p -> {
                    p.battlefield("Grizzly Bears", "Hill Giant").attached(card, "Grizzly Bears");
                    if (cost > 0) {
                        p.mana("{C}".repeat(cost));
                    }
                })
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).isAttachedTo("Grizzly Bears");

        game.activate(ALICE, card, targeting("Hill Giant"));
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent(card)).isAttachedTo("Grizzly Bears");

        game.resolve();
        assertThat(game.permanent(card)).isAttachedTo("Hill Giant").isControlledBy(ALICE);
        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Hill Giant", card);
    }

    @CardTest(table = """
            Bonesplitter         | 1
            Leonin Scimitar      | 1
            Slagwurm Armor       | 3
            Vulshok Battlegear   | 3
            Neurok Hoversail     | 2
            Fireshrieker         | 2
            Loxodon Warhammer    | 3
            Empyrial Plate       | 2
            Golem-Skin Gauntlets | 2
            Viridian Longbow     | 3
            Vulshok Gauntlets    | 3
            Vorrac Battlehorns   | 1
            Mask of Memory       | 1
            Worldslayer          | 5
            Sword of Kaldra      | 4
            Dead-Iron Sledge     | 2
            """)
    @Rule({"118.3", "602.2b"})
    void equipNeedsAllItsMana(Scenario scenario, String card, int cost) {
        var game = scenario.player(ALICE, p -> {
                    p.battlefield(card, "Grizzly Bears");
                    if (cost > 1) {
                        p.mana("{C}".repeat(cost - 1));
                    }
                })
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card, targeting("Grizzly Bears")));
        assertUnattached(game, card);
    }

    /** The creature is destroyed by a spell that targets nothing: the Equipment stays, attached to nothing. */
    @CardTest(table = EQUIPMENT)
    @Rule({"301.5c", "704.5n"})
    void staysOnTheBattlefieldWhenItsCreatureLeaves(Scenario scenario, String card, int cost) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Wrath of God")
                                .battlefield("Grizzly Bears")
                                .mana("{W}{W}{W}{W}")
                                .attached(card, "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrath of God");
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Wrath of God");
        assertThat(game.battlefield(ALICE)).containsExactly(card);
        assertThat(game.permanent(card)).isControlledBy(ALICE);
        assertUnattached(game, card);
    }

    /** Bob controls the creature: the Equipment stays on it, and stays Alice's, who alone can move it. */
    @CardTest(table = EQUIPMENT)
    @Rule({"301.5d", "301.5b"})
    void itsControllerDoesNotChangeWithTheCreature(Scenario scenario, String card, int cost) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant", "5 Mountain")
                                .attached(card, "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Glory Seeker", "5 Forest").attached("Confiscate", "Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB);
        assertThat(game.permanent(card)).isControlledBy(ALICE).isAttachedTo("Grizzly Bears");

        game.assertIllegal(
                NOT_NOW_OR_NOT_YOURS, () -> game.activate(BOB, card, equipping(cost, "Forest", "Glory Seeker")));

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).isControlledBy(ALICE).isAttachedTo("Grizzly Bears");
        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, card, equipping(cost, "Mountain", "Grizzly Bears")));
        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, card, equipping(cost, "Mountain", "Glory Seeker")));

        game.activate(ALICE, card, equipping(cost, "Mountain", "Hill Giant"));
        game.resolve();
        assertThat(game.permanent(card)).isControlledBy(ALICE).isAttachedTo("Hill Giant");
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB);
    }

    // Equip, in particular cases

    /** The ability may target the creature that is already equipped; it then does nothing. */
    @CardTest("Bonesplitter")
    @Rule("701.3b")
    void bonesplitterStaysOnTheCreatureThatItAlreadyEquips(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears").mana("{C}").attached("Bonesplitter", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Bonesplitter", targeting("Grizzly Bears"));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.permanent("Bonesplitter")).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 2);
    }

    /** The creature returns to the hand: the Equipment stays and can equip another creature. */
    @CardTest("Bonesplitter")
    @Rule({"301.5c", "704.5n", "702.6a"})
    void bonesplitterStaysWhenItsCreatureReturnsToTheHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant")
                                .mana("{C}")
                                .attached("Bonesplitter", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Boomerang").battlefield("2 Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Boomerang", paying("2 Island"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder("Hill Giant", "Bonesplitter");
        assertUnattached(game, "Bonesplitter");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);

        game.activate(ALICE, "Bonesplitter", targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Bonesplitter")).isAttachedTo("Hill Giant");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(5, 3);
    }

    /** The target is destroyed in response: the ability does not resolve and the Equipment stays where it was. */
    @CardTest("Leonin Scimitar")
    @Rule({"608.2b", "702.6a"})
    void leoninScimitarDoesNotMoveIfTheTargetLeft(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant")
                                .mana("{C}")
                                .attached("Leonin Scimitar", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Terror").battlefield("2 Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Leonin Scimitar", targeting("Hill Giant"));
        game.pass();
        game.cast(BOB, "Terror", paying("2 Swamp"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Hill Giant");

        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Leonin Scimitar")).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
    }

    // Bonesplitter, Leonin Scimitar, Slagwurm Armor, Vulshok Battlegear

    /** It enters attached to nothing; the bonus is for the equipped creature alone, and follows the Equipment. */
    @CardTest(table = """
            Bonesplitter       | 1 | 1 | 2 | 0
            Leonin Scimitar    | 1 | 1 | 1 | 1
            Slagwurm Armor     | 1 | 3 | 0 | 6
            Vulshok Battlegear | 3 | 3 | 3 | 3
            """)
    @Rule({"301.5a", "301.5b", "613.4c", "611.3a"})
    void givesItsBonusToTheEquippedCreature(
            Scenario scenario, String card, int manaValue, int equip, int power, int toughness) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card)
                                .battlefield("Grizzly Bears", "Hill Giant")
                                .mana("{C}".repeat(manaValue + 2 * equip)))
                .player(BOB, p -> p.battlefield("Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();
        assertThat(game.permanent(card)).isControlledBy(ALICE).hasExactTypes("artifact", "equipment");
        assertUnattached(game, card);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.mana(ALICE)).isEqualTo("{C}".repeat(2 * equip));

        game.activate(ALICE, card, targeting("Grizzly Bears"));
        assertThat(game.mana(ALICE)).isEqualTo("{C}".repeat(equip));
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2 + power, 2 + toughness);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(2, 2);

        game.activate(ALICE, card, targeting("Hill Giant"));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3 + power, 3 + toughness);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(2, 2);
    }

    /** The damage stays when the armor moves away: the creature then has lethal damage. */
    @CardTest("Slagwurm Armor")
    @Rule({"120.6", "704.5g"})
    void slagwurmArmorLeavesTheDamageBehind(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant")
                                .mana("{C}{C}{C}")
                                .attached("Slagwurm Armor", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 8);

        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasDamage(2);

        game.activate(ALICE, "Slagwurm Armor", targeting("Hill Giant"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 9);
    }

    // Neurok Hoversail

    @CardTest("Neurok Hoversail")
    @Rule({"702.9b", "509.1b"})
    void neurokHoversailGivesFlyingToTheEquippedCreatureOnly(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant").attached("Neurok Hoversail", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Glory Seeker", "Giant Spider"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).has("flying").hasPowerToughness(2, 2);
        assertThat(game.permanent("Hill Giant")).doesNotHave("flying");
        assertThat(game.permanent("Neurok Hoversail")).doesNotHave("flying");
        assertThat(game.permanent("Glory Seeker")).doesNotHave("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Glory Seeker", "Grizzly Bears")));
        // The other attacker does not fly, and a creature with reach blocks the one that does.
        game.advanceTo(
                DECLARE_BLOCKERS, blocking("Glory Seeker", "Hill Giant"), blocking("Giant Spider", "Grizzly Bears"));
        assertThat(game.permanent("Giant Spider")).isBlocking();
        assertThat(game.permanent("Glory Seeker")).isBlocking();
    }

    @CardTest("Neurok Hoversail")
    @Rule({"702.9b", "509.1b"})
    void neurokHoversailLetsTheEquippedCreatureBlockAFlyer(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant").attached("Neurok Hoversail", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Storm Crow"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Storm Crow"));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Storm Crow")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Storm Crow"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(BOB)).containsExactly("Storm Crow");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Neurok Hoversail")
    @Rule({"611.3a", "702.9b"})
    void neurokHoversailTakesFlyingAwayWhenItMoves(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant")
                                .mana("{C}{C}")
                                .attached("Neurok Hoversail", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Neurok Hoversail", targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).doesNotHave("flying").hasNoAbilities();
        assertThat(game.permanent("Hill Giant")).has("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Glory Seeker", "Hill Giant")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Glory Seeker", "Grizzly Bears"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(17);
    }

    // Fireshrieker

    /** The equipped creature deals its damage in both steps, the other attacker in the second one only. */
    @CardTest("Fireshrieker")
    @Rule({"702.4b", "510.4"})
    void fireshriekerMakesTheEquippedCreatureDealCombatDamageTwice(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant").attached("Fireshrieker", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).has("double strike").hasPowerToughness(2, 2);
        assertThat(game.permanent("Hill Giant")).doesNotHave("double strike").doesNotHave("first strike");
        assertThat(game.permanent("Fireshrieker")).doesNotHave("double strike");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(18);

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(13);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
    }

    /** The blocker is destroyed in the first combat damage step, before it deals its damage. */
    @CardTest("Fireshrieker")
    @Rule({"702.4b", "510.1c", "704.5g"})
    void fireshriekerMakesTheEquippedCreatureStrikeFirst(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears#mine").attached("Fireshrieker", "Grizzly Bears#mine"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#bob"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("#mine"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("#bob", "#mine"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears#bob");
        assertThat(game.permanent("#mine")).hasDamage(0);

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.permanent("#mine")).hasDamage(0);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    /** As a blocker too: 2 damage first, then 2 more while the attacker deals its own. */
    @CardTest("Fireshrieker")
    @Rule({"702.4b", "510.1d"})
    void fireshriekerMakesTheEquippedBlockerDealDamageTwice(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Grizzly Bears").attached("Fireshrieker", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Fireshrieker");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    // Loxodon Warhammer

    @CardTest("Loxodon Warhammer")
    @Rule({"702.19b", "702.15b", "613.4c"})
    void loxodonWarhammerGivesPowerTrampleAndLifelink(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant")
                                .attached("Loxodon Warhammer", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(5, 2).has("trample", "lifelink");
        assertThat(game.permanent("Hill Giant"))
                .hasPowerToughness(3, 3)
                .doesNotHave("trample")
                .doesNotHave("lifelink");
        assertThat(game.permanent("Loxodon Warhammer")).doesNotHave("trample").doesNotHave("lifelink");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Glory Seeker", "Grizzly Bears"));
        game.assertIllegal(
                "lethal",
                () -> game.advanceTo(COMBAT_DAMAGE, assigning("Grizzly Bears", to("Glory Seeker", 1), to("Bob", 4))));
        game.advanceTo(COMBAT_DAMAGE, assigning("Grizzly Bears", to("Glory Seeker", 2), to("Bob", 3)));

        // It gains life for the damage dealt to the creature and to the player.
        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.life(ALICE)).isEqualTo(25);
        assertThat(game.graveyard(BOB)).containsExactly("Glory Seeker");
    }

    /** The damage of a creature that is not equipped gains no life. */
    @CardTest("Loxodon Warhammer")
    @Rule("702.15b")
    void loxodonWarhammerGainsNoLifeForAnotherCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant")
                                .attached("Loxodon Warhammer", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(12);
        assertThat(game.life(ALICE)).isEqualTo(25);
    }

    /** Lifelink is not limited to combat damage: the creature is the source of the damage of the longbow. */
    @CardTest({"Loxodon Warhammer", "Viridian Longbow"})
    @Rule({"702.15b", "113.7a"})
    void loxodonWarhammerGainsLifeForTheDamageOfTheLongbow(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .attached("Loxodon Warhammer", "Grizzly Bears")
                                .attached("Viridian Longbow", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Grizzly Bears", targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.life(ALICE)).isEqualTo(21);
    }

    /** The controller of the creature gains the life, not the controller of the Equipment. */
    @CardTest("Loxodon Warhammer")
    @Rule({"702.15b", "301.5d"})
    void loxodonWarhammerGainsLifeForTheControllerOfTheCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Loxodon Warhammer", "Grizzly Bears"))
                .player(BOB, p -> p.attached("Confiscate", "Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(ALICE)).isEqualTo(15);
        assertThat(game.life(BOB)).isEqualTo(25);
    }

    // Lightning Greaves

    /** A creature that came this turn attacks with the greaves, and costs nothing to equip. */
    @CardTest("Lightning Greaves")
    @Rule({"702.10b", "508.1a", "302.6"})
    void lightningGreavesGivesHaste(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Grizzly Bears").battlefield("Lightning Greaves", "2 Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears", paying("2 Forest"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).doesNotHave("haste");

        game.activate(ALICE, "Lightning Greaves", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).has("haste", "shroud").hasPowerToughness(2, 2);
        assertThat(game.permanent("Lightning Greaves")).doesNotHave("haste").doesNotHave("shroud");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    /** The ruling of 2020-08-07: the creature that lost the greaves before combat cannot attack. */
    @CardTest("Lightning Greaves")
    @Rule({"702.10b", "508.1a", "611.3a"})
    void lightningGreavesGivesHasteToOneCreatureAtATime(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Grizzly Bears", "Glory Seeker")
                                .battlefield("Lightning Greaves", "2 Forest", "2 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears", paying("2 Forest"));
        game.resolve();
        game.cast(ALICE, "Glory Seeker", paying("2 Plains"));
        game.resolve();
        game.activate(ALICE, "Lightning Greaves", targeting("Grizzly Bears"));
        game.resolve();
        game.activate(ALICE, "Lightning Greaves", targeting("Glory Seeker"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).doesNotHave("haste").doesNotHave("shroud");
        assertThat(game.permanent("Glory Seeker")).has("haste", "shroud");

        game.assertIllegal(
                "attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Glory Seeker")));
        game.advanceTo(DECLARE_ATTACKERS, attacking("Glory Seeker"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    /** Haste also lets a new creature tap for the ability that the longbow gives it. */
    @CardTest({"Lightning Greaves", "Viridian Longbow"})
    @Rule({"702.10c", "602.5a"})
    void lightningGreavesLetsANewCreatureUseTheLongbow(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Grizzly Bears")
                                .battlefield("Lightning Greaves", "Viridian Longbow", "2 Forest", "3 Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears", paying("2 Forest"));
        game.resolve();
        game.activate(ALICE, "Viridian Longbow", paying("3 Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        game.assertIllegal("is new under the control", () -> game.activate(ALICE, "Grizzly Bears", targeting(BOB)));

        game.activate(ALICE, "Lightning Greaves", targeting("Grizzly Bears"));
        game.resolve();
        game.activate(ALICE, "Grizzly Bears", targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.permanent("Grizzly Bears")).isTapped();
    }

    /**
     * The ruling of 2020-08-07: nobody can target the equipped creature, not even with another Equipment or with the
     * greaves themselves, until the greaves move to another creature.
     */
    @CardTest("Lightning Greaves")
    @Rule({"702.18a", "702.6a", "611.3a"})
    void lightningGreavesGivesShroud(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .hand("Giant Growth")
                                .battlefield("Hill Giant", "Bonesplitter", "2 Forest")
                                .attached("Lightning Greaves", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).has("haste", "shroud");
        assertThat(game.permanent("Hill Giant")).doesNotHave("haste").doesNotHave("shroud");

        game.assertIllegal(
                "cannot choose", () -> game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Grizzly Bears")));
        game.assertIllegal(
                "cannot choose",
                () -> game.activate(ALICE, "Bonesplitter", paying("Forest"), targeting("Grizzly Bears")));
        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, "Lightning Greaves", targeting("Grizzly Bears")));

        game.activate(ALICE, "Lightning Greaves", targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).doesNotHave("haste").doesNotHave("shroud");
        assertThat(game.permanent("Hill Giant")).has("haste", "shroud");

        game.activate(ALICE, "Bonesplitter", paying("Forest"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 2);

        game.pass();
        game.assertIllegal("cannot choose", () -> game.cast(BOB, "Shock", paying("Mountain"), targeting("Hill Giant")));
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
    }

    /** The greaves themselves have no shroud: once they are destroyed, the creature can be the target again. */
    @CardTest("Lightning Greaves")
    @Rule({"702.18a", "113.6"})
    void lightningGreavesCanBeTheTargetThemselves(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Lightning Greaves", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Shatter", "Shock").battlefield("3 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.assertIllegal(
                "cannot choose", () -> game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears")));
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Lightning Greaves"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Lightning Greaves");
        assertThat(game.permanent("Grizzly Bears")).hasNoAbilities();

        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Lightning Greaves", "Grizzly Bears");
    }

    // Empyrial Plate

    /** The bonus follows the hand of Alice at every moment, and only her hand. */
    @CardTest("Empyrial Plate")
    @Rule({"611.3a", "613.4c"})
    void empyrialPlateCountsTheCardsInYourHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .hand("Forest", "Giant Growth", "Shock")
                                .battlefield("Hill Giant")
                                .attached("Empyrial Plate", "Grizzly Bears"))
                .player(BOB, p -> p.hand("5 Mountain").battlefield("Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(5, 5);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(2, 2);

        game.play(ALICE, "Forest");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 4);

        // The spell is on the stack, no longer in the hand.
        game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Grizzly Bears"));
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(6, 6);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);

        // Alice draws a card at the beginning of her turn.
        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        assertThat(game.hand(ALICE)).hasSize(2);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 4);
    }

    @CardTest("Empyrial Plate")
    @Rule("611.3a")
    void empyrialPlateGivesNothingWithAnEmptyHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Empyrial Plate", "Grizzly Bears"))
                .player(BOB, p -> p.hand("4 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    /** "Your hand" is the hand of the controller of the Equipment, whoever controls the creature. */
    @CardTest("Empyrial Plate")
    @Rule({"301.5d", "109.5"})
    void empyrialPlateCountsTheHandOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .hand("3 Forest")
                                .attached("Empyrial Plate", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Mountain").attached("Confiscate", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB).hasPowerToughness(5, 5);
    }

    // Nightmare Lash

    /** The cost is 3 life and no mana; the bonus counts the Swamps of Alice, at every moment. */
    @CardTest("Nightmare Lash")
    @Rule({"702.6a", "119.4", "611.3a", "613.4c"})
    void nightmareLashCountsYourSwampsAndCostsLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Swamp")
                                .battlefield("Nightmare Lash", "Grizzly Bears", "Hill Giant", "2 Swamp", "Forest"))
                .player(BOB, p -> p.battlefield("3 Swamp", "Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nightmare Lash", targeting("Grizzly Bears"));
        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 4);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Forest")).isUntapped();

        game.play(ALICE, "Swamp");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(5, 5);
    }

    @CardTest("Nightmare Lash")
    @Rule({"119.4", "118.3"})
    void nightmareLashNeedsThreeLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.life(2).battlefield("Nightmare Lash", "Grizzly Bears", "3 Swamp"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Nightmare Lash", targeting("Grizzly Bears")));
        assertThat(game.life(ALICE)).isEqualTo(2);
    }

    /** A player with exactly 3 life may pay them, and loses the game for it. */
    @CardTest("Nightmare Lash")
    @Rule({"119.4", "704.5a"})
    void nightmareLashMayCostTheLastLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.life(3).battlefield("Nightmare Lash", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nightmare Lash", targeting("Grizzly Bears"));

        assertThat(game.winner()).contains(BOB);
    }

    /** The Swamps of the controller of the Equipment count, not those of the controller of the creature. */
    @CardTest("Nightmare Lash")
    @Rule({"301.5d", "109.5"})
    void nightmareLashCountsTheSwampsOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Swamp", "2 Forest")
                                .attached("Nightmare Lash", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("4 Swamp").attached("Confiscate", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB).hasPowerToughness(3, 3);
    }

    // Golem-Skin Gauntlets

    /** The ruling of 2020-08-07: it counts itself. */
    @CardTest("Golem-Skin Gauntlets")
    @Rule({"301.5a", "613.4c"})
    void golemSkinGauntletsCountsItself(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant", "Bonesplitter")
                                .attached("Golem-Skin Gauntlets", "Grizzly Bears")
                                .attached("Leonin Scimitar", "Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        // Not the Equipment that is attached to nothing, nor the one on another creature.
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 2);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(4, 4);
    }

    /** The ruling of 2020-08-07: its bonus adds to those of the other Equipment. */
    @CardTest("Golem-Skin Gauntlets")
    @Rule({"611.3a", "613.4c"})
    void golemSkinGauntletsCountsEveryEquipmentOnTheCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Bonesplitter", "Leonin Scimitar")
                                .mana("{C}{C}")
                                .attached("Golem-Skin Gauntlets", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 2);

        game.activate(ALICE, "Bonesplitter", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(6, 2);

        game.activate(ALICE, "Leonin Scimitar", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(8, 3);
    }

    /** An Aura is attached too, but it is not an Equipment. */
    @CardTest("Golem-Skin Gauntlets")
    @Rule({"301.5", "303.4"})
    void golemSkinGauntletsDoesNotCountAnAura(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .attached("Golem-Skin Gauntlets", "Grizzly Bears")
                                .attached("Holy Strength", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 4);
    }

    /** "Attached to it", whoever controls that Equipment. */
    @CardTest("Golem-Skin Gauntlets")
    @Rule("301.5d")
    void golemSkinGauntletsCountsTheEquipmentOfAnotherPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Golem-Skin Gauntlets", "Grizzly Bears"))
                .player(BOB, p -> p.attached("Bonesplitter", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Bonesplitter")).isControlledBy(BOB).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE).hasPowerToughness(6, 2);
    }

    /** Each of the two counts both. */
    @CardTest("Golem-Skin Gauntlets")
    @Rule("613.4c")
    void twoGolemSkinGauntletsCountEachOther(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .attached("Golem-Skin Gauntlets#first", "Grizzly Bears")
                                .attached("Golem-Skin Gauntlets#second", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(6, 2);
    }

    // Viridian Longbow

    @CardTest("Viridian Longbow")
    @Rule({"301.5d", "113.3b", "115.4"})
    void viridianLongbowGivesAnAbilityToTheEquippedCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant").attached("Viridian Longbow", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Suntail Hawk", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasAbilities(1).hasPowerToughness(2, 2);
        assertThat(game.permanent("Hill Giant")).hasNoAbilities();

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Grizzly Bears", targeting("Rod of Ruin")));
        game.activate(ALICE, "Grizzly Bears", targeting("Suntail Hawk"));
        assertThat(game.permanent("Grizzly Bears")).isTapped();
        assertThat(game.permanent("Viridian Longbow")).isUntapped();
        assertThat(game.stack()).containsExactly("ability of Grizzly Bears");
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Suntail Hawk");
        assertThat(game.life(BOB)).isEqualTo(20);
        game.assertIllegal("already tapped", () -> game.activate(ALICE, "Grizzly Bears", targeting(BOB)));
    }

    /** The ability goes with the longbow: the first creature loses it, and the second one uses it in the same turn. */
    @CardTest("Viridian Longbow")
    @Rule({"611.3a", "702.6a"})
    void viridianLongbowGivesItsAbilityToTheNextCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant")
                                .mana("{C}{C}{C}")
                                .attached("Viridian Longbow", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Grizzly Bears", targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);

        game.activate(ALICE, "Viridian Longbow", targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasNoAbilities().isTapped();
        assertThat(game.permanent("Hill Giant")).hasAbilities(1);

        game.activate(ALICE, "Hill Giant", targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.permanent("Hill Giant")).isTapped();
    }

    @CardTest("Viridian Longbow")
    @Rule({"602.5a", "302.6"})
    void viridianLongbowDoesNotServeANewCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Grizzly Bears").battlefield("Viridian Longbow", "2 Forest", "3 Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears", paying("2 Forest"));
        game.resolve();
        game.activate(ALICE, "Viridian Longbow", paying("3 Mountain"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasAbilities(1);
        game.assertIllegal("is new under the control", () -> game.activate(ALICE, "Grizzly Bears", targeting(BOB)));
    }

    /** The ability that it gives is not equip: it can be activated on the turn of another player. */
    @CardTest("Viridian Longbow")
    @Rule("113.3b")
    void viridianLongbowServesAtAnyTime(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Viridian Longbow", "Grizzly Bears"))
                .player(BOB)
                .startAt(BOB, UPKEEP);

        game.pass();
        game.activate(ALICE, "Grizzly Bears", targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
    }

    /** Only the controller of the creature activates the ability that the creature has. */
    @CardTest("Viridian Longbow")
    @Rule("301.5d")
    void viridianLongbowServesTheControllerOfTheCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Viridian Longbow", "Grizzly Bears"))
                .player(BOB, p -> p.attached("Confiscate", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(NOT_NOW_OR_NOT_YOURS, () -> game.activate(ALICE, "Grizzly Bears", targeting(BOB)));
        game.pass();
        game.activate(BOB, "Grizzly Bears", targeting(ALICE));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** The ability is on the stack: destroying the longbow in response does not stop it. */
    @CardTest("Viridian Longbow")
    @Rule("113.7a")
    void viridianLongbowAbilityResolvesWithoutTheLongbow(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Viridian Longbow", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Shatter").battlefield("2 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Grizzly Bears", targeting(BOB));
        game.pass();
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Viridian Longbow"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Viridian Longbow");
        assertThat(game.permanent("Grizzly Bears")).hasNoAbilities();

        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);
    }

    // Vulshok Gauntlets

    @CardTest("Vulshok Gauntlets")
    @Rule({"502.3", "613.4c"})
    void vulshokGauntletsKeepsTheEquippedCreatureTapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.tapped("Grizzly Bears", "Hill Giant").attached("Vulshok Gauntlets", "Grizzly Bears"))
                .player(BOB)
                .startAt(BOB, END);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(6, 4).isTapped();
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3).isTapped();

        game.advanceTo(ALICE, UPKEEP);

        assertThat(game.permanent("Grizzly Bears")).isTapped();
        assertThat(game.permanent("Hill Giant")).isUntapped();
    }

    /** It attacks once and stays tapped, until the gauntlets move to another creature. */
    @CardTest("Vulshok Gauntlets")
    @Rule({"502.3", "611.3a"})
    void vulshokGauntletsLetsTheCreatureUntapOnceTheyLeaveIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant", "3 Mountain")
                                .attached("Vulshok Gauntlets", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(14);
        assertThat(game.permanent("Grizzly Bears")).isTapped();

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).isTapped();

        game.activate(ALICE, "Vulshok Gauntlets", paying("3 Mountain"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2).isTapped();
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(7, 5).isUntapped();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).isUntapped();
        assertThat(game.permanent("Hill Giant")).isUntapped();
    }

    /** "Its controller's untap step" is the one of the player who controls the creature. */
    @CardTest("Vulshok Gauntlets")
    @Rule({"502.3", "301.5d"})
    void vulshokGauntletsKeepsTheCreatureTappedForAnotherController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.tapped("Grizzly Bears").attached("Vulshok Gauntlets", "Grizzly Bears"))
                .player(BOB, p -> p.tapped("Glory Seeker").attached("Confiscate", "Grizzly Bears"))
                .startAt(ALICE, END);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB).isTapped();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).isTapped();
        assertThat(game.permanent("Glory Seeker")).isUntapped();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).isTapped();
    }

    // Vorrac Battlehorns

    @CardTest("Vorrac Battlehorns")
    @Rule({"509.1b", "702.19b"})
    void vorracBattlehornsLetsOneCreatureBlockAndTramplesOverIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Vorrac Battlehorns", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Suntail Hawk", "Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).has("trample").hasPowerToughness(2, 2);
        assertThat(game.permanent("Vorrac Battlehorns")).doesNotHave("trample");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.assertIllegal(
                "a restriction forbids these blocks",
                () -> game.advanceTo(
                        DECLARE_BLOCKERS,
                        blocking("Suntail Hawk", "Grizzly Bears"),
                        blocking("Glory Seeker", "Grizzly Bears")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Suntail Hawk", "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE, assigning("Grizzly Bears", to("Suntail Hawk", 1), to("Bob", 1)));

        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.graveyard(BOB)).containsExactly("Suntail Hawk");
    }

    /** Several creatures may still block another attacker, which has no trample either. */
    @CardTest("Vorrac Battlehorns")
    @Rule({"509.1a", "510.1c"})
    void vorracBattlehornsDoesNotProtectTheOtherAttackers(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Craw Wurm")
                                .attached("Vorrac Battlehorns", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Craw Wurm")).doesNotHave("trample");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Craw Wurm"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Craw Wurm"), blocking("Glory Seeker", "Craw Wurm"));
        game.advanceTo(
                COMBAT_DAMAGE,
                assigning("Craw Wurm", to("Hill Giant", 4), to("Glory Seeker", 2)),
                by(BOB, ordering("Hill Giant", "Glory Seeker")));

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Hill Giant", "Glory Seeker");
        assertThat(game.graveyard(ALICE)).containsExactly("Craw Wurm");
    }

    // Mask of Memory

    @CardTest("Mask of Memory")
    @Rule({"603.5", "118.12", "121.2", "701.9a"})
    void maskOfMemoryDrawsTwoCardsThenDiscardsOne(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .hand("Forest")
                                .library("Swamp", "Island", "Mountain")
                                .attached("Mask of Memory", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.stack()).containsExactly("ability of Mask of Memory");
        assertThat(game.hand(ALICE)).containsExactly("Forest");

        game.resolve(accepting(), discarding("Forest"));
        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Swamp", "Island");
        assertThat(game.graveyard(ALICE)).containsExactly("Forest");
        assertThat(game.library(ALICE)).containsExactly("Mountain");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Mask of Memory")
    @Rule({"603.5", "118.12"})
    void maskOfMemoryMayDrawNothingAndThenDiscardsNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .hand("Forest")
                                .library("Swamp", "Island", "Mountain")
                                .attached("Mask of Memory", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        game.resolve(declining());

        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactly("Swamp", "Island", "Mountain");
    }

    /** Not for damage to a creature, and not for the damage of another creature to the player. */
    @CardTest("Mask of Memory")
    @Rule({"603.2", "510.1c"})
    void maskOfMemoryNeedsDamageOfTheEquippedCreatureToAPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant")
                                .library("Swamp", "Island", "Mountain")
                                .attached("Mask of Memory", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Wall of Stone"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Stone", "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.permanent("Wall of Stone")).hasDamage(2);
        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
    }

    /** The damage of the longbow is not combat damage. */
    @CardTest({"Mask of Memory", "Viridian Longbow"})
    @Rule({"120.2a", "603.2"})
    void maskOfMemoryIgnoresDamageThatIsNotCombatDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .library("Swamp", "Island", "Mountain")
                                .attached("Mask of Memory", "Grizzly Bears")
                                .attached("Viridian Longbow", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Grizzly Bears", targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
    }

    /** "You" is the controller of the mask, here the very player who is dealt the damage. */
    @CardTest("Mask of Memory")
    @Rule({"301.5d", "109.5"})
    void maskOfMemoryDrawsForItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .library("Swamp", "Island", "Mountain")
                                .attached("Mask of Memory", "Grizzly Bears"))
                .player(BOB, p -> p.library("Forest", "Plains", "Forest").attached("Confiscate", "Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.stack()).containsExactly("ability of Mask of Memory");

        game.resolve(accepting(), discarding("Swamp"));
        assertThat(game.hand(ALICE)).containsExactly("Island");
        assertThat(game.graveyard(ALICE)).containsExactly("Swamp");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.library(BOB)).containsExactly("Forest", "Plains", "Forest");
    }

    /** With double strike the creature deals combat damage twice, and the mask triggers each time. */
    @CardTest({"Mask of Memory", "Fireshrieker"})
    @Rule({"702.4b", "603.2c"})
    void maskOfMemoryTriggersForEachCombatDamageStep(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .library("Swamp", "Island", "Mountain", "Forest", "Plains")
                                .attached("Mask of Memory", "Grizzly Bears")
                                .attached("Fireshrieker", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(18);
        game.resolve(accepting(), discarding("Swamp"));
        assertThat(game.hand(ALICE)).containsExactly("Island");

        // The second combat damage step, in which the ability triggers and resolves again.
        game.advanceTo(POSTCOMBAT_MAIN, accepting(), discarding("Island"));
        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Mountain", "Forest");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Swamp", "Island");
        assertThat(game.library(ALICE)).containsExactly("Plains");
    }

    // Worldslayer

    /**
     * Everything of every player is destroyed, the equipped creature and another Worldslayer too; this one stays,
     * attached to nothing. The ruling of 2011-09-22 says it of the equipped creature.
     */
    @CardTest("Worldslayer")
    @Rule({"701.8a", "301.5c", "704.5n"})
    void worldslayerDestroysAllOtherPermanents(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Forest", "Bonesplitter", "Hill Giant")
                                .attached("Worldslayer#mine", "Grizzly Bears")
                                .attached("Holy Strength", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Mountain", "Rod of Ruin"))
                .player(CAROL, p -> p.battlefield("Plains", "Worldslayer#other", "Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(BOB, "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.stack()).containsExactly("ability of Worldslayer");
        assertThat(game.battlefield(BOB)).containsExactlyInAnyOrder("Mountain", "Rod of Ruin");

        // Each player orders the cards that go to their graveyard at the same time.
        game.resolve(
                by(ALICE, ordering("Forest", "Bonesplitter", "Hill Giant", "Grizzly Bears", "Holy Strength")),
                by(BOB, ordering("Mountain", "Rod of Ruin")),
                by(CAROL, ordering("Plains", "Worldslayer#other", "Glory Seeker")));
        assertThat(game.battlefield(ALICE)).containsExactly("Worldslayer#mine");
        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.battlefield(CAROL)).isEmpty();
        assertThat(game.graveyard(ALICE))
                .containsExactlyInAnyOrder("Forest", "Bonesplitter", "Hill Giant", "Grizzly Bears", "Holy Strength");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Mountain", "Rod of Ruin");
        assertThat(game.graveyard(CAROL)).containsExactlyInAnyOrder("Plains", "Worldslayer#other", "Glory Seeker");
        assertThat(game.permanent("#mine")).isControlledBy(ALICE);
        assertUnattached(game, "#mine");
    }

    @CardTest("Worldslayer")
    @Rule({"603.2", "510.1c"})
    void worldslayerDoesNothingWhenTheCreatureIsBlocked(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Forest", "Hill Giant")
                                .attached("Worldslayer", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Mountain", "Wall of Stone"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        // The other attacker deals combat damage to the player, but it is not the equipped creature.
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Stone", "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder("Forest", "Hill Giant", "Grizzly Bears", "Worldslayer");
        assertThat(game.battlefield(BOB)).containsExactlyInAnyOrder("Mountain", "Wall of Stone");
    }

    @CardTest({"Worldslayer", "Viridian Longbow"})
    @Rule({"120.2a", "603.2"})
    void worldslayerIgnoresDamageThatIsNotCombatDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Forest")
                                .attached("Worldslayer", "Grizzly Bears")
                                .attached("Viridian Longbow", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Grizzly Bears", targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(BOB)).containsExactly("Mountain");
        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder("Forest", "Grizzly Bears", "Worldslayer", "Viridian Longbow");
    }

    /** It destroys: a creature that regenerates stays, tapped. */
    @CardTest("Worldslayer")
    @Rule({"701.19a", "701.8a"})
    void worldslayerLeavesACreatureThatRegenerates(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears", "Forest").attached("Worldslayer", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Swamp", "Drudge Skeletons", "Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        game.pass();
        game.activate(BOB, "Drudge Skeletons", paying("Swamp"));
        game.resolve();
        game.resolve(by(ALICE, ordering("Grizzly Bears", "Forest")), by(BOB, ordering("Swamp", "Glory Seeker")));

        assertThat(game.battlefield(BOB)).containsExactly("Drudge Skeletons");
        assertThat(game.permanent("Drudge Skeletons")).isTapped();
        assertThat(game.battlefield(ALICE)).containsExactly("Worldslayer");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Swamp", "Glory Seeker");
    }

    // Sword of Kaldra

    /** The blocker survives 7 damage and is exiled all the same. */
    @CardTest("Sword of Kaldra")
    @Rule({"613.4c", "701.13a", "510.3a"})
    void swordOfKaldraExilesTheCreatureThatIsDealtDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant").attached("Sword of Kaldra", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Wall of Stone"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(7, 7);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Sword of Kaldra")).hasExactTypes("legendary", "artifact", "equipment");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Stone", "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.permanent("Wall of Stone")).hasDamage(7);
        assertThat(game.stack()).containsExactly("ability of Sword of Kaldra");

        game.resolve();
        assertThat(game.exile(BOB)).containsExactly("Wall of Stone");
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** The creature that the damage destroys is in the graveyard before the ability resolves: it stays there. */
    @CardTest("Sword of Kaldra")
    @Rule({"704.5g", "400.7", "603.7c"})
    void swordOfKaldraDoesNotExileACreatureThatIsAlreadyDestroyed(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Sword of Kaldra", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");

        game.resolveStack();
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.exile(BOB)).isEmpty();
        assertThat(game.permanent("Grizzly Bears")).hasDamage(3);
    }

    /** "Deals damage", not only combat damage: the single damage of the longbow is enough. */
    @CardTest({"Sword of Kaldra", "Viridian Longbow"})
    @Rule({"120.2a", "701.13a"})
    void swordOfKaldraExilesForDamageThatIsNotCombatDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .attached("Sword of Kaldra", "Grizzly Bears")
                                .attached("Viridian Longbow", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Grizzly Bears", targeting("Craw Wurm"));
        game.resolve();
        assertThat(game.permanent("Craw Wurm")).hasDamage(1);
        assertThat(game.stack()).containsExactly("ability of Sword of Kaldra");

        game.resolve();
        assertThat(game.exile(BOB)).containsExactly("Craw Wurm");
    }

    /** Not for damage to a player, and not for the damage that another creature deals to a creature. */
    @CardTest("Sword of Kaldra")
    @Rule({"603.2", "510.1b"})
    void swordOfKaldraNeedsDamageOfTheEquippedCreatureToACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant").attached("Sword of Kaldra", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Wall of Stone"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Stone", "Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(13);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Wall of Stone")).hasDamage(3);
        assertThat(game.exile(BOB)).isEmpty();
    }

    /** Each creature that it damages at the same time is exiled. */
    @CardTest("Sword of Kaldra")
    @Rule({"510.1c", "603.2c", "603.3b"})
    void swordOfKaldraExilesEveryBlockerThatIsDealtDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Sword of Kaldra", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Wall of Stone", "Wall of Swords"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(
                DECLARE_BLOCKERS,
                blocking("Wall of Stone", "Grizzly Bears"),
                blocking("Wall of Swords", "Grizzly Bears"));
        game.advanceTo(
                COMBAT_DAMAGE,
                assigning("Grizzly Bears", to("Wall of Stone", 3), to("Wall of Swords", 4)),
                ordering("1", "2"));
        assertThat(game.stack()).hasSize(2);
        assertThat(game.battlefield(BOB)).containsExactlyInAnyOrder("Wall of Stone", "Wall of Swords");

        game.resolveStack();
        assertThat(game.exile(BOB)).containsExactlyInAnyOrder("Wall of Stone", "Wall of Swords");
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.permanent("Grizzly Bears")).hasDamage(3);
    }

    /** It is legendary: the second one under the same control puts one of them into the graveyard. */
    @CardTest("Sword of Kaldra")
    @Rule({"704.5j", "205.4a"})
    void swordOfKaldraFollowsTheLegendRule(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .hand("Sword of Kaldra#new")
                                .mana("{C}{C}{C}{C}")
                                .attached("Sword of Kaldra#old", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#new");
        game.resolve(keeping("#new"));

        assertThat(game.graveyard(ALICE)).containsExactly("Sword of Kaldra#old");
        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Sword of Kaldra#new");
        assertUnattached(game, "#new");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    // Dead-Iron Sledge

    @CardTest("Dead-Iron Sledge")
    @Rule({"509.3d", "701.8a", "704.5n"})
    void deadIronSledgeDestroysTheEquippedAttackerAndItsBlocker(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Dead-Iron Sledge", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(DECLARE_BLOCKERS, blocking("Craw Wurm", "Grizzly Bears"));
        assertThat(game.stack()).containsExactly("ability of Dead-Iron Sledge");
        assertThat(game.permanent("Craw Wurm")).isBlocking();

        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(ALICE)).containsExactly("Dead-Iron Sledge");
        assertUnattached(game, "Dead-Iron Sledge");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Dead-Iron Sledge")
    @Rule({"509.1a", "701.8a"})
    void deadIronSledgeDestroysTheEquippedBlockerAndItsAttacker(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Dead-Iron Sledge", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Craw Wurm"));
        assertThat(game.stack()).containsExactly("ability of Dead-Iron Sledge");

        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** It triggers for each blocker. The second ability finds one creature only, and destroys it. */
    @CardTest("Dead-Iron Sledge")
    @Rule({"509.3d", "609.3"})
    void deadIronSledgeDestroysEveryBlocker(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Dead-Iron Sledge", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Hill Giant", "Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(
                DECLARE_BLOCKERS,
                blocking("Craw Wurm", "Grizzly Bears"),
                blocking("Hill Giant", "Grizzly Bears"),
                ordering("1", "2"));
        assertThat(game.stack()).hasSize(2);

        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.graveyard(BOB)).hasSize(1);

        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Craw Wurm", "Hill Giant");
        assertThat(game.battlefield(BOB)).containsExactly("Glory Seeker");
    }

    /** Not when nobody blocks it, and not for the block of another creature. */
    @CardTest("Dead-Iron Sledge")
    @Rule({"603.2", "509.1h"})
    void deadIronSledgeNeedsABlockOfTheEquippedCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant").attached("Dead-Iron Sledge", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Glory Seeker", "Hill Giant"));
        assertThat(game.stack()).isEmpty();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.graveyard(BOB)).containsExactly("Glory Seeker");
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
    }

    /**
     * The ability is on the stack when the Sledge moves to a creature that is not in the block: it destroys the two
     * creatures of the block for which it triggered, and not the creature that is equipped now.
     */
    @CardTest("Dead-Iron Sledge")
    @Rule({"113.7a", "603.2", "608.2h"})
    void deadIronSledgeDestroysTheCreaturesOfTheBlockAfterItMoved(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Vulshok Battlemaster")
                                .battlefield("Grizzly Bears", "Elvish Piper", "Forest")
                                .attached("Dead-Iron Sledge", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Craw Wurm", "Grizzly Bears"));
        assertThat(game.stack()).containsExactly("ability of Dead-Iron Sledge");

        // The Battlemaster enters in response, and attaches every Equipment to itself.
        game.activate(ALICE, "Elvish Piper", paying("Forest"));
        game.resolve(accepting(), choosing("Vulshok Battlemaster"));
        game.resolve();
        assertThat(game.permanent("Dead-Iron Sledge")).isAttachedTo("Vulshok Battlemaster");
        assertThat(game.stack()).containsExactly("ability of Dead-Iron Sledge");

        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(ALICE)).contains("Vulshok Battlemaster", "Elvish Piper");
        assertThat(game.permanent("Dead-Iron Sledge")).isAttachedTo("Vulshok Battlemaster");
    }

    /** It destroys: the blocker that regenerates stays, and the equipped creature alone is destroyed. */
    @CardTest("Dead-Iron Sledge")
    @Rule({"701.19a", "701.8a"})
    void deadIronSledgeLeavesABlockerThatRegenerates(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears").attached("Dead-Iron Sledge", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Drudge Skeletons", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Drudge Skeletons", "Grizzly Bears"));
        game.pass();
        game.activate(BOB, "Drudge Skeletons", paying("Swamp"));
        game.resolve();
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.permanent("Drudge Skeletons")).isTapped().isNotInCombat();
    }
}
