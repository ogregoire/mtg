package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.finding;
import static be.imgn.mtg.engine.testing.Answers.modes;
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

class MirrodinEntwineTest {
    // Dream's Grip

    @CardTest("Dream's Grip")
    @Rule({"700.2a", "701.26a", "601.2f"})
    void dreamsGripTapsAnyPermanentForItsManaCostOnly(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Dream's Grip#one", "Dream's Grip#two", "Dream's Grip#three")
                                .battlefield("Island#a", "Island#b", "Island#c", "Island#spare"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Forest", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#one", modes(1), paying("#a"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).isTapped();
        assertThat(game.permanent("Forest")).isUntapped();
        assertThat(game.permanent("Spellbook")).isUntapped();

        game.cast(ALICE, "#two", modes(1), paying("#b"), targeting("Forest"));
        game.resolve();
        assertThat(game.permanent("Forest")).isTapped();

        game.cast(ALICE, "#three", modes(1), paying("#c"), targeting("Spellbook"));
        game.resolve();
        assertThat(game.permanent("Spellbook")).isTapped();
        assertThat(game.permanent("#spare")).isUntapped();
        assertThat(game.graveyard(ALICE)).hasSize(3);
    }

    @CardTest("Dream's Grip")
    @Rule({"700.2a", "700.2c"})
    void dreamsGripUntapsTargetPermanent(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Dream's Grip").battlefield("Island").tapped("Grizzly Bears", "Hill Giant"))
                .player(BOB, p -> p.tapped("Savannah Lions"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Dream's Grip", modes(2), paying("Island"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).isUntapped();
        assertThat(game.permanent("Hill Giant")).isTapped();
        assertThat(game.permanent("Savannah Lions")).isTapped();
    }

    @CardTest("Dream's Grip")
    @Rule({"702.42a", "702.42b", "601.2c"})
    void dreamsGripEntwinedTapsOnePermanentAndUntapsAnother(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Dream's Grip").battlefield("2 Island").tapped("Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(
                ALICE,
                "Dream's Grip",
                modes(1, 2),
                paying("2 Island"),
                targeting("Grizzly Bears"),
                targeting("Hill Giant"));
        assertThat(game.battlefield(ALICE)).containsExactly("Island", "Island", "Hill Giant");
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).isTapped();
        assertThat(game.permanent("Hill Giant")).isUntapped();
        assertThat(game.graveyard(ALICE)).containsExactly("Dream's Grip");
    }

    @CardTest("Dream's Grip")
    @Rule({"702.42b", "608.2c"})
    void dreamsGripEntwinedOnOnePermanentTapsItThenUntapsIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Dream's Grip").battlefield("2 Island", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(
                ALICE,
                "Dream's Grip",
                modes(1, 2),
                paying("2 Island"),
                targeting("Grizzly Bears"),
                targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).isUntapped();
    }

    @CardTest("Dream's Grip")
    @Rule({"702.42a", "601.2h", "118.3"})
    void dreamsGripCannotHaveBothModesWithoutTheEntwineCost(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Dream's Grip").battlefield("Island").tapped("Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot pay",
                () -> game.cast(
                        ALICE,
                        "Dream's Grip",
                        modes(1, 2),
                        paying("Island"),
                        targeting("Grizzly Bears"),
                        targeting("Hill Giant")));

        assertThat(game.hand(ALICE)).containsExactly("Dream's Grip");
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Island")).isUntapped();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();
        assertThat(game.permanent("Hill Giant")).isTapped();
    }

    // Roar of the Kha

    @CardTest("Roar of the Kha")
    @Rule({"700.2a", "611.2c", "514.2"})
    void roarOfTheKhaPumpsTheCreaturesOfItsControllerUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Roar of the Kha", "Savannah Lions")
                                .battlefield("3 Plains", "Grizzly Bears#mine")
                                .tapped("Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#theirs"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Roar of the Kha", modes(1), paying("2 Plains"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears#mine")).hasPowerToughness(3, 3).hasNoAbilities();
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(4, 4).isTapped();
        assertThat(game.permanent("#theirs")).hasPowerToughness(2, 2);

        game.cast(ALICE, "Savannah Lions", paying("Plains"));
        game.resolve();
        assertThat(game.permanent("Savannah Lions")).hasPowerToughness(2, 1);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears#mine")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
    }

    @CardTest("Roar of the Kha")
    @Rule("700.2a")
    void roarOfTheKhaUntapsOnlyTheCreaturesOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Roar of the Kha")
                                .battlefield("2 Plains")
                                .tapped("Grizzly Bears", "Hill Giant", "Spellbook", "Forest"))
                .player(BOB, p -> p.tapped("Savannah Lions"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Roar of the Kha", modes(2), paying("2 Plains"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).isUntapped().hasPowerToughness(2, 2);
        assertThat(game.permanent("Hill Giant")).isUntapped().hasPowerToughness(3, 3);
        assertThat(game.permanent("Spellbook")).isTapped();
        assertThat(game.permanent("Forest")).isTapped();
        assertThat(game.permanent("Savannah Lions")).isTapped();
    }

    @CardTest("Roar of the Kha")
    @Rule({"702.42a", "702.42b"})
    void roarOfTheKhaEntwinedPumpsAndUntaps(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Roar of the Kha").battlefield("4 Plains").tapped("Grizzly Bears"))
                .player(BOB, p -> p.tapped("Savannah Lions"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Roar of the Kha", modes(1, 2), paying("4 Plains"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).isUntapped().hasPowerToughness(3, 3);
        assertThat(game.permanent("Savannah Lions")).isTapped().hasPowerToughness(2, 1);
    }

    @CardTest("Roar of the Kha")
    @Rule({"702.42a", "601.2h", "118.3"})
    void roarOfTheKhaCannotHaveBothModesWithoutTheEntwineCost(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Roar of the Kha")
                                .battlefield("2 Plains", "2 Island")
                                .tapped("Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        // The entwine cost {1}{W} needs a second white mana after the {W} of the mana cost.
        game.assertIllegal(
                "cannot pay", () -> game.cast(ALICE, "Roar of the Kha", modes(1, 2), paying("Plains", "2 Island")));
        game.assertIllegal(
                "cannot pay", () -> game.cast(ALICE, "Roar of the Kha", modes(1, 2), paying("Plains", "Island")));

        assertThat(game.hand(ALICE)).containsExactly("Roar of the Kha");
        assertThat(game.permanent("Grizzly Bears")).isTapped().hasPowerToughness(2, 2);
    }

    // One Dozen Eyes

    @CardTest("One Dozen Eyes")
    @Rule({"700.2a", "111.1"})
    void oneDozenEyesCreatesABeast(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("One Dozen Eyes").battlefield("6 Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "One Dozen Eyes", modes(1), paying("6 Forest"));
        game.resolve();

        assertThat(game.battlefield(ALICE))
                .filteredOn(name -> !"Forest".equals(name))
                .containsExactly("Beast Token");
        assertThat(game.permanent("Beast Token"))
                .hasPowerToughness(5, 5)
                .hasExactColors("green")
                .hasExactTypes("creature", "beast")
                .hasNoAbilities()
                .isControlledBy(ALICE)
                .isUntapped();
        assertThat(game.battlefield(BOB)).isEmpty();
    }

    @CardTest("One Dozen Eyes")
    @Rule({"700.2a", "111.1"})
    void oneDozenEyesCreatesFiveInsects(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("One Dozen Eyes").battlefield("6 Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "One Dozen Eyes", modes(2), paying("6 Forest"));
        game.resolve();

        assertThat(game.battlefield(ALICE))
                .filteredOn(name -> !"Forest".equals(name))
                .containsExactly("Insect Token", "Insect Token", "Insect Token", "Insect Token", "Insect Token");
        assertThat(game.permanent("Insect Token"))
                .hasPowerToughness(1, 1)
                .hasExactColors("green")
                .hasExactTypes("creature", "insect")
                .hasNoAbilities()
                .isControlledBy(ALICE);
    }

    @CardTest("One Dozen Eyes")
    @Rule({"702.42a", "702.42b"})
    void oneDozenEyesEntwinedCreatesTheBeastThenTheInsects(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("One Dozen Eyes").battlefield("9 Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "One Dozen Eyes", modes(1, 2), paying("9 Forest"));
        game.resolve();

        assertThat(game.battlefield(ALICE))
                .filteredOn(name -> !"Forest".equals(name))
                .containsExactly(
                        "Beast Token", "Insect Token", "Insect Token", "Insect Token", "Insect Token", "Insect Token");
        assertThat(game.graveyard(ALICE)).containsExactly("One Dozen Eyes");
    }

    @CardTest("One Dozen Eyes")
    @Rule({"702.42a", "601.2h", "118.3"})
    void oneDozenEyesEntwineCostNeedsGreenMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("One Dozen Eyes").battlefield("3 Forest", "6 Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        // {5}{G} and {G}{G}{G} need four green mana: nine lands are not enough with three Forests.
        game.assertIllegal(
                "cannot pay",
                () -> game.cast(
                        ALICE,
                        "One Dozen Eyes",
                        modes(1, 2),
                        paying("3 Forest", "6 Mountain"),
                        spending("{R}{R}{R}{R}{R}{G}")));
        assertThat(game.hand(ALICE)).containsExactly("One Dozen Eyes");

        game.cast(ALICE, "One Dozen Eyes", modes(2), paying("Forest", "5 Mountain"));
        game.resolve();
        assertThat(game.battlefield(ALICE)).doesNotContain("Beast Token").contains("Insect Token");
    }

    // Wail of the Nim

    @CardTest("Wail of the Nim")
    @Rule({"700.2a", "701.19a", "704.5g"})
    void wailOfTheNimRegeneratesEachCreatureOfItsControllerOnce(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Wail of the Nim", "3 Shock")
                                .battlefield("3 Swamp", "3 Mountain", "Grizzly Bears#mine", "Savannah Lions"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#theirs"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wail of the Nim", modes(1), paying("3 Swamp"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears#mine")).isUntapped();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Grizzly Bears#mine"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears#mine")).isTapped().hasDamage(0);
        assertThat(game.permanent("Savannah Lions")).isUntapped();

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("#theirs"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears#theirs");

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Grizzly Bears#mine"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains("Grizzly Bears#mine");
        assertThat(game.battlefield(ALICE)).contains("Savannah Lions");
    }

    @CardTest("Wail of the Nim")
    @Rule({"701.19a", "514.2"})
    void wailOfTheNimRegenerationShieldEndsWithTheTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Wail of the Nim").battlefield("3 Swamp", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wail of the Nim", modes(1), paying("3 Swamp"));
        game.resolve();
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).contains("Grizzly Bears");
    }

    @CardTest("Wail of the Nim")
    @Rule({"700.2a", "120.3a", "120.3e", "704.5g"})
    void wailOfTheNimDealsOneDamageToEachCreatureAndEachPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Wail of the Nim")
                                .battlefield("3 Swamp", "Savannah Lions", "Grizzly Bears", "Spellbook"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Eager Cadet"))
                .player(CAROL, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wail of the Nim", modes(2), paying("3 Swamp"));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.life(CAROL)).isEqualTo(19);
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Wail of the Nim", "Savannah Lions");
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.permanent("Grizzly Bears")).hasDamage(1).isUntapped();
        assertThat(game.permanent("Hill Giant")).hasDamage(1);
        assertThat(game.permanent("Craw Wurm")).hasDamage(1);
        assertThat(game.battlefield(ALICE)).contains("Spellbook");
    }

    @CardTest("Wail of the Nim")
    @Rule({"702.42a", "702.42b", "701.19a"})
    void wailOfTheNimEntwinedRegeneratesBeforeItDealsDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Wail of the Nim").battlefield("4 Swamp", "Savannah Lions#mine", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Savannah Lions#theirs", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wail of the Nim", modes(1, 2), paying("4 Swamp"));
        game.resolve();

        assertThat(game.permanent("Savannah Lions#mine"))
                .isControlledBy(ALICE)
                .isTapped()
                .hasDamage(0);
        assertThat(game.permanent("Grizzly Bears")).isUntapped().hasDamage(1);
        assertThat(game.graveyard(BOB)).containsExactly("Savannah Lions#theirs");
        assertThat(game.permanent("Hill Giant")).hasDamage(1);
        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.graveyard(ALICE)).containsExactly("Wail of the Nim");
    }

    @CardTest("Wail of the Nim")
    @Rule({"702.42a", "601.2h", "118.3"})
    void wailOfTheNimCannotHaveBothModesWithoutTheEntwineCost(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Wail of the Nim").battlefield("Swamp", "3 Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot pay", () -> game.cast(ALICE, "Wail of the Nim", modes(1, 2), paying("Swamp", "3 Mountain")));
        game.assertIllegal(
                "cannot pay", () -> game.cast(ALICE, "Wail of the Nim", modes(1, 2), paying("Swamp", "2 Mountain")));

        assertThat(game.hand(ALICE)).containsExactly("Wail of the Nim");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    // Solar Tide

    @CardTest("Solar Tide")
    @Rule({"700.2a", "701.8a"})
    void solarTideDestroysTheCreaturesWithPowerTwoOrLess(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Solar Tide")
                                .battlefield(
                                        "6 Plains",
                                        "Grizzly Bears#plain",
                                        "Hill Giant",
                                        "Grizzly Bears#grown",
                                        "Spellbook")
                                .counters("#grown", 1, "+1/+1"))
                .player(BOB, p -> p.battlefield("Savannah Lions", "Craw Wurm", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Solar Tide", modes(1), paying("6 Plains"));
        game.resolve(by(BOB, ordering("Savannah Lions", "Ornithopter")));

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Solar Tide", "Grizzly Bears#plain");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Savannah Lions", "Ornithopter");
        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder(
                        "Plains",
                        "Plains",
                        "Plains",
                        "Plains",
                        "Plains",
                        "Plains",
                        "Hill Giant",
                        "Grizzly Bears#grown",
                        "Spellbook");
        assertThat(game.battlefield(BOB)).containsExactly("Craw Wurm");
    }

    @CardTest("Solar Tide")
    @Rule({"700.2a", "701.8a"})
    void solarTideDestroysTheCreaturesWithPowerThreeOrGreater(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Solar Tide")
                                .battlefield(
                                        "6 Plains",
                                        "Grizzly Bears#plain",
                                        "Hill Giant",
                                        "Grizzly Bears#grown",
                                        "Spellbook")
                                .counters("#grown", 1, "+1/+1"))
                .player(BOB, p -> p.battlefield("Savannah Lions", "Craw Wurm", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Solar Tide", modes(2), paying("6 Plains"));
        game.resolve(by(ALICE, ordering("Hill Giant", "#grown")));

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Solar Tide", "Hill Giant", "Grizzly Bears#grown");
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder(
                        "Plains", "Plains", "Plains", "Plains", "Plains", "Plains", "Grizzly Bears#plain", "Spellbook");
        assertThat(game.permanent("#plain")).hasPowerToughness(2, 2);
        assertThat(game.battlefield(BOB)).containsExactly("Savannah Lions", "Ornithopter");
    }

    @CardTest("Solar Tide")
    @Rule({"702.42a", "702.42b", "601.2h", "701.21a"})
    void solarTideEntwinedSacrificesTwoLandsAndDestroysEveryCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Solar Tide")
                                .battlefield("6 Plains", "Forest", "Grizzly Bears", "Hill Giant", "Spellbook"))
                .player(BOB, p -> p.battlefield("Savannah Lions", "Craw Wurm", "Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        // Mana abilities are activated before the costs are paid, so a land can give its mana and then be sacrificed.
        game.cast(
                ALICE,
                "Solar Tide",
                modes(1, 2),
                paying("6 Plains"),
                sacrificing("Plains", "Forest"),
                ordering("1", "2"),
                ordering("Plains", "Forest"));
        assertThat(game.stack()).containsExactly("Solar Tide");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Plains", "Forest");
        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder(
                        "Plains", "Plains", "Plains", "Plains", "Plains", "Grizzly Bears", "Hill Giant", "Spellbook");
        // The modes are followed one after the other, so no two creatures of a player die together.
        game.resolve();

        assertThat(game.graveyard(ALICE))
                .containsExactlyInAnyOrder("Plains", "Forest", "Solar Tide", "Grizzly Bears", "Hill Giant");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Savannah Lions", "Craw Wurm");
        assertThat(game.battlefield(BOB)).containsExactly("Island");
        assertThat(game.battlefield(ALICE)).contains("Spellbook");
    }

    @CardTest("Solar Tide")
    @Rule({"702.42a", "601.2h", "118.3"})
    void solarTideCannotHaveBothModesWithoutTwoLandsToSacrifice(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Solar Tide")
                                .battlefield("Plains", "Grizzly Bears", "Hill Giant", "Spellbook")
                                .mana("{W}{W}{W}{W}{W}{W}"))
                .player(BOB, p -> p.battlefield("Savannah Lions", "Craw Wurm", "Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot", () -> game.cast(ALICE, "Solar Tide", modes(1, 2), sacrificing("Plains")));
        game.assertIllegal(
                "cannot", () -> game.cast(ALICE, "Solar Tide", modes(1, 2), sacrificing("Plains", "Spellbook")));
        game.assertIllegal(
                "cannot", () -> game.cast(ALICE, "Solar Tide", modes(1, 2), sacrificing("Plains", "Island")));

        assertThat(game.hand(ALICE)).containsExactly("Solar Tide");
        assertThat(game.battlefield(ALICE)).containsExactly("Plains", "Grizzly Bears", "Hill Giant", "Spellbook");
        assertThat(game.battlefield(BOB)).containsExactly("Savannah Lions", "Craw Wurm", "Island");
    }

    // Betrayal of Flesh

    @CardTest("Betrayal of Flesh")
    @Rule({"700.2a", "700.2c", "701.8a"})
    void betrayalOfFleshDestroysTargetCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Betrayal of Flesh").battlefield("6 Swamp").graveyard("Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Craw Wurm", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Spellbook",
                () -> game.cast(ALICE, "Betrayal of Flesh", modes(1), paying("6 Swamp"), targeting("Spellbook")));
        game.cast(ALICE, "Betrayal of Flesh", modes(1), paying("6 Swamp"), targeting("Craw Wurm"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Spellbook");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Hill Giant", "Betrayal of Flesh");
        assertThat(game.battlefield(ALICE)).hasSize(6);
    }

    @CardTest("Betrayal of Flesh")
    @Rule({"700.2a", "700.2c", "110.2a"})
    void betrayalOfFleshReturnsACreatureCardFromTheGraveyardOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Betrayal of Flesh")
                                .battlefield("6 Swamp")
                                .graveyard("Hill Giant", "Shock", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Savannah Lions").graveyard("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Craw Wurm",
                () -> game.cast(ALICE, "Betrayal of Flesh", modes(2), paying("6 Swamp"), targeting("Craw Wurm")));
        game.assertIllegal(
                "cannot choose Shock",
                () -> game.cast(ALICE, "Betrayal of Flesh", modes(2), paying("6 Swamp"), targeting("Shock")));
        game.assertIllegal(
                "cannot choose Savannah Lions",
                () -> game.cast(ALICE, "Betrayal of Flesh", modes(2), paying("6 Swamp"), targeting("Savannah Lions")));
        game.cast(ALICE, "Betrayal of Flesh", modes(2), paying("6 Swamp"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Hill Giant"))
                .isControlledBy(ALICE)
                .isUntapped()
                .hasPowerToughness(3, 3);
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Shock", "Grizzly Bears", "Betrayal of Flesh");
        assertThat(game.battlefield(BOB)).containsExactly("Savannah Lions");
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
    }

    @CardTest("Betrayal of Flesh")
    @Rule({"702.42a", "702.42b", "601.2c", "601.2h", "701.21a"})
    void betrayalOfFleshEntwinedSacrificesThreeLandsDestroysAndReturns(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Betrayal of Flesh")
                                .battlefield("6 Swamp", "Forest")
                                .graveyard("Hill Giant"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(
                ALICE,
                "Betrayal of Flesh",
                modes(1, 2),
                paying("6 Swamp"),
                sacrificing("2 Swamp", "Forest"),
                ordering("1", "2"),
                ordering("Swamp", "Swamp", "Forest"),
                targeting("Craw Wurm"),
                targeting("Hill Giant"));
        assertThat(game.battlefield(ALICE)).containsExactly("Swamp", "Swamp", "Swamp", "Swamp");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Hill Giant", "Swamp", "Swamp", "Forest");
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE).isUntapped();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Swamp", "Swamp", "Forest", "Betrayal of Flesh");
    }

    @CardTest("Betrayal of Flesh")
    @Rule({"702.42a", "601.2h", "118.3"})
    void betrayalOfFleshCannotHaveBothModesWithoutThreeLandsToSacrifice(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Betrayal of Flesh")
                                .battlefield("2 Swamp", "Spellbook")
                                .graveyard("Hill Giant")
                                .mana("{B}{B}{B}{B}{B}{B}"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot",
                () -> game.cast(
                        ALICE,
                        "Betrayal of Flesh",
                        modes(1, 2),
                        sacrificing("2 Swamp"),
                        targeting("Craw Wurm"),
                        targeting("Hill Giant")));
        game.assertIllegal(
                "cannot",
                () -> game.cast(
                        ALICE,
                        "Betrayal of Flesh",
                        modes(1, 2),
                        sacrificing("2 Swamp", "Spellbook"),
                        targeting("Craw Wurm"),
                        targeting("Hill Giant")));

        assertThat(game.hand(ALICE)).containsExactly("Betrayal of Flesh");
        assertThat(game.battlefield(ALICE)).containsExactly("Swamp", "Swamp", "Spellbook");
        assertThat(game.battlefield(BOB)).containsExactly("Craw Wurm", "Mountain");
        assertThat(game.graveyard(ALICE)).containsExactly("Hill Giant");
    }

    // Tooth and Nail

    @CardTest("Tooth and Nail")
    @Rule({"700.2a", "701.23a", "701.23b"})
    void toothAndNailSearchesForUpToTwoCreatureCards(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Tooth and Nail")
                                .battlefield("7 Forest")
                                .library("Shock", "Craw Wurm", "Island", "Hill Giant", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Tooth and Nail", modes(1), paying("7 Forest"));
        game.assertIllegal("cannot choose Shock", () -> game.resolve(finding("Craw Wurm", "Shock")));
        game.assertIllegal("must choose", () -> game.resolve(finding("Craw Wurm", "Hill Giant", "Grizzly Bears")));
        game.resolve(finding("Craw Wurm", "Hill Giant"));

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Craw Wurm", "Hill Giant");
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Shock", "Island", "Grizzly Bears");
        assertThat(game.battlefield(ALICE)).hasSize(7);
        assertThat(game.events()).contains("Craw Wurm is revealed", "Hill Giant is revealed");
    }

    @CardTest("Tooth and Nail")
    @Rule("701.23b")
    void toothAndNailMayFindOneCreatureCardOrNone(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Tooth and Nail#one", "Tooth and Nail#two")
                                .battlefield("14 Forest")
                                .library("Craw Wurm", "Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#one", modes(1), paying("7 Forest"));
        game.resolve(finding("Hill Giant"));
        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Tooth and Nail#two", "Hill Giant");

        game.cast(ALICE, "#two", modes(1), paying("7 Forest"));
        game.resolve(finding());
        assertThat(game.hand(ALICE)).containsExactly("Hill Giant");
        assertThat(game.library(ALICE)).containsExactly("Craw Wurm");
    }

    @CardTest("Tooth and Nail")
    @Rule({"700.2a", "110.2a"})
    void toothAndNailPutsUpToTwoCreatureCardsFromHandOntoTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Tooth and Nail", "Craw Wurm", "Hill Giant", "Grizzly Bears", "Shock")
                                .battlefield("7 Forest")
                                .library("Savannah Lions"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Tooth and Nail", modes(2), paying("7 Forest"));
        game.assertIllegal("cannot choose Shock", () -> game.resolve(choosing("Craw Wurm", "Shock")));
        game.assertIllegal("must choose", () -> game.resolve(choosing("Craw Wurm", "Hill Giant", "Grizzly Bears")));
        game.resolve(choosing("Craw Wurm", "Hill Giant"));

        assertThat(game.permanent("Craw Wurm")).isControlledBy(ALICE).isUntapped();
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE).isUntapped();
        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Shock");
        assertThat(game.library(ALICE)).containsExactly("Savannah Lions");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Tooth and Nail")
    @Rule("700.2a")
    void toothAndNailMayPutOneCreatureCardOrNoneOntoTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Tooth and Nail#one", "Tooth and Nail#two", "Craw Wurm", "Hill Giant")
                                .battlefield("14 Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#one", modes(2), paying("7 Forest"));
        game.resolve(choosing("Hill Giant"));
        assertThat(game.battlefield(ALICE)).contains("Hill Giant").doesNotContain("Craw Wurm");

        game.cast(ALICE, "#two", modes(2), paying("7 Forest"));
        game.resolve(choosing());
        assertThat(game.hand(ALICE)).containsExactly("Craw Wurm");
    }

    @CardTest("Tooth and Nail")
    @Rule({"702.42a", "702.42b", "608.2c"})
    void toothAndNailEntwinedPutsTheCreaturesItFoundOntoTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Tooth and Nail")
                                .battlefield("9 Forest")
                                .library("Shock", "Craw Wurm", "Island", "Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Tooth and Nail", modes(1, 2), paying("9 Forest"));
        game.resolve(finding("Craw Wurm", "Hill Giant"), choosing("Craw Wurm", "Hill Giant"));

        assertThat(game.permanent("Craw Wurm")).isControlledBy(ALICE);
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Shock", "Island");
        assertThat(game.graveyard(ALICE)).containsExactly("Tooth and Nail");
    }

    @CardTest("Tooth and Nail")
    @Rule({"702.42a", "601.2h", "118.3"})
    void toothAndNailCannotHaveBothModesWithoutTheEntwineCost(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Tooth and Nail", "Grizzly Bears")
                                .battlefield("8 Forest")
                                .library("Craw Wurm", "Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.cast(ALICE, "Tooth and Nail", modes(1, 2), paying("8 Forest")));
        game.assertIllegal("cannot pay", () -> game.cast(ALICE, "Tooth and Nail", modes(1, 2), paying("7 Forest")));

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Tooth and Nail", "Grizzly Bears");
        assertThat(game.library(ALICE)).containsExactly("Craw Wurm", "Hill Giant");
    }

    // Incite War

    @CardTest("Incite War")
    @Rule({"700.2a", "508.1d", "514.2"})
    void inciteWarMakesTheCreaturesOfTargetPlayerAttackThisTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Incite War").battlefield("3 Mountain", "Hill Giant"))
                .player(
                        BOB,
                        p -> p.battlefield("Grizzly Bears", "Savannah Lions").tapped("Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.cast(ALICE, "Incite War", modes(1), paying("3 Mountain"), targeting(BOB));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasNoAbilities();
        assertThat(game.permanent("Hill Giant")).hasNoAbilities();

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS));
        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears")));
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Savannah Lions"));
        assertThat(game.permanent("Grizzly Bears")).isAttacking();
        assertThat(game.permanent("Savannah Lions")).isAttacking();
        assertThat(game.permanent("Eager Cadet")).isNotInCombat();

        // The requirement ends with the turn: on their next turns nobody has to attack.
        game.advanceTo(ALICE, POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(20);
        game.advanceTo(BOB, POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(16);
    }

    @CardTest("Incite War")
    @Rule({"700.2a", "508.1d"})
    void inciteWarForcesOnlyTheTargetPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Incite War").battlefield("3 Mountain", "Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Incite War", modes(1), paying("3 Mountain"), targeting(BOB));
        game.resolve();
        game.advanceTo(ALICE, POSTCOMBAT_MAIN);

        assertThat(game.permanent("Hill Giant")).isUntapped();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Incite War")
    @Rule({"700.2a", "702.7b", "611.2c", "514.2"})
    void inciteWarGivesFirstStrikeToTheCreaturesOfItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Incite War").battlefield("3 Mountain", "Grizzly Bears#mine"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#theirs"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Incite War", modes(2), paying("3 Mountain"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears#mine")).has("first strike").hasAbilities(1);
        assertThat(game.permanent("#theirs")).hasNoAbilities();

        // Nothing forces the attack in this mode.
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears#mine"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("#theirs", "Grizzly Bears#mine"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears#theirs");
        assertThat(game.permanent("Grizzly Bears#mine")).isControlledBy(ALICE).hasDamage(0);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears#mine")).hasNoAbilities();
    }

    @CardTest("Incite War")
    @Rule({"700.2a", "508.1d"})
    void inciteWarFirstStrikeModeForcesNoAttack(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Incite War").battlefield("3 Mountain", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Incite War", modes(2), paying("3 Mountain"));
        game.resolve();
        game.advanceTo(ALICE, POSTCOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).isUntapped();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Incite War")
    @Rule({"702.42a", "702.42b", "508.1d", "702.7b"})
    void inciteWarEntwinedForcesTheAttackAndGivesFirstStrike(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Incite War").battlefield("5 Mountain", "Grizzly Bears#mine"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#theirs"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Incite War", modes(1, 2), paying("5 Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears#mine")).has("first strike");
        assertThat(game.permanent("#theirs")).hasNoAbilities();

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS));
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears#mine"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("#theirs", "Grizzly Bears#mine"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears#theirs");
        assertThat(game.permanent("Grizzly Bears#mine")).isControlledBy(ALICE).hasDamage(0);
    }

    @CardTest("Incite War")
    @Rule({"702.42a", "601.2h", "118.3"})
    void inciteWarCannotHaveBothModesWithoutTheEntwineCost(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Incite War").battlefield("4 Mountain", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot pay", () -> game.cast(ALICE, "Incite War", modes(1, 2), paying("4 Mountain"), targeting(BOB)));
        game.assertIllegal(
                "cannot pay", () -> game.cast(ALICE, "Incite War", modes(1, 2), paying("3 Mountain"), targeting(BOB)));

        assertThat(game.hand(ALICE)).containsExactly("Incite War");
        assertThat(game.permanent("Grizzly Bears")).hasNoAbilities();
    }

    // Journey of Discovery

    @CardTest("Journey of Discovery")
    @Rule({"700.2a", "701.23a", "701.23b", "305.2"})
    void journeyOfDiscoverySearchesForUpToTwoBasicLandCards(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Journey of Discovery", "Swamp")
                                .battlefield("3 Forest")
                                .library("Coastal Tower", "Island", "Grizzly Bears", "Mountain", "Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Journey of Discovery", modes(1), paying("3 Forest"));
        game.assertIllegal("cannot choose Coastal Tower", () -> game.resolve(finding("Island", "Coastal Tower")));
        game.assertIllegal("cannot choose Grizzly Bears", () -> game.resolve(finding("Grizzly Bears")));
        game.assertIllegal("must choose", () -> game.resolve(finding("Island", "Mountain", "Plains")));
        game.resolve(finding("Island", "Mountain"));

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Swamp", "Island", "Mountain");
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Coastal Tower", "Grizzly Bears", "Plains");
        assertThat(game.events()).contains("Island is revealed", "Mountain is revealed");

        // This mode gives no additional land: one land this turn, as always.
        game.play(ALICE, "Swamp");
        game.assertIllegal("cannot do this now", () -> game.play(ALICE, "Island"));
    }

    @CardTest("Journey of Discovery")
    @Rule("701.23b")
    void journeyOfDiscoveryMayFindOneBasicLandCardOrNone(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Journey of Discovery#one", "Journey of Discovery#two")
                                .battlefield("6 Forest")
                                .library("Island", "Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#one", modes(1), paying("3 Forest"));
        game.resolve(finding("Mountain"));
        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Journey of Discovery#two", "Mountain");

        game.cast(ALICE, "#two", modes(1), paying("3 Forest"));
        game.resolve(finding());
        assertThat(game.hand(ALICE)).containsExactly("Mountain");
        assertThat(game.library(ALICE)).containsExactly("Island");
    }

    @CardTest("Journey of Discovery")
    @Rule({"700.2a", "305.2", "305.2a", "305.2b", "514.2"})
    void journeyOfDiscoveryAllowsTwoAdditionalLandsThisTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Journey of Discovery", "Swamp", "Island", "Mountain", "Plains")
                                .battlefield("3 Forest")
                                .library("Plains#next", "Forest#later", "Island#last"))
                .player(BOB, p -> p.hand("Forest#first", "Island#second"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Journey of Discovery", modes(2), paying("3 Forest"));
        game.resolve();
        assertThat(game.hand(ALICE)).hasSize(4);

        game.play(ALICE, "Swamp");
        game.play(ALICE, "Island");
        game.play(ALICE, "Mountain");
        game.assertIllegal("cannot do this now", () -> game.play(ALICE, "Plains"));
        assertThat(game.battlefield(ALICE))
                .containsExactly("Forest", "Forest", "Forest", "Swamp", "Island", "Mountain");

        // Only the controller of the spell, and only this turn.
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.play(BOB, "#first");
        game.assertIllegal("cannot do this now", () -> game.play(BOB, "#second"));

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.play(ALICE, "Plains");
        game.assertIllegal("cannot do this now", () -> game.play(ALICE, "#next"));
    }

    @CardTest("Journey of Discovery")
    @Rule({"700.2a", "305.2a"})
    void journeyOfDiscoveryCountsTheLandAlreadyPlayed(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Journey of Discovery", "Swamp", "Island", "Mountain", "Plains")
                                .battlefield("3 Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Swamp");
        game.cast(ALICE, "Journey of Discovery", modes(2), paying("3 Forest"));
        game.resolve();

        game.play(ALICE, "Island");
        game.play(ALICE, "Mountain");
        game.assertIllegal("cannot do this now", () -> game.play(ALICE, "Plains"));
    }

    @CardTest("Journey of Discovery")
    @Rule({"702.42a", "702.42b", "305.2"})
    void journeyOfDiscoveryEntwinedFindsTwoLandsAndPlaysThreeThisTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Journey of Discovery", "Swamp", "Plains")
                                .battlefield("6 Forest")
                                .library("Island", "Grizzly Bears", "Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Journey of Discovery", modes(1, 2), paying("6 Forest"));
        game.resolve(finding("Island", "Mountain"));
        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Swamp", "Plains", "Island", "Mountain");

        game.play(ALICE, "Island");
        game.play(ALICE, "Mountain");
        game.play(ALICE, "Swamp");
        game.assertIllegal("cannot do this now", () -> game.play(ALICE, "Plains"));

        assertThat(game.hand(ALICE)).containsExactly("Plains");
        assertThat(game.library(ALICE)).containsExactly("Grizzly Bears");
    }

    @CardTest("Journey of Discovery")
    @Rule({"702.42a", "601.2h", "118.3"})
    void journeyOfDiscoveryCannotHaveBothModesWithoutTheEntwineCost(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Journey of Discovery")
                                .battlefield("Forest", "5 Mountain")
                                .library("Island", "Mountain#found"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        // {2}{G} and {2}{G} need two green mana.
        game.assertIllegal(
                "cannot pay",
                () -> game.cast(ALICE, "Journey of Discovery", modes(1, 2), paying("Forest", "5 Mountain")));
        game.assertIllegal(
                "cannot pay",
                () -> game.cast(ALICE, "Journey of Discovery", modes(1, 2), paying("Forest", "2 Mountain")));

        assertThat(game.hand(ALICE)).containsExactly("Journey of Discovery");
        assertThat(game.library(ALICE)).containsExactly("Island", "Mountain#found");
    }

    // The Shards: one ability with a choice of two costs

    @CardTest(table = """
            Granite Shard   | Mountain | Grizzly Bears
            Heartwood Shard | Forest   | Grizzly Bears
            Pearl Shard     | Plains   | Grizzly Bears
            Skeleton Shard  | Swamp    | Ornithopter
            Crystal Shard   | Island   | Grizzly Bears
            """)
    @Rule({"602.2b", "601.2f", "601.2h"})
    void shardIsActivatedForItsColoredCost(Scenario scenario, String shard, String land, String target) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(shard, land + "#paid", land + "#kept", land + "#spare")
                                .graveyard("Ornithopter"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(shard)).hasAbilities(1).hasExactTypes("artifact");

        game.activate(ALICE, shard, choosing("2"), paying("#paid"), targeting(target));

        assertThat(game.stack()).containsExactly("ability of " + shard);
        assertThat(game.permanent(shard)).isTapped();
        assertThat(game.permanent("#paid")).isTapped();
        assertThat(game.permanent("#kept")).isUntapped();
        assertThat(game.permanent("#spare")).isUntapped();
        assertThat(game.mana(ALICE)).isEmpty();
    }

    @CardTest(table = """
            Granite Shard   | Forest   | Grizzly Bears
            Heartwood Shard | Plains   | Grizzly Bears
            Pearl Shard     | Swamp    | Grizzly Bears
            Skeleton Shard  | Island   | Ornithopter
            Crystal Shard   | Mountain | Grizzly Bears
            """)
    @Rule({"602.2b", "601.2f", "601.2h"})
    void shardIsActivatedForThreeManaOfAnyType(Scenario scenario, String shard, String otherLand, String target) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(shard, "3 " + otherLand, otherLand + "#spare")
                                .graveyard("Ornithopter"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, shard, choosing("1"), paying("3 " + otherLand), targeting(target));

        assertThat(game.stack()).containsExactly("ability of " + shard);
        assertThat(game.permanent(shard)).isTapped();
        assertThat(game.battlefield(ALICE)).hasSize(5);
        assertThat(game.permanent("#spare")).isUntapped();
        assertThat(game.mana(ALICE)).isEmpty();
    }

    @CardTest(table = """
            Granite Shard   | Mountain | Grizzly Bears
            Heartwood Shard | Forest   | Grizzly Bears
            Pearl Shard     | Plains   | Grizzly Bears
            Skeleton Shard  | Swamp    | Ornithopter
            Crystal Shard   | Island   | Grizzly Bears
            """)
    @Rule({"602.2b", "118.3", "701.26a"})
    void shardTapsForEitherCostSoItIsUsedOnceOnly(Scenario scenario, String shard, String land, String target) {
        var game = scenario.player(ALICE, p -> p.battlefield(shard, "5 " + land).graveyard("Ornithopter"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, shard, choosing("2"), paying(land), targeting(target));
        game.assertIllegal(
                "already tapped", () -> game.activate(ALICE, shard, choosing("2"), paying(land), targeting(target)));
        game.assertIllegal(
                "already tapped",
                () -> game.activate(ALICE, shard, choosing("1"), paying("3 " + land), targeting(target)));

        assertThat(game.stack()).containsExactly("ability of " + shard);
    }

    @CardTest(table = """
            Granite Shard   | Forest   | Grizzly Bears
            Heartwood Shard | Plains   | Grizzly Bears
            Pearl Shard     | Swamp    | Grizzly Bears
            Skeleton Shard  | Island   | Ornithopter
            Crystal Shard   | Mountain | Grizzly Bears
            """)
    @Rule({"602.2b", "601.2h", "118.3"})
    void shardCannotBeActivatedForACostThatCannotBePaid(
            Scenario scenario, String shard, String otherLand, String target) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(shard, "2 " + otherLand).graveyard("Ornithopter"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        // Two mana of another color pay neither {3} nor the colored mana.
        game.assertIllegal(
                "cannot pay",
                () -> game.activate(ALICE, shard, choosing("1"), paying("2 " + otherLand), targeting(target)));
        game.assertIllegal(
                "cannot pay", () -> game.activate(ALICE, shard, choosing("2"), paying(otherLand), targeting(target)));

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(shard)).isUntapped();
    }

    // Granite Shard

    @CardTest("Granite Shard")
    @Rule({"120.3a", "120.3e", "704.5g"})
    void graniteShardDealsOneDamageToAnyTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Granite Shard#one", "Granite Shard#two", "4 Mountain"))
                .player(BOB, p -> p.battlefield("Savannah Lions", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "#one", choosing("2"), paying("Mountain"), targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.battlefield(BOB)).containsExactly("Savannah Lions", "Hill Giant");

        game.activate(ALICE, "#two", choosing("1"), paying("3 Mountain"), targeting("Savannah Lions"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Savannah Lions");
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.battlefield(ALICE)).contains("Granite Shard#one", "Granite Shard#two");
    }

    // Heartwood Shard

    @CardTest("Heartwood Shard")
    @Rule({"702.19b", "611.2a", "514.2"})
    void heartwoodShardGivesTrampleUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Heartwood Shard", "Forest", "Craw Wurm", "Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Heartwood Shard", choosing("2"), paying("Forest"), targeting("Craw Wurm"));
        game.resolve();
        assertThat(game.permanent("Craw Wurm")).has("trample").hasAbilities(1).hasPowerToughness(6, 4);
        assertThat(game.permanent("Hill Giant")).hasNoAbilities();

        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Craw Wurm"));
        game.advanceTo(COMBAT_DAMAGE, assigning("Craw Wurm", to("Grizzly Bears", 2), to("Bob", 4)));
        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Craw Wurm")).hasNoAbilities();
    }

    @CardTest("Heartwood Shard")
    @Rule("115.1")
    void heartwoodShardTargetsAnyCreatureAndOnlyCreatures(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Heartwood Shard", "3 Mountain"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Spellbook",
                () -> game.activate(
                        ALICE, "Heartwood Shard", choosing("1"), paying("3 Mountain"), targeting("Spellbook")));
        game.assertIllegal(
                "cannot choose Bob",
                () -> game.activate(ALICE, "Heartwood Shard", choosing("1"), paying("3 Mountain"), targeting(BOB)));
        game.activate(ALICE, "Heartwood Shard", choosing("1"), paying("3 Mountain"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB).has("trample");
    }

    // Pearl Shard

    @CardTest("Pearl Shard")
    @Rule({"615.1a", "615.7"})
    void pearlShardPreventsTheNextTwoDamageToACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("2 Shock")
                                .battlefield(
                                        "Pearl Shard", "Plains", "2 Mountain", "Grizzly Bears", "Grizzly Bears#other"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Pearl Shard", choosing("2"), paying("Plains"), targeting("Grizzly Bears"));
        game.resolve();
        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.graveyard(ALICE)).containsExactly("Shock");

        // The shield is used up.
        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Shock", "Shock", "Grizzly Bears");
        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears#other");
    }

    @CardTest("Pearl Shard")
    @Rule({"615.1a", "615.7"})
    void pearlShardPreventsOnlyTwoOfTheDamageToAPlayerAndOnlyToTheTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Pearl Shard", "3 Forest", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Volcanic Hammer", "Shock").battlefield("3 Mountain"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Volcanic Hammer", paying("2 Mountain"), targeting(ALICE));
        game.pass();
        game.activate(ALICE, "Pearl Shard", choosing("1"), paying("3 Forest"), targeting(ALICE));
        game.resolve();
        assertThat(game.stack()).containsExactly("Volcanic Hammer");
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(19);

        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
    }

    @CardTest("Pearl Shard")
    @Rule({"615.7", "514.2"})
    void pearlShardShieldEndsWithTheTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Pearl Shard", "Plains"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Pearl Shard", choosing("2"), paying("Plains"), targeting(ALICE));
        game.resolve();
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    // Skeleton Shard

    @CardTest("Skeleton Shard")
    @Rule("115.1")
    void skeletonShardReturnsAnArtifactCreatureCardFromTheGraveyardOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Skeleton Shard", "Swamp")
                                .graveyard("Ornithopter", "Grizzly Bears", "Spellbook", "Yotian Soldier"))
                .player(BOB, p -> p.graveyard("Ornithopter#theirs").battlefield("Ornithopter#alive"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Grizzly Bears",
                () -> game.activate(
                        ALICE, "Skeleton Shard", choosing("2"), paying("Swamp"), targeting("Grizzly Bears")));
        game.assertIllegal(
                "cannot choose Spellbook",
                () -> game.activate(ALICE, "Skeleton Shard", choosing("2"), paying("Swamp"), targeting("Spellbook")));
        game.assertIllegal(
                "cannot choose #theirs",
                () -> game.activate(ALICE, "Skeleton Shard", choosing("2"), paying("Swamp"), targeting("#theirs")));
        game.assertIllegal(
                "cannot choose #alive",
                () -> game.activate(ALICE, "Skeleton Shard", choosing("2"), paying("Swamp"), targeting("#alive")));
        game.activate(ALICE, "Skeleton Shard", choosing("2"), paying("Swamp"), targeting("Yotian Soldier"));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Yotian Soldier");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Ornithopter", "Grizzly Bears", "Spellbook");
        assertThat(game.graveyard(BOB)).containsExactly("Ornithopter#theirs");
        assertThat(game.battlefield(BOB)).containsExactly("Ornithopter#alive");
        assertThat(game.battlefield(ALICE)).containsExactly("Skeleton Shard", "Swamp");
    }

    // Crystal Shard

    @CardTest("Crystal Shard")
    @Rule({"118.12a", "608.2g"})
    void crystalShardReturnsTheCreatureWhenItsControllerDoesNotPay(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Crystal Shard", "2 Island"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Crystal Shard", choosing("2"), paying("Island"), targeting("Grizzly Bears"));
        game.resolve(by(BOB, declining()));

        assertThat(game.hand(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant", "Forest");
        assertThat(game.permanent("Forest")).isUntapped();
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Crystal Shard")
    @Rule({"118.12a", "608.2g"})
    void crystalShardLeavesTheCreatureWhenItsControllerPays(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Crystal Shard", "2 Island"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Crystal Shard", choosing("2"), paying("Island"), targeting("Grizzly Bears"));
        game.resolve(by(BOB, accepting()), by(BOB, paying("Forest")));

        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Forest");
        assertThat(game.permanent("Forest")).isTapped();
        assertThat(game.hand(BOB)).isEmpty();
        // The controller of the creature pays, not the controller of the Shard.
        assertThat(game.battlefield(ALICE)).containsExactly("Crystal Shard", "Island", "Island");
    }

    @CardTest("Crystal Shard")
    @Rule({"118.12a", "118.3"})
    void crystalShardReturnsTheCreatureWhenItsControllerCannotPay(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Crystal Shard", "4 Island"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").tapped("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Crystal Shard", choosing("1"), paying("3 Island"), targeting("Grizzly Bears"));
        // Bob may want to pay, but a cost that cannot be paid fully cannot be chosen.
        game.assertIllegal("cannot pay", () -> game.resolve(by(BOB, accepting())));
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Forest");
        game.resolve(by(BOB, declining()));

        assertThat(game.hand(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Forest");
        assertThat(game.permanent("Forest")).isTapped();
    }

    @CardTest("Crystal Shard")
    @Rule({"118.12a", "400.7"})
    void crystalShardAsksItsOwnControllerForTheirOwnCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Crystal Shard", "2 Island", "Grizzly Bears", "Hill Giant"))
                .player(BOB, p -> p.battlefield("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Crystal Shard", choosing("2"), paying("Island"), targeting("Grizzly Bears"));
        game.resolve(declining());

        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Crystal Shard", "Island", "Island", "Hill Giant");
        assertThat(game.permanent("Forest")).isUntapped();
    }

    @CardTest("Crystal Shard")
    @Rule({"118.12a", "115.1"})
    void crystalShardTargetsOnlyCreaturesAndAsksOnlyTheController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Crystal Shard", "Island"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Forest",
                () -> game.activate(ALICE, "Crystal Shard", choosing("2"), paying("Island"), targeting("Forest")));
        game.activate(ALICE, "Crystal Shard", choosing("2"), paying("Island"), targeting("Grizzly Bears"));
        game.resolve(by(BOB, declining()));

        assertThat(game.hand(BOB)).containsExactly("Grizzly Bears");
    }
}
