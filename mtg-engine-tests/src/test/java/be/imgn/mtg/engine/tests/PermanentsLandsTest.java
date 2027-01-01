package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.keeping;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.producing;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.BEGINNING_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DRAW;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

class PermanentsLandsTest {
    @CardTest(table = """
            Plains   | {W}
            Island   | {U}
            Swamp    | {B}
            Mountain | {R}
            Forest   | {G}
            """)
    @Rule({"305.6", "605.3b", "110.5b"})
    void basicLandTapsForItsMana(Scenario scenario, String land, String mana) {
        var game = scenario.player(ALICE, p -> p.hand(land)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, land);
        assertThat(game.permanent(land)).isUntapped();

        game.activate(ALICE, land);
        assertThat(game.mana(ALICE)).isEqualTo(mana);
        assertThat(game.permanent(land)).isTapped();
        assertThat(game.stack()).isEmpty();
        game.assertIllegal("already tapped", () -> game.activate(ALICE, land));
    }

    @CardTest(table = """
            Coastal Tower  | white | {W} | blue  | {U}
            Elfhame Palace | green | {G} | white | {W}
            Salt Marsh     | blue  | {U} | black | {B}
            Shivan Oasis   | red   | {R} | green | {G}
            Urborg Volcano | black | {B} | red   | {R}
            """)
    void landTapsForOneOfTwoColors(
            Scenario scenario, String land, String first, String firstMana, String second, String secondMana) {
        var game = scenario.player(ALICE, p -> p.battlefield(land + "#one"))
                .player(BOB, p -> p.battlefield(land + "#two"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, land + "#one", producing(first));
        assertThat(game.mana(ALICE)).isEqualTo(firstMana);
        assertThat(game.permanent(land + "#one")).isTapped();

        game.pass();
        game.activate(BOB, land + "#two", producing(second));
        assertThat(game.mana(BOB)).isEqualTo(secondMana);
    }

    @CardTest(table = """
            Coastal Tower  | red
            Elfhame Palace | blue
            Salt Marsh     | green
            Shivan Oasis   | white
            Urborg Volcano | white
            """)
    @Rule({"614.1c", "603.6d"})
    void landWithTwoColorsEntersTapped(Scenario scenario, String land, String otherColor) {
        var game = scenario.player(ALICE, p -> p.hand(land + "#new").battlefield(land + "#old"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "#old", producing(otherColor)));

        game.activate(ALICE, "#old", producing(landColor(land)));
        game.play(ALICE, "#new");
        assertThat(game.permanent("#new")).isTapped();
        assertThat(game.stack()).isEmpty();
    }

    private static String landColor(String land) {
        return switch (land) {
            case "Coastal Tower", "Elfhame Palace" -> "white";
            case "Salt Marsh", "Urborg Volcano" -> "black";
            default -> "red";
        };
    }

    @CardTest(table = """
            Urza's Mine        | Urza's Power Plant | Urza's Tower       | {C}{C}
            Urza's Power Plant | Urza's Mine        | Urza's Tower       | {C}{C}
            Urza's Tower       | Urza's Mine        | Urza's Power Plant | {C}{C}{C}
            """)
    @Rule("614.15")
    void urzasLandAddsMoreManaWithTheOthers(Scenario scenario, String land, String second, String third, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(land).tapped(second, third))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, land);
        assertThat(game.mana(ALICE)).isEqualTo(mana);
    }

    @CardTest(table = """
            Urza's Mine        | Urza's Power Plant | Urza's Tower
            Urza's Mine        | Urza's Tower       | Urza's Power Plant
            Urza's Power Plant | Urza's Mine        | Urza's Tower
            Urza's Power Plant | Urza's Tower       | Urza's Mine
            Urza's Tower       | Urza's Mine        | Urza's Power Plant
            Urza's Tower       | Urza's Power Plant | Urza's Mine
            """)
    void urzasLandAddsOneManaIfAnOpponentHasOneOfTheOthers(
            Scenario scenario, String land, String second, String third) {
        var game = scenario.player(ALICE, p -> p.battlefield(land, second))
                .player(BOB, p -> p.battlefield(third))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, land);
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
    }

    @CardTest(table = """
            City of Brass | white | {W}
            City of Brass | blue  | {U}
            City of Brass | black | {B}
            City of Brass | red   | {R}
            City of Brass | green | {G}
            """)
    @Rule({"603.3", "605.5a"})
    void cityOfBrassAddsAnyColorAndDamagesItsController(Scenario scenario, String land, String color, String mana) {
        var game = scenario.player(ALICE).player(BOB, p -> p.battlefield(land)).startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.activate(BOB, land, producing(color));
        assertThat(game.mana(BOB)).isEqualTo(mana);
        assertThat(game.stack()).containsExactly("ability of City of Brass");
        assertThat(game.life(BOB)).isEqualTo(20);

        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("City of Brass")
    @Rule("603.3")
    void cityOfBrassTriggersAboveTheSpellItPaysFor(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Giant Growth").battlefield("City of Brass", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Giant Growth", paying("City of Brass"), producing("green"), targeting("Grizzly Bears"));
        assertThat(game.stack()).containsExactly("ability of City of Brass", "Giant Growth");
    }

    @CardTest("City of Brass")
    @Rule("508.1f")
    void cityOfBrassTriggersWhenItAttacks(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("City of Brass").attached("Living Terrain", "City of Brass"))
                .player(BOB)
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.advanceTo(DECLARE_ATTACKERS, attacking("City of Brass"));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.mana(ALICE)).isEmpty();
    }

    @CardTest("Blood Moon")
    @Rule({"305.7", "305.8", "305.6"})
    void bloodMoonMakesNonbasicLandsMountains(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Blood Moon", "Urza's Tower", "Forest"))
                .player(BOB, p -> p.battlefield("City of Brass"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Urza's Tower")).hasExactTypes("land", "mountain");
        assertThat(game.permanent("City of Brass")).hasExactTypes("land", "mountain");
        assertThat(game.permanent("Forest")).hasExactTypes("basic", "land", "forest");

        game.activate(ALICE, "Urza's Tower");
        assertThat(game.mana(ALICE)).isEqualTo("{R}");

        game.pass();
        game.activate(BOB, "City of Brass");
        assertThat(game.mana(BOB)).isEqualTo("{R}");
        assertThat(game.stack()).isEmpty();
    }

    /** Ruling: a nonbasic land loses an ability that makes it enter tapped before it can apply. */
    @CardTest("Blood Moon")
    @Rule({"614.12", "305.7"})
    void bloodMoonStopsLandsFromEnteringTapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Coastal Tower").battlefield("Blood Moon"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Coastal Tower");
        assertThat(game.permanent("Coastal Tower")).isUntapped().hasExactTypes("land", "mountain");
    }

    /** Ruling: a nonbasic land loses an ability that triggers "when" it enters before it can trigger. */
    @CardTest("Blood Moon")
    @Rule({"603.6a", "305.7"})
    void bloodMoonStopsLandsFromTriggeringAsTheyEnter(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Adventurer's Inn", "Demystify")
                                .battlefield("Blood Moon")
                                .mana("{W}"))
                .player(BOB, p -> p.hand("Adventurer's Inn"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Adventurer's Inn");
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.permanent("Adventurer's Inn"))
                .hasExactTypes("land", "mountain")
                .hasAbilities(1);

        // It has the ability again without Blood Moon, but it has already entered.
        game.cast(ALICE, "Demystify", targeting("Blood Moon"));
        game.resolveStack();
        assertThat(game.permanent("Adventurer's Inn"))
                .hasExactTypes("land", "town")
                .hasAbilities(2);
        assertThat(game.life(ALICE)).isEqualTo(20);

        // The same land triggers when Blood Moon is not there.
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.play(BOB, "Adventurer's Inn");
        game.resolveStack();
        assertThat(game.life(BOB)).isEqualTo(22);
    }

    /**
     * Ruling: nonbasic lands lose their other land types and abilities, and gain the type and the mana of a Mountain.
     */
    @CardTest("Blood Moon")
    @Rule({"305.7", "305.6"})
    void bloodMoonTakesOtherLandTypesAndAbilities(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Blood Moon", "Sunlit Marsh", "Shizo, Death's Storehouse", "Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Sunlit Marsh"))
                .hasExactTypes("land", "mountain")
                .hasAbilities(1);
        assertThat(game.permanent("Shizo, Death's Storehouse")).hasAbilities(1);
        assertThat(game.permanent("Plains"))
                .hasExactTypes("basic", "land", "plains")
                .hasAbilities(1);

        game.activate(ALICE, "Sunlit Marsh");
        assertThat(game.mana(ALICE)).isEqualTo("{R}");
        game.activate(ALICE, "Shizo, Death's Storehouse");
        assertThat(game.mana(ALICE)).isEqualTo("{R}{R}");
    }

    /** Ruling: the lands do not become basic, stay legendary, and are not named Mountain. */
    @CardTest("Blood Moon")
    @Rule({"305.7", "704.5j"})
    void bloodMoonLeavesNamesAndSupertypes(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shizo, Death's Storehouse#new")
                                .battlefield(
                                        "Blood Moon",
                                        "Shizo, Death's Storehouse#old",
                                        "Okina, Temple to the Grandfathers",
                                        "Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        // Different names, so that the legend rule keeps both.
        assertThat(game.permanent("#old")).hasExactTypes("legendary", "land", "mountain");
        assertThat(game.permanent("Okina, Temple to the Grandfathers")).hasExactTypes("legendary", "land", "mountain");

        // The same name, and still legendary.
        game.play(ALICE, "#new", keeping("#new"));
        assertThat(game.graveyard(ALICE)).containsExactly("Shizo, Death's Storehouse#old");
        assertThat(game.permanent("#new")).hasExactTypes("legendary", "land", "mountain");
        assertThat(game.permanent("Okina, Temple to the Grandfathers")).isUntapped();
        assertThat(game.permanent("Mountain")).hasExactTypes("basic", "land", "mountain");
    }

    @CardTest("Blood Moon")
    @Rule("305.7")
    void bloodMoonLeavesOtherCardTypesAndEndsWithIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Demystify")
                                .battlefield("Blood Moon", "Coastal Tower")
                                .attached("Living Terrain", "Coastal Tower")
                                .mana("{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Coastal Tower"))
                .hasExactTypes("land", "mountain", "creature", "treefolk")
                .hasPowerToughness(5, 6);

        game.cast(ALICE, "Demystify", targeting("Blood Moon"));
        game.resolve();
        assertThat(game.permanent("Coastal Tower")).hasExactTypes("land", "creature", "treefolk");
        game.activate(ALICE, "Coastal Tower", producing("blue"));
        assertThat(game.mana(ALICE)).isEqualTo("{U}");
    }

    @CardTest("Choke")
    @Rule("502.3")
    void chokeKeepsIslandsTapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Choke").tapped("Island#alice"))
                .player(BOB, p -> p.tapped("Island#bob", "Forest", "Grizzly Bears"))
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("#bob")).isTapped();
        assertThat(game.permanent("Forest")).isUntapped();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("#alice")).isTapped();
    }

    @CardTest("Living Terrain")
    @Rule({"205.1b", "105.3", "302.6"})
    void livingTerrainMakesALandATreefolk(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Living Terrain", "Demystify")
                                .battlefield("Island#other", "Plains")
                                .mana("{G}{G}{G}{G}"))
                .player(BOB, p -> p.battlefield("Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Living Terrain", targeting("Swamp"));
        game.resolve();
        assertThat(game.permanent("Swamp"))
                .hasPowerToughness(5, 6)
                .hasExactColors("green")
                .hasExactTypes("basic", "land", "swamp", "creature", "treefolk")
                .isControlledBy(BOB);
        assertThat(game.permanent("#other"))
                .hasExactTypes("basic", "land", "island")
                .hasExactColors();

        game.pass();
        game.activate(BOB, "Swamp");
        assertThat(game.mana(BOB)).isEqualTo("{B}");
        game.pass();

        game.advanceTo(POSTCOMBAT_MAIN);
        game.cast(ALICE, "Demystify", paying("Plains"), targeting("Living Terrain"));
        game.resolve();
        assertThat(game.permanent("Swamp"))
                .hasExactTypes("basic", "land", "swamp")
                .hasExactColors();
    }

    @CardTest("Living Terrain")
    @Rule("302.6")
    void livingTerrainGivesSummoningSicknessToANewLand(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Living Terrain", "Forest").mana("{G}{G}{G}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Forest");
        game.cast(ALICE, "Living Terrain", targeting("Forest"));
        game.resolve();
        game.assertIllegal("is new under the control", () -> game.activate(ALICE, "Forest"));
    }

    @CardTest("Fertile Ground")
    @Rule({"605.1b", "605.4a", "106.12a"})
    void fertileGroundAddsAnyColor(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Fertile Ground").mana("{G}{G}"))
                .player(BOB, p -> p.battlefield("Swamp#rich", "Swamp#poor"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Fertile Ground", targeting("#rich"));
        game.resolve();
        assertThat(game.permanent("Fertile Ground")).isAttachedTo("Swamp#rich");

        game.pass();
        game.activate(BOB, "#poor");
        assertThat(game.mana(BOB)).isEqualTo("{B}");
        game.activate(BOB, "#rich", producing("black"), producing("blue"));
        assertThat(game.mana(BOB)).isEqualTo("{U}{B}{B}");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.stack()).isEmpty();
    }

    @CardTest({"Fertile Ground", "Living Terrain"})
    @Rule({"303.4a", "702.5a"})
    void enchantLandCannotTargetACreature(Scenario scenario, String aura) {
        var game = scenario.player(ALICE, p -> p.hand(aura).battlefield("4 Forest", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.cast(ALICE, aura, targeting("Grizzly Bears")));
    }

    @CardTest("Vernal Bloom")
    @Rule({"605.1b", "605.4a", "106.12a"})
    void vernalBloomDoublesTheManaOfForests(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Vernal Bloom", "Forest#alice", "Island"))
                .player(BOB, p -> p.battlefield("Forest#bob"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Island");
        assertThat(game.mana(ALICE)).isEqualTo("{U}");
        game.activate(ALICE, "#alice");
        assertThat(game.mana(ALICE)).isEqualTo("{U}{G}{G}");
        assertThat(game.stack()).isEmpty();

        game.pass();
        game.activate(BOB, "#bob");
        assertThat(game.mana(BOB)).isEqualTo("{G}{G}");
        assertThat(game.mana(ALICE)).isEqualTo("{U}{G}{G}");
    }

    @CardTest("Star Compass")
    @Rule("614.1c")
    void starCompassEntersTapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Star Compass").mana("{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Star Compass");
        game.resolve();
        assertThat(game.permanent("Star Compass")).isTapped();
    }

    @CardTest("Star Compass")
    @Rule("106.7")
    void starCompassAddsAColorOfYourBasicLands(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Star Compass", "Forest", "Coastal Tower")
                                .tapped("Mountain"))
                .player(BOB, p -> p.battlefield("Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Star Compass", producing("blue")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Star Compass", producing("black")));
        game.activate(ALICE, "Star Compass", producing("red"));
        assertThat(game.mana(ALICE)).isEqualTo("{R}");
    }

    @CardTest("Star Compass")
    @Rule({"106.5", "106.7"})
    void starCompassAddsNothingWithoutABasicLand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Star Compass", "Coastal Tower"))
                .player(BOB, p -> p.battlefield("Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Star Compass");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent("Star Compass")).isTapped();
    }

    @CardTest("Star Compass")
    @Rule({"106.5", "106.7", "106.1a"})
    void starCompassAddsNothingIfYourBasicLandProducesColorlessMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Star Compass", "Wastes"))
                .player(BOB, p -> p.battlefield("Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Wastes");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        game.activate(ALICE, "Star Compass");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        assertThat(game.permanent("Star Compass")).isTapped();
    }

    @CardTest("Star Compass")
    @Rule({"106.7", "106.1a"})
    void starCompassIgnoresTheColorlessManaOfABasicLand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Star Compass", "Wastes", "Forest", "Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Star Compass", producing("colorless")));
        game.activate(ALICE, "Star Compass", producing("red"));
        assertThat(game.mana(ALICE)).isEqualTo("{R}");
    }

    @CardTest(table = """
            Mystic Gate | Plains | white | 1 | {W}{W}
            Mystic Gate | Island | blue  | 2 | {W}{U}
            Mystic Gate | Plains | white | 3 | {U}{U}
            """)
    @Rule({"605.1a", "605.3b", "107.4e"})
    void filterLandAddsOneOfItsPairs(
            Scenario scenario, String land, String payment, String paid, String choice, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(land, payment, "Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, land + ": 2", paying(payment), producing(paid), producing(choice));
        assertThat(game.mana(ALICE)).isEqualTo(mana);
        assertThat(game.permanent(land)).isTapped();
        assertThat(game.permanent(payment)).isTapped();
        assertThat(game.permanent("Forest")).isUntapped();
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Mystic Gate")
    @Rule("107.4e")
    void mysticGateNeedsWhiteOrBlueMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mystic Gate", "Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Mystic Gate: 2", paying("Forest")));
        assertThat(game.permanent("Mystic Gate")).isUntapped();
    }

    @CardTest("Mystic Gate")
    @Rule("605.1a")
    void mysticGateAddsColorlessManaAlone(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Mystic Gate"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Mystic Gate: 2", producing("1")));
        game.activate(ALICE, "Mystic Gate: 1");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        assertThat(game.permanent("Mystic Gate")).isTapped();
    }

    @CardTest("Sanctimony")
    @Rule({"106.12a", "605.5a"})
    void sanctimonyGainsLifeForAnOpponentsMountain(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sanctimony", "Mountain#alice"))
                .player(BOB, p -> p.battlefield("Mountain#first", "Mountain#second", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "#alice");
        assertThat(game.stack()).isEmpty();

        game.pass();
        game.activate(BOB, "Forest");
        assertThat(game.stack()).isEmpty();

        game.activate(BOB, "#first");
        assertThat(game.stack()).containsExactly("ability of Sanctimony");
        game.resolve(accepting());
        assertThat(game.life(ALICE)).isEqualTo(21);

        game.pass();
        game.activate(BOB, "#second");
        game.resolve(declining());
        assertThat(game.life(ALICE)).isEqualTo(21);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Dingus Egg")
    @Rule("603.6c")
    void dingusEggDamagesTheControllerOfTheLand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Stone Rain", "Demolish")
                                .battlefield("Dingus Egg", "Forest", "4 Mountain")
                                .mana("{R}{R}{R}"))
                .player(BOB, p -> p.battlefield("Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Stone Rain", targeting("Swamp"));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Dingus Egg");
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);

        game.cast(ALICE, "Demolish", paying("4 Mountain"), targeting("Forest"));
        game.resolveStack();
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest("Dingus Egg")
    @Rule({"603.10a", "400.3"})
    void dingusEggDamagesTheControllerEvenIfAnotherPlayerOwnsTheLand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Stone Rain")
                                .battlefield("Dingus Egg")
                                .attached("Confiscate", "Forest")
                                .mana("{R}{R}{R}"))
                .player(BOB, p -> p.battlefield("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Stone Rain", targeting("Forest"));
        game.resolveStack();
        assertThat(game.graveyard(BOB)).containsExactly("Forest");
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Dingus Egg")
    @Rule("603.6c")
    void dingusEggIgnoresOtherCardsAndOtherZones(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shock", "Raging Goblin", "Boomerang")
                                .battlefield("Dingus Egg")
                                .mana("{R}{U}{U}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Boomerang", targeting("Swamp"));
        game.resolve();
        assertThat(game.hand(BOB)).containsExactly("Swamp");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Sacred Ground")
    @Rule("603.6c")
    void sacredGroundReturnsALandThatAnOpponentDestroys(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sacred Ground").tapped("Forest"))
                .player(BOB, p -> p.hand("Stone Rain").mana("{R}{R}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Stone Rain", targeting("Forest"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Forest");
        assertThat(game.stack()).containsExactly("ability of Sacred Ground");

        game.resolve();
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.permanent("Forest")).isControlledBy(ALICE).isUntapped();
    }

    @CardTest("Sacred Ground")
    void sacredGroundIgnoresYourOwnSpellsAndCosts(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Stone Rain")
                                .battlefield("Sacred Ground", "Forest", "Island", "Spitting Spider")
                                .mana("{R}{R}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Stone Rain", targeting("Forest"));
        game.resolve();
        assertThat(game.stack()).isEmpty();

        game.activate(ALICE, "Spitting Spider", sacrificing("Island"));
        assertThat(game.stack()).containsExactly("ability of Spitting Spider");
        assertThat(game.graveyard(ALICE)).containsExactly("Forest", "Stone Rain", "Island");
    }

    @CardTest("Sacred Ground")
    void sacredGroundIgnoresTheLandsOfOthers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sacred Ground"))
                .player(BOB, p -> p.hand("Stone Rain").battlefield("Forest").mana("{R}{R}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Stone Rain", targeting("Forest"));
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Forest", "Stone Rain");
    }

    @CardTest("Spreading Algae")
    @Rule({"603.2e", "704.5m", "603.6c"})
    void spreadingAlgaeDestroysATappedSwampAndReturns(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Spreading Algae").battlefield("Forest").mana("{G}"))
                .player(BOB, p -> p.battlefield("Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Spreading Algae", targeting("Forest")));
        game.cast(ALICE, "Spreading Algae", targeting("Swamp"));
        game.resolve();
        assertThat(game.permanent("Spreading Algae")).isAttachedTo("Swamp");
        assertThat(game.stack()).isEmpty();

        game.pass();
        game.activate(BOB, "Swamp");
        assertThat(game.mana(BOB)).isEqualTo("{B}");
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Swamp");
        assertThat(game.graveyard(ALICE)).containsExactly("Spreading Algae");

        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Spreading Algae");
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    @CardTest("Spreading Algae")
    @Rule("603.6c")
    void spreadingAlgaeReturnsOnlyFromTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Spreading Algae#new")
                                .attached("Spreading Algae#old", "Swamp")
                                .mana("{G}"))
                .player(BOB, p -> p.hand("Mana Leak", "Demystify").battlefield("Swamp", "2 Island", "Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#new", targeting("Swamp"));
        game.pass();
        game.cast(BOB, "Mana Leak", paying("2 Island"), targeting("#new"));
        game.resolve(declining());
        assertThat(game.graveyard(ALICE)).containsExactly("Spreading Algae#new");
        assertThat(game.stack()).isEmpty();

        game.pass();
        game.cast(BOB, "Demystify", paying("Plains"), targeting("#old"));
        game.resolveStack();
        assertThat(game.hand(ALICE)).containsExactly("Spreading Algae#old");
        assertThat(game.permanent("Swamp")).isUntapped();
    }

    @CardTest("Trade Routes")
    @Rule("400.3")
    void tradeRoutesReturnsYourLandToItsOwner(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Trade Routes", "Island")
                                .attached("Confiscate", "Swamp")
                                .mana("{C}{C}"))
                .player(BOB, p -> p.battlefield("Swamp", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Trade Routes: 1", targeting("Forest")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Trade Routes: 1", targeting("Trade Routes")));

        game.activate(ALICE, "Trade Routes: 1", targeting("Island"));
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Island");

        game.activate(ALICE, "Trade Routes: 1", targeting("Swamp"));
        game.resolve();
        assertThat(game.hand(BOB)).containsExactly("Swamp");
        assertThat(game.mana(ALICE)).isEmpty();
    }

    @CardTest("Trade Routes")
    @Rule("701.9a")
    void tradeRoutesDrawsForADiscardedLand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Island", "Forest", "Shock")
                                .library("Grizzly Bears", "Swamp")
                                .battlefield("Trade Routes")
                                .mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Trade Routes: 2", discarding("Shock")));
        game.activate(ALICE, "Trade Routes: 2", discarding("Island"));
        assertThat(game.graveyard(ALICE)).containsExactly("Island");
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Forest", "Shock", "Grizzly Bears");
        assertThat(game.mana(ALICE)).isEmpty();
    }

    @CardTest("Karma")
    @Rule({"503.1a", "120.8"})
    void karmaDamagesEachPlayerForTheirSwamps(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Karma", "Swamp"))
                .player(BOB, p -> p.battlefield("3 Swamp", "Forest"))
                .player(CAROL, p -> p.battlefield("Forest"))
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(17);

        game.advanceTo(CAROL, DRAW);
        assertThat(game.life(CAROL)).isEqualTo(20);

        game.advanceTo(ALICE, DRAW);
        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.life(BOB)).isEqualTo(17);
    }

    @CardTest("Karma")
    @Rule("608.2h")
    void karmaCountsSwampsAsItResolves(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Karma"))
                .player(BOB, p -> p.battlefield("Trade Routes", "3 Swamp", "Forest"))
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);
        game.activate(BOB, "Trade Routes: 1", paying("Forest"), targeting("Swamp"));
        game.resolveStack();
        assertThat(game.life(BOB)).isEqualTo(18);
    }
}
