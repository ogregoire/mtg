package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.modes;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;
import be.imgn.mtg.engine.testing.TestGame;

/** Quicksilver Elemental, Quicksilver Fountain and Spellweaver Helix. */
class MirrodinQuicksilverAndHelixTest {
    private static final String CANNOT_PAY = "cannot pay";
    private static final String CANNOT_CHOOSE = "cannot choose";
    private static final String SICK = "is new under the control";
    private static final String FOUNTAIN = "Quicksilver Fountain";
    private static final String FOUNTAIN_ABILITY = "ability of Quicksilver Fountain";
    private static final String HELIX_ABILITY = "ability of Spellweaver Helix";
    private static final String CONDUIT = "Power Conduit";
    private static final String BURIED_AXE = "Lava Axe#buried";
    private static final String FRESH_AXE = "Lava Axe#fresh";
    private static final String BURIED_ROT = "Mind Rot#old";
    private static final String FRESH_ROT = "Mind Rot#new";
    private static final String FLOOD = "flood";
    private static final String ELEMENTAL = "Quicksilver Elemental";
    private static final String DRAGON = "Shivan Dragon";
    private static final String HELIX = "Spellweaver Helix";

    // ---------------------------------------------------------------- Quicksilver Elemental

    @CardTest("Quicksilver Elemental")
    @Rule({"113.3b", "609.4b", "611.2c", "613.1f"})
    void quicksilverElementalGainsTheAbilityOfADragonAndPaysForItWithBlueMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(ELEMENTAL, "2 Island"))
                .player(BOB, p -> p.battlefield(DRAGON))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, ELEMENTAL, paying("Island"), targeting(DRAGON));
        game.resolve();
        assertThat(game.permanent(ELEMENTAL)).hasPowerToughness(3, 4).doesNotHave("flying");

        // The ability of the Dragon costs {R}, and says "this creature", which is the Elemental now.
        game.activate(ALICE, ELEMENTAL + ": 2", paying("Island"));
        game.resolve();
        assertThat(game.permanent(ELEMENTAL)).hasPowerToughness(4, 4);
        assertThat(game.permanent(DRAGON)).hasPowerToughness(5, 5);
    }

    @CardTest("Quicksilver Elemental")
    @Rule({"602.1a", "609.4b"})
    void quicksilverElementalDoesNotLetBlueManaPayForTheAbilitiesOfOtherCreatures(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(ELEMENTAL, DRAGON, "Island"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, DRAGON, paying("Island")));
        assertThat(game.permanent(DRAGON)).hasPowerToughness(5, 5);
    }

    /** The abilities that it gained are gone in the next turn, with what they did. */
    @CardTest(ELEMENTAL)
    @Rule({"514.2", "611.2a"})
    void quicksilverElementalLosesTheAbilitiesAtEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(ELEMENTAL, "2 Island"))
                .player(BOB, p -> p.battlefield(DRAGON))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(ELEMENTAL)).hasAbilities(2);

        game.activate(ALICE, ELEMENTAL, paying("Island"), targeting(DRAGON));
        game.resolve();
        assertThat(game.permanent(ELEMENTAL)).hasAbilities(3);
        game.activate(ALICE, ELEMENTAL + ": 2", paying("Island"));
        game.resolve();
        assertThat(game.permanent(ELEMENTAL)).hasPowerToughness(4, 4);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent(ELEMENTAL)).hasAbilities(2).hasPowerToughness(3, 4);
        assertThat(game.permanent(DRAGON)).hasAbilities(2);
    }

    /**
     * Its own ability costs {U}, which red mana does not pay. The ability of the Dragon costs {R}: green mana does not
     * pay it, and red mana does, as it always did.
     */
    @CardTest(ELEMENTAL)
    @Rule({"106.1b", "609.4b"})
    void quicksilverElementalNeedsBlueManaForItselfAndBlueOrTheRightColorForTheOthers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(ELEMENTAL, "Island", "Forest", "Mountain"))
                .player(BOB, p -> p.battlefield(DRAGON))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, ELEMENTAL, paying("Mountain"), targeting(DRAGON)));
        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, ELEMENTAL, paying("Forest"), targeting(DRAGON)));
        game.activate(ALICE, ELEMENTAL, paying("Island"), targeting(DRAGON));
        game.resolve();

        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, ELEMENTAL + ": 2", paying("Forest")));
        assertThat(game.permanent("Forest")).isUntapped();
        game.activate(ALICE, ELEMENTAL + ": 2", paying("Mountain"));
        game.resolve();
        assertThat(game.permanent(ELEMENTAL)).hasPowerToughness(4, 4);
    }

    /** It gains every activated ability: both abilities of the Plaguelord, each with its own cost. */
    @CardTest(ELEMENTAL)
    @Rule({"113.3b", "602.1"})
    void quicksilverElementalGainsBothAbilitiesOfACreatureWithTwo(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(ELEMENTAL, "Island", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Phyrexian Plaguelord", "Hill Giant", "Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, ELEMENTAL, paying("Island"), targeting("Phyrexian Plaguelord"));
        game.resolve();
        assertThat(game.permanent(ELEMENTAL)).hasAbilities(4);

        // "Sacrifice a creature: Target creature gets -1/-1 until end of turn."
        game.activate(ALICE, ELEMENTAL + ": 3", sacrificing("Grizzly Bears"), targeting("Hill Giant"));
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(2, 2);

        // "{T}, Sacrifice this creature: Target creature gets -4/-4 until end of turn."
        game.activate(ALICE, ELEMENTAL + ": 2", targeting("Craw Wurm"));
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears", ELEMENTAL);
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(BOB)).containsExactly("Phyrexian Plaguelord", "Hill Giant");
    }

    /** An ability that an Equipment gives to the creature is an activated ability of that creature. */
    @CardTest(ELEMENTAL)
    @Rule({"113.3b", "611.2c"})
    void quicksilverElementalGainsAnAbilityThatAnEquipmentGrants(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(ELEMENTAL, "Island"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").attached("Viridian Longbow", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, ELEMENTAL, paying("Island"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent(ELEMENTAL)).hasAbilities(3);

        game.activate(ALICE, ELEMENTAL + ": 2", targeting(BOB));
        assertThat(game.permanent(ELEMENTAL)).isTapped();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.events()).contains("Quicksilver Elemental deals 1 damage to Bob");
        assertThat(game.permanent("Viridian Longbow")).isAttachedTo("Grizzly Bears");
    }

    /** Its own ability has no {T}, so a new Elemental can gain an ability, but not pay the {T} of that ability. */
    @CardTest(ELEMENTAL)
    @Rule("302.6")
    void quicksilverElementalThatIsNewCannotPayTheTapOfAGainedAbility(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand(ELEMENTAL).battlefield("6 Island").library("Swamp", "Forest"))
                .player(BOB, p -> p.battlefield("Archivist"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, ELEMENTAL, paying("5 Island"));
        game.resolve();

        game.activate(ALICE, ELEMENTAL, paying("Island"), targeting("Archivist"));
        game.resolve();
        assertThat(game.permanent(ELEMENTAL)).hasAbilities(3);
        game.assertIllegal(SICK, () -> game.activate(ALICE, ELEMENTAL + ": 2"));

        assertThat(game.permanent(ELEMENTAL)).isUntapped();
        assertThat(game.hand(ALICE)).isEmpty();
    }

    /** A mana ability that it gained is still a mana ability: it does not use the stack. */
    @CardTest(ELEMENTAL)
    @Rule({"605.1a", "605.3b"})
    void quicksilverElementalGainsAManaAbility(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(ELEMENTAL, "Island"))
                .player(BOB, p -> p.battlefield("Copper Myr"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, ELEMENTAL, paying("Island"), targeting("Copper Myr"));
        game.resolve();
        game.activate(ALICE, ELEMENTAL + ": 2");

        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
        assertThat(game.mana(BOB)).isEmpty();
        assertThat(game.permanent(ELEMENTAL)).isTapped();
        assertThat(game.permanent("Copper Myr")).isUntapped();
    }

    /** The abilities were determined when the effect began: the Elemental keeps them after the other creature died. */
    @CardTest(ELEMENTAL)
    @Rule("611.2c")
    void quicksilverElementalKeepsTheAbilityAfterTheOtherCreatureDied(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Shock").battlefield(ELEMENTAL, "2 Island", "Mountain"))
                .player(BOB, p -> p.battlefield("Looming Shade"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, ELEMENTAL, paying("Island"), targeting("Looming Shade"));
        game.resolve();
        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Looming Shade"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Looming Shade");

        assertThat(game.permanent(ELEMENTAL)).hasAbilities(3);
        game.activate(ALICE, ELEMENTAL + ": 2", paying("Island"));
        game.resolve();
        assertThat(game.permanent(ELEMENTAL)).hasPowerToughness(4, 5);
    }

    /** Twice on the same creature: it has the ability of the Dragon twice, and each of them works. */
    @CardTest(ELEMENTAL)
    @Rule({"113.2c", "611.2c"})
    void quicksilverElementalGainsTheSameAbilityTwice(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(ELEMENTAL, "4 Island"))
                .player(BOB, p -> p.battlefield(DRAGON))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, ELEMENTAL, paying("Island"), targeting(DRAGON));
        game.resolve();
        game.activate(ALICE, ELEMENTAL + ": 1", paying("Island"), targeting(DRAGON));
        game.resolve();
        assertThat(game.permanent(ELEMENTAL)).hasAbilities(4);

        game.activate(ALICE, ELEMENTAL + ": 2", paying("Island"));
        game.resolve();
        game.activate(ALICE, ELEMENTAL + ": 3", paying("Island"));
        game.resolve();
        assertThat(game.permanent(ELEMENTAL)).hasPowerToughness(5, 4);
        assertThat(game.permanent(DRAGON)).hasPowerToughness(5, 5);
    }

    /** "Sacrifice this creature" is the Elemental now: it is sacrificed, and the Gnomes stay. */
    @CardTest(ELEMENTAL)
    @Rule({"201.5", "602.2b"})
    void quicksilverElementalSacrificesItselfForACostThatNamesTheOtherCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(ELEMENTAL, "Island"))
                .player(BOB, p -> p.battlefield("Bottle Gnomes"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, ELEMENTAL, paying("Island"), targeting("Bottle Gnomes"));
        game.resolve();
        game.activate(ALICE, ELEMENTAL + ": 2");
        assertThat(game.graveyard(ALICE)).containsExactly(ELEMENTAL);
        assertThat(game.battlefield(BOB)).containsExactly("Bottle Gnomes");
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(23);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Quicksilver Fountain

    @CardTest("Quicksilver Fountain")
    @Rule({"305.7", "603.3d", "603.4", "611.2b"})
    void quicksilverFountainFloodsALandOfEachPlayerUntilAllLandsAreIslands(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Quicksilver Fountain", "Mountain"))
                .player(BOB, p -> p.battlefield("Forest", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        // Bob chooses the target of the ability that Alice controls.
        game.advanceTo(BOB, UPKEEP, targeting("Forest"));
        game.resolve();
        assertThat(game.permanent("Forest")).hasCounters(1, FLOOD).hasExactTypes("basic", "land", "island");
        assertThat(game.permanent("Swamp")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "swamp");

        game.advanceTo(ALICE, UPKEEP);
        game.resolve();
        assertThat(game.permanent("Mountain")).hasCounters(1, FLOOD).hasExactTypes("basic", "land", "island");

        // The Swamp is not an Island yet, so the counters stay at the end of the turn of Alice.
        game.advanceTo(BOB, UPKEEP);
        game.resolve();
        assertThat(game.permanent("Forest")).hasCounters(1, FLOOD);
        assertThat(game.permanent("Swamp")).hasCounters(1, FLOOD).hasExactTypes("basic", "land", "island");

        game.advanceTo(BOB, END);
        game.resolve();
        assertThat(game.permanent("Forest")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "forest");
        assertThat(game.permanent("Swamp")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "swamp");
        assertThat(game.permanent("Mountain")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "mountain");
    }

    /**
     * The target is a land of the player whose upkeep it is, and not an Island: neither a real one, nor a land that the
     * Fountain made an Island before.
     */
    @CardTest(FOUNTAIN)
    @Rule({"115.1", "305.7", "601.2c"})
    void quicksilverFountainCannotTargetAnIslandNorTheLandOfAnotherPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FOUNTAIN, "Mountain"))
                .player(BOB, p -> p.battlefield("Forest", "Swamp", "Plains", "Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_CHOOSE, () -> game.advanceTo(BOB, UPKEEP, targeting("Island")));
        game.assertIllegal(CANNOT_CHOOSE, () -> game.advanceTo(BOB, UPKEEP, targeting("Mountain")));
        game.assertIllegal(CANNOT_CHOOSE, () -> game.advanceTo(BOB, UPKEEP, targeting(FOUNTAIN)));
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        game.advanceTo(BOB, UPKEEP, targeting("Forest"));
        game.resolve();
        assertThat(game.permanent("Forest")).hasCounters(1, FLOOD);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve();
        assertThat(game.permanent("Mountain")).hasCounters(1, FLOOD);

        // The Forest is an Island now, so it cannot get a second counter.
        game.assertIllegal(CANNOT_CHOOSE, () -> game.advanceTo(BOB, UPKEEP, targeting("Forest")));
        game.advanceTo(BOB, UPKEEP, targeting("Swamp"));
        game.resolve();
        assertThat(game.permanent("Forest")).hasCounters(1, FLOOD);
        assertThat(game.permanent("Swamp")).hasCounters(1, FLOOD);
        assertThat(game.permanent("Plains")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "plains");
        assertThat(game.permanent("Island")).hasCounters(0, FLOOD);
    }

    /** Alice controls only an Island: there is no target in her upkeep, so the ability is not put on the stack. */
    @CardTest(FOUNTAIN)
    @Rule("603.3d")
    void quicksilverFountainDoesNothingForAPlayerWhoseLandsAreAllIslands(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FOUNTAIN, "Island"))
                .player(BOB, p -> p.battlefield("Forest", "Swamp"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Island")).hasCounters(0, FLOOD);

        game.advanceTo(BOB, UPKEEP, targeting("Swamp"));
        assertThat(game.stack()).containsExactly(FOUNTAIN_ABILITY);
    }

    /**
     * A real Island counts among "all lands": with it and the flooded Forest, every land is an Island at the end of the
     * turn. The counter goes, and the real Island stays what it is.
     */
    @CardTest(FOUNTAIN)
    @Rule({"603.4", "611.2b"})
    void quicksilverFountainCountsARealIslandAmongTheLands(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FOUNTAIN, "Island"))
                .player(BOB, p -> p.battlefield("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(ALICE, END);
        assertThat(game.stack()).isEmpty();
        game.advanceTo(BOB, UPKEEP);
        game.resolve();
        assertThat(game.permanent("Forest")).hasCounters(1, FLOOD).hasExactTypes("basic", "land", "island");

        game.advanceTo(BOB, END);
        assertThat(game.stack()).containsExactly(FOUNTAIN_ABILITY);
        game.resolve();
        assertThat(game.permanent("Forest")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "forest");
        assertThat(game.permanent("Island")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "island");
    }

    /**
     * The effect belongs to the counter and not to the Fountain: the land is still an Island after the Fountain was
     * destroyed, and it is a Forest again when Power Conduit removes the counter.
     */
    @CardTest(FOUNTAIN)
    @Rule({"611.2b", "113.7a"})
    void quicksilverFountainLeavesAndTheLandStaysAnIslandUntilTheCounterIsRemoved(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FOUNTAIN, "Plains"))
                .player(BOB, p -> p.hand("Shatter").battlefield("Forest", "2 Mountain", CONDUIT))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.advanceTo(BOB, UPKEEP, targeting("Forest"));
        game.resolve();

        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting(FOUNTAIN));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly(FOUNTAIN);
        assertThat(game.permanent("Forest")).hasCounters(1, FLOOD).hasExactTypes("basic", "land", "island");
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Forest")).hasCounters(1, FLOOD).hasExactTypes("basic", "land", "island");

        game.activate(BOB, CONDUIT, modes(1), choosing("Forest"), targeting(CONDUIT));
        assertThat(game.permanent("Forest")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "forest");
    }

    /** The flooded Forest taps for blue mana, and no longer for green mana. */
    @CardTest(FOUNTAIN)
    @Rule({"305.6", "305.7"})
    void quicksilverFountainMakesTheLandTapForBlueManaOnly(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FOUNTAIN, "Plains"))
                .player(BOB, p -> p.hand("Giant Growth").battlefield("Forest", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.advanceTo(BOB, UPKEEP);
        game.resolve();
        assertThat(game.permanent("Forest")).hasAbilities(1);

        game.assertIllegal(
                CANNOT_PAY, () -> game.cast(BOB, "Giant Growth", paying("Forest"), targeting("Grizzly Bears")));
        game.activate(BOB, "Forest");
        assertThat(game.mana(BOB)).isEqualTo("{U}");
        assertThat(game.permanent("Forest")).isTapped();
    }

    /**
     * A land that is not basic loses the abilities of its text: City of Brass taps for blue mana only, and deals no
     * damage when it becomes tapped. It is not a basic land for all that.
     */
    @CardTest(FOUNTAIN)
    @Rule("305.7")
    void quicksilverFountainTakesTheAbilitiesOfALandThatIsNotBasic(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FOUNTAIN, "Plains"))
                .player(BOB, p -> p.battlefield("City of Brass"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.advanceTo(BOB, UPKEEP);
        game.resolve();
        assertThat(game.permanent("City of Brass"))
                .hasCounters(1, FLOOD)
                .hasExactTypes("land", "island")
                .hasAbilities(1);

        game.activate(BOB, "City of Brass");
        assertThat(game.mana(BOB)).isEqualTo("{U}");
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /**
     * Every land is an Island when the end step begins, and the ability is on the stack. Bob removes the counter of his
     * Forest in response: it is a Forest when the ability resolves, so the ability does nothing and the Swamp keeps its
     * counter.
     */
    @CardTest(FOUNTAIN)
    @Rule("603.4")
    void quicksilverFountainChecksTheLandsAgainWhenTheAbilityResolves(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FOUNTAIN, "Island"))
                .player(BOB, p -> p.battlefield("Forest", "Swamp", CONDUIT))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.advanceTo(BOB, UPKEEP, targeting("Forest"));
        game.resolve();
        game.advanceTo(BOB, END);
        assertThat(game.stack()).isEmpty();
        game.advanceTo(BOB, UPKEEP);
        game.resolve();
        assertThat(game.permanent("Swamp")).hasCounters(1, FLOOD);

        game.advanceTo(BOB, END);
        assertThat(game.stack()).containsExactly(FOUNTAIN_ABILITY);
        game.activate(BOB, CONDUIT, modes(1), choosing("Forest"), targeting(CONDUIT));
        game.resolve();
        assertThat(game.permanent("Forest")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "forest");
        assertThat(game.stack()).containsExactly(FOUNTAIN_ABILITY);
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Swamp")).hasCounters(1, FLOOD).hasExactTypes("basic", "land", "island");
    }

    /**
     * Three players: each of them floods a land in their own upkeep, and the counters go at the first end step at which
     * the lands of all three are Islands, from the lands of all three.
     */
    @CardTest(FOUNTAIN)
    @Rule({"603.2b", "603.4"})
    void quicksilverFountainWaitsForTheLandsOfEveryPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(FOUNTAIN, "Mountain"))
                .player(BOB, p -> p.battlefield("Forest"))
                .player(CAROL, p -> p.battlefield("Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).containsExactly(FOUNTAIN_ABILITY);
        game.resolve();
        assertThat(game.permanent("Forest")).hasCounters(1, FLOOD);
        assertThat(game.permanent("Swamp")).hasCounters(0, FLOOD);
        assertThat(game.permanent("Mountain")).hasCounters(0, FLOOD);
        game.advanceTo(BOB, END);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(CAROL, UPKEEP);
        game.resolve();
        assertThat(game.permanent("Swamp")).hasCounters(1, FLOOD);
        game.advanceTo(CAROL, END);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(ALICE, UPKEEP);
        game.resolve();
        assertThat(game.permanent("Mountain")).hasCounters(1, FLOOD).hasExactTypes("basic", "land", "island");
        game.advanceTo(ALICE, END);
        assertThat(game.stack()).containsExactly(FOUNTAIN_ABILITY);
        game.resolve();

        assertThat(game.permanent("Forest")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "forest");
        assertThat(game.permanent("Swamp")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "swamp");
        assertThat(game.permanent("Mountain")).hasCounters(0, FLOOD).hasExactTypes("basic", "land", "mountain");
    }

    // ---------------------------------------------------------------- Spellweaver Helix

    /** Alice casts the Helix with her three Islands, and exiles two cards of one graveyard with it. */
    private static void imprint(TestGame game, String first, String second) {
        game.cast(ALICE, HELIX, paying("3 Island"));
        game.resolve(targeting(first), targeting(second));
        assertThat(game.stack()).containsExactly(HELIX_ABILITY);
        game.resolve(accepting());
    }

    @CardTest("Spellweaver Helix")
    @Rule({"108.2", "607.2a", "608.2g", "707.12"})
    void spellweaverHelixCastsACopyOfTheOtherCardWhenACardWithTheNameOfOneIsCast(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Island", "5 Mountain")
                                .hand(HELIX, "Lava Axe#fresh")
                                .graveyard("Lava Axe#buried", "Mind Rot"))
                .player(BOB, p -> p.hand("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, HELIX, paying("3 Island"));
        game.resolve(targeting("#buried"), targeting("Mind Rot"));
        game.resolve(accepting());
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder("Lava Axe#buried", "Mind Rot");

        game.cast(ALICE, "#fresh", paying("5 Mountain"), targeting(BOB));
        game.resolve(accepting(), accepting(), targeting(BOB));
        assertThat(game.stack()).hasSize(2);
        game.resolveStack();

        // The copy of Mind Rot made Bob discard, and it is not a card, so the Helix did not see it.
        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder("Lava Axe#buried", "Mind Rot");
        assertThat(game.graveyard(ALICE)).containsExactly("Lava Axe#fresh");
    }

    @CardTest("Spellweaver Helix")
    @Rule({"115.1", "400.1", "603.3d"})
    void spellweaverHelixNeedsBothCardsInTheSameGraveyard(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("3 Island").hand(HELIX).graveyard("Lava Axe"))
                .player(BOB, p -> p.graveyard("Mind Rot"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, HELIX, paying("3 Island"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).contains(HELIX);
        assertThat(game.graveyard(ALICE)).containsExactly("Lava Axe");
        assertThat(game.graveyard(BOB)).containsExactly("Mind Rot");
    }

    /** "You may exile": Alice declines, the cards stay in the graveyard, and a Lava Axe then copies nothing. */
    @CardTest(HELIX)
    @Rule({"603.4", "607.2a"})
    void spellweaverHelixMayLeaveTheCardsInTheGraveyard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Island", "5 Mountain")
                                .hand(HELIX, FRESH_AXE)
                                .graveyard(BURIED_AXE, "Mind Rot"))
                .player(BOB, p -> p.hand("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, HELIX, paying("3 Island"));
        game.resolve(targeting(BURIED_AXE), targeting("Mind Rot"));
        game.resolve(declining());
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly(BURIED_AXE, "Mind Rot");

        game.cast(ALICE, FRESH_AXE, paying("5 Mountain"), targeting(BOB));
        assertThat(game.stack()).containsExactly(FRESH_AXE);
    }

    /**
     * Bob exiles one of the two targets in response, so the Helix exiles one card only. There is no other card to copy:
     * nothing happens when Alice casts a Lava Axe, and nobody is asked anything. The Mind Rot that Scrabbling Claws
     * exiled was not exiled with the Helix, so another Mind Rot means nothing to it.
     */
    @CardTest(HELIX)
    @Rule({"607.2a", "608.2b", "608.2d"})
    void spellweaverHelixWithOneCardDoesNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Island", "5 Mountain", "3 Swamp")
                                .hand(HELIX, FRESH_AXE, FRESH_ROT)
                                .graveyard(BURIED_AXE, BURIED_ROT))
                .player(
                        BOB,
                        p -> p.hand("Forest", "Swamp")
                                .battlefield("Scrabbling Claws")
                                .mana("{C}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, HELIX, paying("3 Island"));
        game.resolve(targeting(BURIED_AXE), targeting(BURIED_ROT));
        game.pass();
        game.activate(BOB, "Scrabbling Claws: 2", targeting(BURIED_ROT));
        game.resolve();
        game.resolve(accepting());
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder(BURIED_AXE, BURIED_ROT);
        assertThat(game.hand(BOB)).hasSize(3);

        game.cast(ALICE, FRESH_AXE, paying("5 Mountain"), targeting(BOB));
        game.resolveStack();
        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.hand(BOB)).hasSize(3);
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder(BURIED_AXE, BURIED_ROT);

        game.cast(ALICE, FRESH_ROT, paying("3 Swamp"), targeting(BOB));
        assertThat(game.stack()).containsExactly(FRESH_ROT);
    }

    /** "You may copy the other": Alice declines, and only her Lava Axe resolves. */
    @CardTest(HELIX)
    @Rule("603.5")
    void spellweaverHelixMayCopyNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Island", "5 Mountain")
                                .hand(HELIX, FRESH_AXE)
                                .graveyard(BURIED_AXE, "Mind Rot"))
                .player(BOB, p -> p.hand("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        imprint(game, BURIED_AXE, "Mind Rot");

        game.cast(ALICE, FRESH_AXE, paying("5 Mountain"), targeting(BOB));
        assertThat(game.stack()).containsExactly(HELIX_ABILITY, FRESH_AXE);
        game.resolve(declining());
        assertThat(game.stack()).containsExactly(FRESH_AXE);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.hand(BOB)).containsExactly("Forest");
    }

    /** Alice copies the card and then does not cast the copy: it ceases to exist, and the two cards stay in exile. */
    @CardTest(HELIX)
    @Rule({"704.5e", "707.10a"})
    void spellweaverHelixMayCopyWithoutCastingTheCopy(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Island", "5 Mountain")
                                .hand(HELIX, FRESH_AXE)
                                .graveyard(BURIED_AXE, "Mind Rot"))
                .player(BOB, p -> p.hand("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        imprint(game, BURIED_AXE, "Mind Rot");

        game.cast(ALICE, FRESH_AXE, paying("5 Mountain"), targeting(BOB));
        game.resolve(accepting(), declining());
        assertThat(game.stack()).containsExactly(FRESH_AXE);
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder(BURIED_AXE, "Mind Rot");
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.hand(BOB)).containsExactly("Forest");
        assertThat(game.graveyard(ALICE)).containsExactly(FRESH_AXE);
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder(BURIED_AXE, "Mind Rot");
    }

    /**
     * "Whenever a player casts a card": Bob casts a Lava Axe in his turn. Alice controls the Helix, so she copies the
     * Mind Rot, casts the copy and chooses its target, in the turn of Bob although the copy is a sorcery.
     */
    @CardTest(HELIX)
    @Rule({"307.1", "608.2g", "707.12"})
    void spellweaverHelixGivesTheCopyToItsControllerWhenAnotherPlayerCastsTheCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("3 Island").hand(HELIX).graveyard(BURIED_AXE, "Mind Rot"))
                .player(BOB, p -> p.hand("Lava Axe#his", "Forest").battlefield("5 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        imprint(game, BURIED_AXE, "Mind Rot");
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.hand(BOB)).hasSize(3);

        game.cast(BOB, "#his", paying("5 Mountain"), targeting(ALICE));
        assertThat(game.stack()).containsExactly(HELIX_ABILITY, "Lava Axe#his");
        game.resolve(by(ALICE, accepting()), by(ALICE, accepting()), by(ALICE, targeting(BOB)));
        assertThat(game.stack()).hasSize(2);
        assertThat(game.onStack("Mind Rot")).isControlledBy(ALICE);
        assertThat(game.activePlayer()).isEqualTo(BOB);
        game.resolve(by(BOB, ordering("Forest", "Plains")));
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(15);
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder(BURIED_AXE, "Mind Rot");
    }

    /** The other direction: a Mind Rot is cast, and the copy is a Lava Axe. */
    @CardTest(HELIX)
    @Rule({"608.2g", "707.12"})
    void spellweaverHelixCopiesTheFirstCardWhenTheSecondOneIsCast(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Island", "3 Swamp")
                                .hand(HELIX, FRESH_ROT)
                                .graveyard("Lava Axe", BURIED_ROT))
                .player(BOB, p -> p.hand("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        imprint(game, "Lava Axe", BURIED_ROT);

        game.cast(ALICE, FRESH_ROT, paying("3 Swamp"), targeting(BOB));
        game.resolve(accepting(), accepting(), targeting(BOB));
        assertThat(game.stack()).hasSize(2);
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.hand(BOB)).containsExactly("Forest");
        game.resolve();

        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.graveyard(ALICE)).containsExactly(FRESH_ROT);
    }

    /** A card with another name does not make it trigger, whether it is a sorcery or not. */
    @CardTest(HELIX)
    @Rule({"201.2", "603.4"})
    void spellweaverHelixIgnoresACardWithAnotherName(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Island", "3 Mountain", "2 Forest")
                                .hand(HELIX, "Sizzle", "Grizzly Bears")
                                .graveyard("Lava Axe", "Mind Rot"))
                .player(BOB, p -> p.hand("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        imprint(game, "Lava Axe", "Mind Rot");

        game.cast(ALICE, "Sizzle", paying("3 Mountain"));
        assertThat(game.stack()).containsExactly("Sizzle");
        game.resolve();
        game.cast(ALICE, "Grizzly Bears", paying("2 Forest"));
        assertThat(game.stack()).containsExactly("Grizzly Bears");
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.hand(BOB)).containsExactly("Forest");
    }

    /**
     * The targets are two sorcery cards of one graveyard: not an instant card, not a creature card, not a card of each
     * graveyard. The graveyard of an opponent will do.
     */
    @CardTest(HELIX)
    @Rule({"115.1", "400.1", "601.2c"})
    void spellweaverHelixCannotTargetOtherCardsNorCardsOfTwoGraveyards(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Island").hand(HELIX).graveyard("Lava Axe", "Shock", "Grizzly Bears"))
                .player(BOB, p -> p.graveyard("Mind Rot", "Sizzle", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, HELIX, paying("3 Island"));

        game.assertIllegal(CANNOT_CHOOSE, () -> game.resolve(targeting("Lava Axe"), targeting("Shock")));
        game.assertIllegal(CANNOT_CHOOSE, () -> game.resolve(targeting("Lava Axe"), targeting("Grizzly Bears")));
        game.assertIllegal(CANNOT_CHOOSE, () -> game.resolve(targeting("Mind Rot"), targeting("Forest")));
        game.assertIllegal(CANNOT_CHOOSE, () -> game.resolve(targeting("Lava Axe"), targeting("Mind Rot")));
        assertThat(game.stack()).containsExactly(HELIX);
        game.resolve(targeting("Mind Rot"), targeting("Sizzle"));
        game.resolve(accepting());

        assertThat(game.exile(BOB)).containsExactlyInAnyOrder("Mind Rot", "Sizzle");
        assertThat(game.graveyard(BOB)).containsExactly("Forest");
        assertThat(game.graveyard(ALICE)).containsExactly("Lava Axe", "Shock", "Grizzly Bears");
    }

    /** The same two cards as in the test above, in the graveyard of Bob alone: now the ability has its targets. */
    @CardTest(HELIX)
    @Rule({"115.1", "400.1"})
    void spellweaverHelixTakesBothCardsFromTheGraveyardOfAnOpponent(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("3 Island", "5 Mountain").hand(HELIX, FRESH_AXE))
                .player(BOB, p -> p.hand("Forest").graveyard(BURIED_AXE, "Mind Rot"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        imprint(game, BURIED_AXE, "Mind Rot");
        assertThat(game.exile(BOB)).containsExactlyInAnyOrder(BURIED_AXE, "Mind Rot");
        assertThat(game.graveyard(BOB)).isEmpty();

        // Alice casts the copy of the card that Bob owns.
        game.cast(ALICE, FRESH_AXE, paying("5 Mountain"), targeting(BOB));
        game.resolve(accepting(), accepting(), targeting(BOB));
        assertThat(game.onStack("Mind Rot")).isControlledBy(ALICE);
        game.resolveStack();
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.exile(BOB)).containsExactlyInAnyOrder(BURIED_AXE, "Mind Rot");
    }

    /** One sorcery card and an instant card in the only graveyard with cards: no targets, so no ability. */
    @CardTest(HELIX)
    @Rule("603.3d")
    void spellweaverHelixNeedsTwoSorceryCards(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("3 Island").hand(HELIX).graveyard("Lava Axe", "Shock"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, HELIX, paying("3 Island"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).contains(HELIX);
        assertThat(game.graveyard(ALICE)).containsExactly("Lava Axe", "Shock");
        assertThat(game.exile(ALICE)).isEmpty();
    }

    /**
     * Both exiled cards are Lava Axes: a third one makes it trigger once, for one copy. Either card is "the other" of
     * the other one, so Alice says which one she copies.
     */
    @CardTest(HELIX)
    @Rule({"201.2", "603.2c"})
    void spellweaverHelixMakesOneCopyWhenBothCardsHaveTheName(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Island", "5 Mountain")
                                .hand(HELIX, FRESH_AXE)
                                .graveyard("Lava Axe#one", "Lava Axe#two"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        imprint(game, "#one", "#two");

        game.cast(ALICE, FRESH_AXE, paying("5 Mountain"), targeting(BOB));
        assertThat(game.stack()).containsExactly(HELIX_ABILITY, FRESH_AXE);
        game.resolve(accepting(), choosing("#two"), accepting(), targeting(BOB));
        assertThat(game.stack()).hasSize(2);
        game.resolveStack();

        assertThat(game.life(BOB)).isEqualTo(10);
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder("Lava Axe#one", "Lava Axe#two");
    }

    /** The Helix is destroyed with its ability on the stack: the ability still knows the cards, and copies one. */
    @CardTest(HELIX)
    @Rule({"113.7a", "608.2h"})
    void spellweaverHelixStillCopiesAfterItLeftTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Island", "5 Mountain")
                                .hand(HELIX, FRESH_AXE)
                                .graveyard(BURIED_AXE, "Mind Rot"))
                .player(BOB, p -> p.hand("Shatter", "Forest").battlefield("2 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        imprint(game, BURIED_AXE, "Mind Rot");

        game.cast(ALICE, FRESH_AXE, paying("5 Mountain"), targeting(BOB));
        game.pass();
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting(HELIX));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly(HELIX);
        assertThat(game.stack()).containsExactly(HELIX_ABILITY, FRESH_AXE);

        game.resolve(accepting(), accepting(), targeting(BOB));
        assertThat(game.stack()).hasSize(2);
        game.resolveStack();
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(15);
    }

    /** The copy of Blaze is cast without paying its mana cost, so X is 0: it deals no damage and taps no land. */
    @CardTest(HELIX)
    @Rule({"107.3b", "118.9"})
    void spellweaverHelixCastsACopyWithXEqualToZero(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Island", "3 Swamp", "4 Mountain")
                                .hand(HELIX, FRESH_ROT)
                                .graveyard("Blaze", BURIED_ROT))
                .player(BOB, p -> p.hand("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        imprint(game, "Blaze", BURIED_ROT);

        game.cast(ALICE, FRESH_ROT, paying("3 Swamp"), targeting(BOB));
        game.resolve(accepting(), accepting(), targeting(BOB));
        assertThat(game.stack()).hasSize(2);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Mountain")).isUntapped();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.stack()).containsExactly(FRESH_ROT);
    }
}
