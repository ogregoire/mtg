package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.producing;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.tapping;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;
import be.imgn.mtg.engine.testing.TestGame;

/** Creatures with activated abilities. */
class CreaturesAActivatedTest {
    @CardTest(table = """
            Fyndhorn Elder | {G}{G}
            Vine Trellis   | {G}
            """)
    @Rule({"605.1a", "605.3b"})
    void addsMana(Scenario scenario, String card, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card);

        assertThat(game.mana(ALICE)).isEqualTo(mana);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(card)).isTapped();
        game.assertIllegal("already tapped", () -> game.activate(ALICE, card));
    }

    @CardTest(table = """
            Birds of Paradise | white | {W}
            Birds of Paradise | blue  | {U}
            Birds of Paradise | black | {B}
            Birds of Paradise | red   | {R}
            Birds of Paradise | green | {G}
            """)
    @Rule({"105.4", "605.3b"})
    void addsManaOfAnyColor(Scenario scenario, String card, String color, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, producing(color));

        assertThat(game.mana(ALICE)).isEqualTo(mana);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(card)).isTapped();
    }

    @CardTest("Birds of Paradise")
    @Rule("105.4")
    void birdsOfParadiseDoNotAddColorlessMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Birds of Paradise"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Birds of Paradise", producing("colorless")));
    }

    @CardTest(table = """
            Fyndhorn Elder    | {C}{C}{G}
            Vine Trellis      | {C}{G}
            Birds of Paradise | {G}
            """)
    @Rule("302.6")
    void addsNoManaTheTurnItEnters(Scenario scenario, String card, String mana) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();

        game.assertIllegal("is new under the control", () -> game.activate(ALICE, card));
    }

    @CardTest("Royal Assassin")
    @Rule({"601.2c", "701.8a"})
    void royalAssassinDestroysATappedCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Royal Assassin").tapped("Glory Seeker", "Forest"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").tapped("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Grizzly Bears for TARGETS",
                () -> game.activate(ALICE, "Royal Assassin", targeting("Grizzly Bears")));
        game.assertIllegal(
                "cannot choose Forest for TARGETS", () -> game.activate(ALICE, "Royal Assassin", targeting("Forest")));
        game.assertIllegal(
                "cannot choose Royal Assassin for TARGETS",
                () -> game.activate(ALICE, "Royal Assassin", targeting("Royal Assassin")));
        game.activate(ALICE, "Royal Assassin", targeting("Hill Giant"));
        assertThat(game.permanent("Royal Assassin")).isTapped();
        game.resolve();

        assertThat(game.events()).contains("Hill Giant is destroyed");
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Royal Assassin", "Glory Seeker", "Forest");
    }

    @CardTest("Royal Assassin")
    @Rule("608.2b")
    void royalAssassinDoesNothingToACreatureThatUntapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Royal Assassin"))
                .player(BOB, p -> p.hand("Twiddle").mana("{U}").tapped("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Royal Assassin", targeting("Hill Giant"));
        game.pass();
        game.cast(BOB, "Twiddle", targeting("Hill Giant"));
        game.resolve(accepting());
        assertThat(game.permanent("Hill Giant")).isUntapped();
        game.resolve();

        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest(table = """
            Eastern Paladin | Grizzly Bears | Glory Seeker
            Western Paladin | Glory Seeker  | Grizzly Bears
            """)
    @Rule({"601.2c", "601.2h", "701.8a"})
    void destroysACreatureOfAColor(Scenario scenario, String card, String target, String other) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana("{B}{B}"))
                .player(BOB, p -> p.battlefield(target, other))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose " + other + " for TARGETS", () -> game.activate(ALICE, card, targeting(other)));
        game.activate(ALICE, card, targeting(target));
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent(card)).isTapped();
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly(target);
        assertThat(game.battlefield(BOB)).containsExactly(other);
    }

    @CardTest(table = """
            Eastern Paladin | Grizzly Bears
            Western Paladin | Glory Seeker
            """)
    @Rule({"118.3", "601.2h"})
    void needsTwoBlackMana(Scenario scenario, String card, String target) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana("{B}{C}"))
                .player(BOB, p -> p.battlefield(target))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card, targeting(target)));
    }

    @CardTest("Intrepid Hero")
    @Rule({"601.2c", "701.8a"})
    void intrepidHeroDestroysACreatureWithPowerFour(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Intrepid Hero"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Giant Cockroach", "Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Hill Giant for TARGETS",
                () -> game.activate(ALICE, "Intrepid Hero", targeting("Hill Giant")));
        game.activate(ALICE, "Intrepid Hero", targeting("Giant Cockroach"));
        assertThat(game.permanent("Intrepid Hero")).isTapped();
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Giant Cockroach");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant", "Craw Wurm");
    }

    @CardTest("Intrepid Hero")
    @Rule("608.2b")
    void intrepidHeroChecksThePowerAgain(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Intrepid Hero"))
                .player(
                        BOB,
                        p -> p.hand("Demystify")
                                .mana("{W}")
                                .battlefield("Grizzly Bears")
                                .attached("Unholy Strength", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Intrepid Hero", targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Demystify", targeting("Unholy Strength"));
        game.resolveStack();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest(table = """
            Honor Guard       | {W}{W} | 1 | 1 | 1 | 3
            Primeval Shambler | {B}{B} | 3 | 3 | 5 | 5
            Shivan Dragon     | {R}{R} | 5 | 5 | 7 | 5
            """)
    @Rule({"602.2", "514.2"})
    void grows(Scenario scenario, String card, String mana, int power, int toughness, int newPower, int newToughness) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(card, "Grizzly Bears").mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card);
        game.activate(ALICE, card);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness).isUntapped();
        game.resolveStack();
        assertThat(game.permanent(card)).hasPowerToughness(newPower, newToughness);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
    }

    @CardTest(table = """
            Honor Guard       | {C}
            Primeval Shambler | {R}
            Shivan Dragon     | {B}
            """)
    @Rule("118.3")
    void needsManaOfItsColor(Scenario scenario, String card, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card));
    }

    @CardTest("Orcish Spy")
    @Rule("701.20e")
    void orcishSpyLooksAtThreeCards(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Orcish Spy"))
                .player(BOB, p -> p.library("Forest", "Swamp", "Shock", "Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Orcish Spy", targeting(BOB));
        assertThat(game.permanent("Orcish Spy")).isTapped();
        game.resolve();

        assertThat(game.events())
                .contains("Alice looks at Forest", "Alice looks at Swamp", "Alice looks at Shock")
                .doesNotContain("Alice looks at Mountain", "Bob looks at Forest", "Forest is revealed");
        assertThat(game.library(BOB)).containsExactly("Forest", "Swamp", "Shock", "Mountain");
    }

    @CardTest("Orcish Spy")
    @Rule("701.20e")
    void orcishSpyLooksAtTheLibraryOfItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.library("Forest", "Swamp").battlefield("Orcish Spy"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Orcish Spy", targeting(ALICE));
        game.resolve();

        assertThat(game.events())
                .contains("Alice looks at Forest", "Alice looks at Swamp")
                .doesNotContain("Alice looks at Plains");
        assertThat(game.library(ALICE)).containsExactly("Forest", "Swamp");
    }

    @CardTest("Temporal Adept")
    @Rule({"601.2h", "400.7"})
    void temporalAdeptReturnsAPermanent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Temporal Adept").mana("{U}{U}{U}"))
                .player(BOB, p -> p.battlefield("Forest", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Temporal Adept", targeting("Forest"));
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent("Temporal Adept")).isTapped();
        game.resolve();

        assertThat(game.hand(BOB)).containsExactly("Forest");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest("Temporal Adept")
    @Rule("400.3")
    void temporalAdeptReturnsAPermanentToItsOwner(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Temporal Adept")
                                .attached("Confiscate", "Grizzly Bears")
                                .mana("{U}{U}{U}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE);

        game.activate(ALICE, "Temporal Adept", targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.hand(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest("Coastal Hornclaw")
    @Rule({"701.21a", "514.2"})
    void coastalHornclawFliesUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Coastal Hornclaw", "Glory Seeker", "Forest", "Island"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Coastal Hornclaw")).doesNotHave("flying");

        game.assertIllegal(
                "cannot choose Plains for SACRIFICE",
                () -> game.activate(ALICE, "Coastal Hornclaw", sacrificing("Plains")));
        game.activate(ALICE, "Coastal Hornclaw", sacrificing("Forest"));
        assertThat(game.graveyard(ALICE)).containsExactly("Forest");
        assertThat(game.battlefield(ALICE)).containsExactly("Coastal Hornclaw", "Glory Seeker", "Island");
        game.resolve();
        assertThat(game.permanent("Coastal Hornclaw")).has("flying").hasPowerToughness(3, 3);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Coastal Hornclaw", "Glory Seeker"));
        game.assertIllegal(
                "block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Coastal Hornclaw")));

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Coastal Hornclaw")).doesNotHave("flying");
    }

    @CardTest("Coastal Hornclaw")
    @Rule("118.3")
    void coastalHornclawNeedsALand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Coastal Hornclaw"))
                .player(BOB, p -> p.battlefield("Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("SACRIFICE among []", () -> game.activate(ALICE, "Coastal Hornclaw"));
    }

    @CardTest("Foratog")
    @Rule({"601.2h", "514.2"})
    void foratogEatsTheForestThatPaysForIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Foratog", "Forest", "Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Mountain for SACRIFICE",
                () -> game.activate(ALICE, "Foratog", paying("Forest"), sacrificing("Mountain")));
        game.activate(ALICE, "Foratog", paying("Forest"), sacrificing("Forest"));
        assertThat(game.graveyard(ALICE)).containsExactly("Forest");
        game.resolve();
        assertThat(game.permanent("Foratog")).hasPowerToughness(3, 4);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Foratog")).hasPowerToughness(1, 2);
    }

    @CardTest("Foratog")
    @Rule("118.3")
    void foratogNeedsManaAndAForest(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Foratog").tapped("Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Foratog", sacrificing("Forest")));
    }

    @CardTest("Fallen Angel")
    @Rule({"701.21a", "514.2"})
    void fallenAngelGrowsWhenItsControllerSacrifices(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Fallen Angel", "Grizzly Bears", "Forest"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Hill Giant for SACRIFICE",
                () -> game.activate(ALICE, "Fallen Angel", sacrificing("Hill Giant")));
        game.assertIllegal(
                "cannot choose Forest for SACRIFICE",
                () -> game.activate(ALICE, "Fallen Angel", sacrificing("Forest")));
        game.activate(ALICE, "Fallen Angel", sacrificing("Grizzly Bears"));
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        game.resolve();
        assertThat(game.permanent("Fallen Angel")).hasPowerToughness(5, 4);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Fallen Angel")).hasPowerToughness(3, 3);
    }

    @CardTest("Fallen Angel")
    @Rule({"113.7a", "701.21a"})
    void fallenAngelCanSacrificeItself(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Fallen Angel"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Fallen Angel", sacrificing("Fallen Angel"));
        assertThat(game.stack()).hasSize(1);
        game.resolve();

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Fallen Angel");
    }

    @CardTest(table = """
            Master Healer | 20 | 18
            Samite Healer | 19 | 15
            """)
    @Rule("615.7")
    void preventsTheNextDamageToAPlayer(Scenario scenario, String card, int afterShock, int afterBlast) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.hand("Shock", "Lightning Blast").battlefield("5 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, targeting(ALICE));
        assertThat(game.permanent(card)).isTapped();
        game.resolve();
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(afterShock);

        game.pass();
        game.cast(BOB, "Lightning Blast", paying("4 Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(afterBlast);
    }

    @CardTest(table = """
            Master Healer | 0
            Samite Healer | 1
            """)
    @Rule("615.7")
    void preventsOnlyTheDamageToItsTarget(Scenario scenario, String card, int damage) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Grizzly Bears"))
                .player(BOB, p -> p.hand("2 Shock").battlefield("2 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, targeting("Grizzly Bears"));
        game.resolve();
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);

        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasDamage(damage);
    }

    @CardTest({"Master Healer", "Samite Healer"})
    @Rule("514.2")
    void preventsDamageOnlyThisTurn(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, targeting(ALICE));
        game.resolve();
        game.advanceTo(BOB, UPKEEP);
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Llanowar Behemoth")
    @Rule({"118.3", "514.2"})
    void llanowarBehemothGrowsWhenACreatureIsTapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Llanowar Behemoth", "Grizzly Bears").tapped("Glory Seeker"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Glory Seeker for TAP",
                () -> game.activate(ALICE, "Llanowar Behemoth", tapping("Glory Seeker")));
        game.assertIllegal(
                "cannot choose Hill Giant for TAP",
                () -> game.activate(ALICE, "Llanowar Behemoth", tapping("Hill Giant")));
        game.activate(ALICE, "Llanowar Behemoth", tapping("Grizzly Bears"));
        assertThat(game.permanent("Grizzly Bears")).isTapped();
        assertThat(game.permanent("Llanowar Behemoth")).isUntapped();
        game.resolve();
        assertThat(game.permanent("Llanowar Behemoth")).hasPowerToughness(5, 5);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Llanowar Behemoth")).hasPowerToughness(4, 4);
    }

    @CardTest("Llanowar Behemoth")
    @Rule("302.6")
    void llanowarBehemothTapsItselfTheTurnItEnters(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Llanowar Behemoth").mana("{C}{C}{C}{G}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Llanowar Behemoth");
        game.resolve();
        game.activate(ALICE, "Llanowar Behemoth", tapping("Llanowar Behemoth"));
        game.resolve();

        assertThat(game.permanent("Llanowar Behemoth")).isTapped().hasPowerToughness(5, 5);
        game.assertIllegal("TAP among []", () -> game.activate(ALICE, "Llanowar Behemoth"));
    }

    @CardTest("Fleeting Image")
    @Rule("400.7")
    void fleetingImageReturnsToHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Fleeting Image", "Storm Crow").mana("{C}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Fleeting Image");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Fleeting Image", "Storm Crow");
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Fleeting Image");
        assertThat(game.battlefield(ALICE)).containsExactly("Storm Crow");
    }

    @CardTest("Fleeting Image")
    @Rule({"602.2", "400.3"})
    void fleetingImageReturnsToItsOwner(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.attached("Confiscate", "Fleeting Image").mana("{C}{U}"))
                .player(BOB, p -> p.battlefield("Fleeting Image"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Fleeting Image");
        game.resolve();

        assertThat(game.hand(BOB)).containsExactly("Fleeting Image");
        assertThat(game.hand(ALICE)).isEmpty();
    }

    private static TestGame shockAgainstHatchling(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Spiketail Hatchling"))
                .player(BOB, p -> p.hand("Shock").battlefield("2 Mountain"))
                .startAt(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.pass();
        game.activate(ALICE, "Spiketail Hatchling", targeting("Shock"));
        assertThat(game.graveyard(ALICE)).containsExactly("Spiketail Hatchling");
        return game;
    }

    @CardTest("Spiketail Hatchling")
    @Rule({"118.12a", "701.6a"})
    void spiketailHatchlingCountersASpell(Scenario scenario) {
        var game = shockAgainstHatchling(scenario);

        game.resolve(by(BOB, declining()));

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Spiketail Hatchling")
    @Rule({"118.12a", "608.2g"})
    void spiketailHatchlingLetsTheControllerPay(Scenario scenario) {
        var game = shockAgainstHatchling(scenario);

        game.resolve(by(BOB, accepting()), by(BOB, paying("Mountain")));
        assertThat(game.stack()).containsExactly("Shock");
        assertThat(game.permanent("Mountain")).isTapped();
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest(table = """
            Bloodshot Cyclops | Hill Giant        | 17
            Bloodshot Cyclops | Craw Wurm         | 13
            Bloodshot Cyclops | Bloodshot Cyclops | 16
            """)
    @Rule({"608.2h", "115.4"})
    void throwsTheSacrificedCreature(Scenario scenario, String card, String sacrificed, int life) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, "Hill Giant", "Craw Wurm").counters("Craw Wurm", 1, "+1/+1"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, sacrificing(sacrificed), targeting(BOB));
        assertThat(game.graveyard(ALICE)).containsExactly(sacrificed);
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(life);
        assertThat(game.events()).contains(card + " deals " + (20 - life) + " damage to Bob");
    }

    @CardTest("Bloodshot Cyclops")
    @Rule({"115.4", "118.3"})
    void bloodshotCyclopsDamagesACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Bloodshot Cyclops", "Hill Giant"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Horned Turtle for SACRIFICE",
                () -> game.activate(ALICE, "Bloodshot Cyclops", sacrificing("Horned Turtle"), targeting(BOB)));
        game.activate(ALICE, "Bloodshot Cyclops", sacrificing("Hill Giant"), targeting("Horned Turtle"));
        assertThat(game.permanent("Bloodshot Cyclops")).isTapped();
        game.resolve();

        assertThat(game.permanent("Horned Turtle")).hasDamage(3);
        assertThat(game.life(BOB)).isEqualTo(20);
    }
}
