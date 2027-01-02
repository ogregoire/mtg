package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.enchanting;
import static be.imgn.mtg.engine.testing.Answers.finding;
import static be.imgn.mtg.engine.testing.Answers.keeping;
import static be.imgn.mtg.engine.testing.Answers.naming;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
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

/** Cards of Mirrodin that reveal or search a library, exchange control, or enter as a copy. */
class MirrodinLibraryTest {
    private static final String TOO_EARLY = "time is not the right one";

    // Goblin Charbelcher

    @CardTest(table = """
            Goblin Charbelcher | Forest          | 18
            Goblin Charbelcher | Mountain        | 16
            Goblin Charbelcher | Coastal Tower   | 18
            Goblin Charbelcher | Stalking Stones | 18
            """)
    @Rule({"701.20a", "608.2c", "120.3a"})
    void goblinCharbelcherCountsTheNonlandCardsAndDoublesForAMountain(
            Scenario scenario, String card, String land, int life) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card)
                                .mana("{C}{C}{C}")
                                .library("Shock", "Grizzly Bears", land, "Mountain", "Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, targeting(BOB));
        assertThat(game.permanent(card)).isTapped();
        assertThat(game.library(ALICE)).containsExactly("Shock", "Grizzly Bears", land, "Mountain", "Hill Giant");

        game.resolve(ordering("Shock", "Grizzly Bears", land));
        assertThat(game.life(BOB)).isEqualTo(life);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.library(ALICE)).hasSize(5).startsWith("Mountain", "Hill Giant");
        assertThat(game.library(ALICE).subList(2, 5)).containsExactlyInAnyOrder("Shock", "Grizzly Bears", land);
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    @CardTest(table = """
            Goblin Charbelcher | Mountain
            Goblin Charbelcher | Forest
            """)
    @Rule({"701.20a", "608.2c"})
    void goblinCharbelcherDealsNoDamageWhenALandIsOnTop(Scenario scenario, String card, String land) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(card).mana("{C}{C}{C}").library(land, "Shock", "Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.library(ALICE)).containsExactly("Shock", "Hill Giant", land);
    }

    @CardTest("Goblin Charbelcher")
    @Rule({"701.20a", "401.4"})
    void goblinCharbelcherWithoutALandRevealsTheWholeLibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Goblin Charbelcher")
                                .mana("{C}{C}{C}")
                                .library("Shock", "Grizzly Bears", "Hill Giant", "Spellbook"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Goblin Charbelcher", targeting(BOB));
        game.resolve(ordering("Spellbook", "Hill Giant", "Grizzly Bears", "Shock"));

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Shock", "Grizzly Bears", "Hill Giant", "Spellbook");
    }

    @CardTest("Goblin Charbelcher")
    @Rule("701.20a")
    void goblinCharbelcherWithAnEmptyLibraryDealsNoDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Goblin Charbelcher")
                                .mana("{C}{C}{C}")
                                .library())
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Goblin Charbelcher", targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.library(ALICE)).isEmpty();
        assertThat(game.winner()).isEmpty();
    }

    @CardTest("Goblin Charbelcher")
    @Rule({"120.3e", "704.5g"})
    void goblinCharbelcherCanDamageACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Goblin Charbelcher", "Grizzly Bears")
                                .mana("{C}{C}{C}")
                                .library("Shock", "Spellbook", "Unsummon", "Island", "Shock"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Goblin Charbelcher", targeting("Hill Giant"));
        game.resolve(ordering("Shock", "Spellbook", "Unsummon", "Island"));

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.library(ALICE)).hasSize(5).startsWith("Shock");
    }

    @CardTest("Goblin Charbelcher")
    @Rule({"608.2h", "615.1"})
    void goblinCharbelcherIsTheArtifactThatDealsTheDamageOnce(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Goblin Charbelcher")
                                .mana("{C}{C}{C}")
                                .library("Shock", "Grizzly Bears", "Mountain", "Island"))
                .player(BOB, p -> p.battlefield("Sphere of Purity"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Goblin Charbelcher", targeting(BOB));
        game.resolve(ordering("Shock", "Grizzly Bears", "Mountain"));

        assertThat(game.life(BOB)).isEqualTo(17);
    }

    @CardTest("Goblin Charbelcher")
    @Rule("608.2b")
    void goblinCharbelcherRevealsNothingWhenItsTargetIsGone(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Goblin Charbelcher")
                                .mana("{C}{C}{C}")
                                .library("Shock", "Grizzly Bears", "Forest", "Island"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Island").hand("Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Goblin Charbelcher", targeting("Hill Giant"));
        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.hand(BOB)).containsExactly("Hill Giant");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.library(ALICE)).containsExactly("Shock", "Grizzly Bears", "Forest", "Island");
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Goblin Charbelcher")).isTapped();
    }

    @CardTest("Goblin Charbelcher")
    @Rule("602.2b")
    void goblinCharbelcherCostsThreeManaAndTaps(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Goblin Charbelcher")
                                .mana("{C}{C}{C}{C}{C}")
                                .library("Shock", "Forest", "Hill Giant", "Mountain"))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Goblin Charbelcher", targeting(CAROL));
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}");
        game.assertIllegal("already tapped", () -> game.activate(ALICE, "Goblin Charbelcher", targeting(BOB)));
        game.resolve(ordering("Shock", "Forest"));

        assertThat(game.life(CAROL)).isEqualTo(19);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.library(ALICE)).hasSize(4).startsWith("Hill Giant", "Mountain");
    }

    @CardTest("Goblin Charbelcher")
    @Rule("602.2b")
    void goblinCharbelcherCannotBeActivatedWithTwoMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Goblin Charbelcher").mana("{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Goblin Charbelcher", targeting(BOB)));
        assertThat(game.permanent("Goblin Charbelcher")).isUntapped();
    }

    // Proteus Staff

    @CardTest("Proteus Staff")
    @Rule({"701.20a", "110.2a", "401.4"})
    void proteusStaffReplacesYourCreatureWithTheNextOneOfYourLibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Proteus Staff", "Grizzly Bears")
                                .mana("{C}{C}{U}")
                                .library("Shock", "Forest", "Hill Giant", "Island"))
                .player(BOB, p -> p.library("Craw Wurm", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Proteus Staff", targeting("Grizzly Bears"));
        assertThat(game.permanent("Proteus Staff")).isTapped();
        game.resolve(ordering("Shock", "Forest"));

        assertThat(game.battlefield(ALICE)).containsExactly("Proteus Staff", "Hill Giant");
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE).isUntapped();
        assertThat(game.library(ALICE)).hasSize(4).startsWith("Island", "Grizzly Bears");
        assertThat(game.library(ALICE).subList(2, 4)).containsExactlyInAnyOrder("Shock", "Forest");
        assertThat(game.library(BOB)).containsExactly("Craw Wurm", "Swamp");
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Proteus Staff")
    @Rule({"701.20a", "110.2a", "603.6a"})
    void proteusStaffOnAnOpponentsCreatureUsesTheirLibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Proteus Staff").mana("{C}{C}{U}").library("Craw Wurm", "Island"))
                .player(
                        BOB,
                        p -> p.battlefield("Hill Giant").library("Shock", "Swamp", "Venerable Monk", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Proteus Staff", targeting("Hill Giant"));
        game.resolve(by(BOB, ordering("Shock", "Swamp")));

        assertThat(game.battlefield(BOB)).containsExactly("Venerable Monk");
        assertThat(game.permanent("Venerable Monk")).isControlledBy(BOB);
        assertThat(game.battlefield(ALICE)).containsExactly("Proteus Staff");
        assertThat(game.library(ALICE)).containsExactly("Craw Wurm", "Island");
        assertThat(game.library(BOB)).hasSize(4).startsWith("Grizzly Bears", "Hill Giant");
        assertThat(game.library(BOB).subList(2, 4)).containsExactlyInAnyOrder("Shock", "Swamp");

        assertThat(game.stack()).containsExactly("ability of Venerable Monk");
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(22);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Proteus Staff")
    @Rule({"701.20a", "400.7"})
    void proteusStaffReturnsTheSameCardWhenItIsTheOnlyCreatureCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Proteus Staff")
                                .tapped("Grizzly Bears")
                                .attached("Holy Strength", "Grizzly Bears")
                                .counters("Grizzly Bears", 1, "+1/+1")
                                .mana("{C}{C}{U}")
                                .library("Shock", "Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 5);

        game.activate(ALICE, "Proteus Staff", targeting("Grizzly Bears"));
        game.resolve(ordering("Shock", "Forest"));

        assertThat(game.battlefield(ALICE)).containsExactly("Proteus Staff", "Grizzly Bears");
        assertThat(game.permanent("Grizzly Bears"))
                .hasPowerToughness(2, 2)
                .hasCounters(0, "+1/+1")
                .isUntapped();
        assertThat(game.graveyard(ALICE)).containsExactly("Holy Strength");
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Shock", "Forest");
    }

    @CardTest("Proteus Staff")
    @Rule({"400.3", "110.2a", "108.3"})
    void proteusStaffOnAStolenCreatureUsesTheLibraryOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Proteus Staff")
                                .attached("Confiscate", "Grizzly Bears")
                                .mana("{C}{C}{U}")
                                .library("Shock", "Hill Giant", "Forest"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").library("Island", "Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE);

        game.activate(ALICE, "Proteus Staff", targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.library(BOB)).containsExactly("Island", "Craw Wurm", "Grizzly Bears");
        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Proteus Staff", "Hill Giant");
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
        assertThat(game.library(ALICE)).containsExactly("Forest", "Shock");
        assertThat(game.graveyard(ALICE)).containsExactly("Confiscate");
    }

    @CardTest("Proteus Staff")
    @Rule({"111.7", "701.20a"})
    void proteusStaffTurnsATokenIntoACreatureCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Proteus Staff", "2 Plains", "3 Island")
                                .hand("Raise the Alarm")
                                .library("Shock", "Hill Giant", "Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Raise the Alarm", paying("2 Plains"));
        game.resolve();
        game.activate(ALICE, "Proteus Staff", paying("3 Island"), targeting("Soldier Token"));
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsOnlyOnce("Soldier Token", "Hill Giant");
        assertThat(game.library(ALICE)).containsExactly("Forest", "Shock");
        assertThat(game.graveyard(ALICE)).containsExactly("Raise the Alarm");
        assertThat(game.exile(ALICE)).isEmpty();
    }

    @CardTest("Proteus Staff")
    @Rule({"111.7", "108.2b", "701.20a", "401.4"})
    void proteusStaffWithoutACreatureCardOnlyReordersTheLibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Proteus Staff", "2 Plains", "3 Island")
                                .hand("Raise the Alarm")
                                .library("Shock", "Forest", "Spellbook"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Raise the Alarm", paying("2 Plains"));
        game.resolve();
        game.activate(ALICE, "Proteus Staff", paying("3 Island"), targeting("Soldier Token"));
        game.resolve(ordering("Spellbook", "Forest", "Shock"));

        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder(
                        "Proteus Staff", "Plains", "Plains", "Island", "Island", "Island", "Soldier Token");
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Shock", "Forest", "Spellbook");
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Proteus Staff")
    @Rule({"602.5d", "307.1"})
    void proteusStaffIsActivatedOnlyAsASorcery(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Proteus Staff", "Grizzly Bears", "3 Island", "Mountain")
                                .hand("Shock")
                                .library("Hill Giant", "Forest", "Forest", "Forest"))
                .player(BOB)
                .startAt(ALICE, UPKEEP);

        game.assertIllegal(
                TOO_EARLY, () -> game.activate(ALICE, "Proteus Staff", paying("3 Island"), targeting("Grizzly Bears")));

        game.advanceTo(PRECOMBAT_MAIN);
        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.assertIllegal(
                TOO_EARLY, () -> game.activate(ALICE, "Proteus Staff", paying("3 Island"), targeting("Grizzly Bears")));
        game.resolve();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.pass();
        game.assertIllegal(
                TOO_EARLY, () -> game.activate(ALICE, "Proteus Staff", paying("3 Island"), targeting("Grizzly Bears")));
        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears");
    }

    @CardTest("Proteus Staff")
    @Rule({"115.1c", "608.2b"})
    void proteusStaffTargetsOnlyACreatureAndDoesNothingWithoutIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Proteus Staff", "Spellbook", "Grizzly Bears")
                                .mana("{C}{C}{U}")
                                .library("Shock", "Hill Giant", "Forest"))
                .player(BOB, p -> p.battlefield("Island").hand("Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Spellbook", () -> game.activate(ALICE, "Proteus Staff", targeting("Spellbook")));
        game.activate(ALICE, "Proteus Staff", targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Grizzly Bears"));
        game.resolve();
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.library(ALICE)).containsExactly("Shock", "Hill Giant", "Forest");
        assertThat(game.battlefield(ALICE)).containsExactly("Proteus Staff", "Spellbook");
    }

    // Spoils of the Vault

    @CardTest("Spoils of the Vault")
    @Rule({"201.4", "701.20a", "119.3"})
    void spoilsOfTheVaultFindsTheNamedCardAndCostsLifeForTheOthers(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Spoils of the Vault")
                                .mana("{B}")
                                .library("Shock", "Forest", "Grizzly Bears", "Island", "Grizzly Bears"))
                .player(BOB, p -> p.library("Grizzly Bears", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Spoils of the Vault");
        assertThat(game.library(ALICE)).hasSize(5);
        game.resolve(naming("Grizzly Bears"));

        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder("Shock", "Forest");
        assertThat(game.library(ALICE)).containsExactly("Island", "Grizzly Bears");
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.library(BOB)).containsExactly("Grizzly Bears", "Swamp");
        assertThat(game.graveyard(ALICE)).containsExactly("Spoils of the Vault");
    }

    @CardTest("Spoils of the Vault")
    @Rule({"701.20a", "119.3"})
    void spoilsOfTheVaultCostsNothingWhenTheNamedCardIsOnTop(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Spoils of the Vault").mana("{B}").library("Grizzly Bears", "Shock", "Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Spoils of the Vault");
        game.resolve(naming("Grizzly Bears"));

        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactly("Shock", "Forest");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Spoils of the Vault")
    @Rule({"201.4", "701.20a", "119.3"})
    void spoilsOfTheVaultExilesTheWholeLibraryWhenTheNameIsNotInIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Spoils of the Vault", "Hill Giant")
                                .mana("{B}")
                                .library("Shock", "Forest", "Grizzly Bears"))
                .player(BOB, p -> p.library("Hill Giant", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Spoils of the Vault");
        game.resolve(naming("Hill Giant"));

        assertThat(game.hand(ALICE)).containsExactly("Hill Giant");
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder("Shock", "Forest", "Grizzly Bears");
        assertThat(game.library(ALICE)).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.winner()).isEmpty();
        assertThat(game.library(BOB)).containsExactly("Hill Giant", "Swamp");
    }

    @CardTest(table = """
            Spoils of the Vault | 2 | Grizzly Bears
            Spoils of the Vault | 3 | Hill Giant
            """)
    @Rule({"119.3", "704.5a"})
    void spoilsOfTheVaultCanKillItsController(Scenario scenario, String card, int life, String name) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card).mana("{B}").life(life).library("Shock", "Forest", "Grizzly Bears", "Island"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve(naming(name));

        assertThat(game.winner()).contains(BOB);
    }

    @CardTest("Spoils of the Vault")
    @Rule({"119.3", "704.5a"})
    void spoilsOfTheVaultLeavesOneLifeWhenOneLessCardIsExiled(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Spoils of the Vault")
                                .mana("{B}")
                                .life(3)
                                .library("Shock", "Forest", "Grizzly Bears", "Island"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Spoils of the Vault");
        game.resolve(naming("Grizzly Bears"));

        assertThat(game.life(ALICE)).isEqualTo(1);
        assertThat(game.winner()).isEmpty();
    }

    @CardTest("Spoils of the Vault")
    @Rule({"119.3", "120.3a", "704.5a"})
    void spoilsOfTheVaultCausesLossOfLifeThatWorshipDoesNotStop(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Spoils of the Vault")
                                .battlefield("Worship", "Grizzly Bears")
                                .mana("{B}")
                                .life(2)
                                .library("Shock", "Forest", "Island", "Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Spoils of the Vault");
        game.resolve(naming("Hill Giant"));

        assertThat(game.winner()).contains(BOB);
    }

    // Gate to the Aether

    @CardTest(table = """
            Gate to the Aether | Spellbook
            Gate to the Aether | Grizzly Bears
            Gate to the Aether | Glorious Anthem
            Gate to the Aether | Forest
            Gate to the Aether | Ornithopter
            """)
    @Rule({"603.2b", "701.20a", "110.2a"})
    void gateToTheAetherLetsYouPutAPermanentCardOntoTheBattlefield(Scenario scenario, String card, String top) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).library(top, "Island", "Swamp"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of " + card);
        assertThat(game.library(ALICE)).containsExactly(top, "Island", "Swamp");
        game.resolve(accepting());

        assertThat(game.battlefield(ALICE)).containsExactly(card, top);
        assertThat(game.permanent(top)).isControlledBy(ALICE).isUntapped();
        assertThat(game.library(ALICE)).containsExactly("Island", "Swamp");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest(table = """
            Gate to the Aether | Shock
            Gate to the Aether | Mind Rot
            """)
    @Rule({"603.2b", "701.20b"})
    void gateToTheAetherLeavesAnInstantOrSorceryOnTop(Scenario scenario, String card, String top) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).library(top, "Grizzly Bears", "Swamp"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly(card);
        assertThat(game.library(ALICE)).containsExactly(top, "Grizzly Bears", "Swamp");
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    @CardTest("Gate to the Aether")
    @Rule({"603.2b", "701.20b"})
    void gateToTheAetherLeavesTheCardOnTopWhenThePlayerDeclines(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Gate to the Aether").library("Grizzly Bears", "Island", "Swamp"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve(declining());
        assertThat(game.battlefield(ALICE)).containsExactly("Gate to the Aether");
        assertThat(game.library(ALICE)).containsExactly("Grizzly Bears", "Island", "Swamp");

        game.advanceTo(PRECOMBAT_MAIN);
        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
    }

    @CardTest("Gate to the Aether")
    @Rule({"603.2b", "110.2a", "603.3a"})
    void gateToTheAetherWorksForAnOpponentWhoDecidesAndControlsTheCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Gate to the Aether").library("Hill Giant", "Island", "Swamp"))
                .player(BOB, p -> p.library("Grizzly Bears", "Island", "Swamp"))
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Gate to the Aether");
        game.resolve(by(BOB, accepting()));

        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB);
        assertThat(game.battlefield(ALICE)).containsExactly("Gate to the Aether");
        assertThat(game.library(ALICE)).containsExactly("Hill Giant", "Island", "Swamp");
        assertThat(game.library(BOB)).containsExactly("Island", "Swamp");
    }

    @CardTest("Gate to the Aether")
    @Rule("603.2b")
    void gateToTheAetherTriggersInTheUpkeepOfEachOfThreePlayers(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Gate to the Aether").library("Spellbook", "Island", "Swamp"))
                .player(BOB, p -> p.library("Grizzly Bears", "Island", "Swamp"))
                .player(CAROL, p -> p.library("Hill Giant", "Shock", "Swamp"))
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);
        game.resolve(by(BOB, accepting()));
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");

        game.advanceTo(CAROL, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Gate to the Aether");
        game.resolve(by(CAROL, declining()));
        assertThat(game.battlefield(CAROL)).isEmpty();
        assertThat(game.library(CAROL)).containsExactly("Hill Giant", "Shock", "Swamp");

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.hand(CAROL)).containsExactly("Hill Giant");
        assertThat(game.stack()).containsExactly("ability of Gate to the Aether");
        game.resolve(by(ALICE, accepting()));
        assertThat(game.battlefield(ALICE)).containsExactly("Gate to the Aether", "Spellbook");
        assertThat(game.library(BOB)).containsExactly("Swamp");
    }

    @CardTest("Gate to the Aether")
    @Rule({"305.4", "305.2"})
    void gateToTheAetherPutsALandWithoutPlayingIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Gate to the Aether")
                                .hand("Mountain", "Island")
                                .library("Forest", "Swamp", "Swamp"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve(accepting());
        assertThat(game.battlefield(ALICE)).containsExactly("Gate to the Aether", "Forest");

        game.advanceTo(PRECOMBAT_MAIN);
        game.play(ALICE, "Mountain");
        assertThat(game.battlefield(ALICE)).containsExactly("Gate to the Aether", "Forest", "Mountain");
        game.assertIllegal("cannot do this now: PlayLand", () -> game.play(ALICE, "Island"));
    }

    @CardTest("Gate to the Aether")
    @Rule({"303.4f", "110.2a"})
    void gateToTheAetherPutsAnAuraThatItsControllerAttaches(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Gate to the Aether", "Grizzly Bears")
                                .library("Holy Strength", "Island", "Swamp"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve(accepting(), enchanting("Grizzly Bears"));

        assertThat(game.permanent("Holy Strength"))
                .isAttachedTo("Grizzly Bears")
                .isControlledBy(ALICE);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 4);
        assertThat(game.library(ALICE)).containsExactly("Island", "Swamp");
    }

    @CardTest("Gate to the Aether")
    @Rule({"603.2b", "603.6a"})
    void gateToTheAetherPutsACardWhoseOwnAbilityTriggers(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Gate to the Aether").library("Venerable Monk", "Island", "Swamp"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve(accepting());
        assertThat(game.stack()).containsExactly("ability of Venerable Monk");
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(22);
    }

    @CardTest("Gate to the Aether")
    @Rule({"603.2b", "603.3b"})
    void twoGatesToTheAetherRevealTwoCardsInARow(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("2 Gate to the Aether")
                                .library("Grizzly Bears", "Hill Giant", "Shock", "Swamp"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP, ordering("Gate to the Aether", "Gate to the Aether"));
        assertThat(game.stack()).containsExactly("ability of Gate to the Aether", "ability of Gate to the Aether");
        game.resolve(accepting());
        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears").doesNotContain("Hill Giant");
        game.resolve(accepting());

        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears", "Hill Giant");
        assertThat(game.library(ALICE)).containsExactly("Shock", "Swamp");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Gate to the Aether")
    @Rule("603.2b")
    void gateToTheAetherDoesNothingWithAnEmptyLibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Gate to the Aether").library())
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Gate to the Aether");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Gate to the Aether");
        assertThat(game.winner()).isEmpty();
    }

    // Myr Incubator

    @CardTest("Myr Incubator")
    @Rule({"701.23b", "111.3", "111.4", "701.21a"})
    void myrIncubatorCreatesAMyrForEachArtifactCardExiled(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Incubator")
                                .mana("{C}{C}{C}{C}{C}{C}")
                                .library("Spellbook", "Grizzly Bears", "Ornithopter", "Forest", "Rod of Ruin"))
                .player(BOB, p -> p.library("Spellbook", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Myr Incubator");
        assertThat(game.graveyard(ALICE)).containsExactly("Myr Incubator");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve(finding("Spellbook", "Ornithopter"));

        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder("Spellbook", "Ornithopter");
        assertThat(game.battlefield(ALICE)).containsExactly("Myr Token", "Myr Token");
        assertThat(game.permanent("Myr Token"))
                .hasPowerToughness(1, 1)
                .hasExactColors()
                .hasExactTypes("artifact", "creature", "myr")
                .hasNoAbilities()
                .isControlledBy(ALICE);
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Forest", "Rod of Ruin");
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(BOB)).containsExactly("Spellbook", "Swamp");
        assertThat(game.battlefield(BOB)).isEmpty();
    }

    @CardTest("Myr Incubator")
    @Rule({"701.23b", "701.21a"})
    void myrIncubatorMayFindNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Incubator")
                                .mana("{C}{C}{C}{C}{C}{C}")
                                .library("Spellbook", "Grizzly Bears", "Ornithopter"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Myr Incubator");
        game.resolve(finding());

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Myr Incubator");
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Spellbook", "Grizzly Bears", "Ornithopter");
    }

    @CardTest("Myr Incubator")
    @Rule({"701.23a", "701.23b"})
    void myrIncubatorFindsEveryArtifactCardButNoOtherCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Incubator")
                                .mana("{C}{C}{C}{C}{C}{C}")
                                .library("Spellbook", "Grizzly Bears", "Ornithopter", "Bonesplitter", "Spellbook"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Myr Incubator");
        game.assertIllegal("cannot choose Grizzly Bears", () -> game.resolve(finding("Spellbook", "Grizzly Bears")));
        game.resolve(finding("Spellbook", "Ornithopter", "Bonesplitter", "Spellbook"));

        assertThat(game.battlefield(ALICE)).containsExactly("Myr Token", "Myr Token", "Myr Token", "Myr Token");
        assertThat(game.exile(ALICE))
                .containsExactlyInAnyOrder("Spellbook", "Ornithopter", "Bonesplitter", "Spellbook");
        assertThat(game.library(ALICE)).containsExactly("Grizzly Bears");
    }

    @CardTest("Myr Incubator")
    @Rule("701.23b")
    void myrIncubatorWithoutAnArtifactCardCreatesNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Incubator")
                                .mana("{C}{C}{C}{C}{C}{C}")
                                .library("Shock", "Grizzly Bears", "Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Myr Incubator");
        game.resolve();

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Shock", "Grizzly Bears", "Forest");
    }

    @CardTest("Myr Incubator")
    @Rule("602.2b")
    void myrIncubatorCostsSixManaAndMustBeUntapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Myr Incubator#short").mana("{C}{C}{C}{C}{C}"))
                .player(BOB, p -> p.tapped("Myr Incubator#tapped").mana("{C}{C}{C}{C}{C}{C}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "#short"));
        game.pass();
        game.assertIllegal("already tapped", () -> game.activate(BOB, "#tapped"));
        assertThat(game.battlefield(ALICE)).containsExactly("Myr Incubator#short");
        assertThat(game.battlefield(BOB)).containsExactly("Myr Incubator#tapped");
    }

    // Confusion in the Ranks

    @CardTest("Confusion in the Ranks")
    @Rule({"603.6a", "701.12b", "115.1d"})
    void confusionInTheRanksExchangesTheEnteringCreatureForAnotherPlayersCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Confusion in the Ranks")
                                .hand("Grizzly Bears")
                                .mana("{C}{G}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Spellbook", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears");
        game.resolve(targeting("Hill Giant"));
        assertThat(game.stack()).containsExactly("ability of Confusion in the Ranks");
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE);
        game.resolve();

        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB);
        assertThat(game.permanent("Spellbook")).isControlledBy(BOB);
        assertThat(game.permanent("Confusion in the Ranks")).isControlledBy(ALICE);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB);
    }

    @CardTest("Confusion in the Ranks")
    @Rule({"603.6a", "701.12b", "603.3a"})
    void confusionInTheRanksLetsTheControllerOfTheEnteringPermanentChoose(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Confusion in the Ranks", "Hill Giant", "Craw Wurm"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{C}{G}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.resolve(by(BOB, targeting("Craw Wurm")));
        game.resolve();

        assertThat(game.permanent("Craw Wurm")).isControlledBy(BOB);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE);
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
    }

    @CardTest("Confusion in the Ranks")
    @Rule({"115.1d", "603.3d"})
    void confusionInTheRanksTargetsOnlyAPermanentOfAnotherPlayerThatSharesAType(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Confusion in the Ranks", "Horned Turtle")
                                .hand("Grizzly Bears")
                                .mana("{C}{G}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Spellbook", "Forest", "Glorious Anthem"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears");
        game.assertIllegal("cannot choose Spellbook", () -> game.resolve(targeting("Spellbook")));
        game.assertIllegal("cannot choose Forest", () -> game.resolve(targeting("Forest")));
        game.assertIllegal("cannot choose Glorious Anthem", () -> game.resolve(targeting("Glorious Anthem")));
        game.assertIllegal("cannot choose Horned Turtle", () -> game.resolve(targeting("Horned Turtle")));
        game.assertIllegal("cannot choose Grizzly Bears", () -> game.resolve(targeting("Grizzly Bears")));
        game.resolve(targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB);
    }

    @CardTest("Confusion in the Ranks")
    @Rule("603.3d")
    void confusionInTheRanksDoesNothingWithoutAPermanentThatSharesAType(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Confusion in the Ranks", "Horned Turtle")
                                .hand("Grizzly Bears")
                                .mana("{C}{G}"))
                .player(BOB, p -> p.battlefield("Spellbook", "Forest", "Glorious Anthem"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Confusion in the Ranks", "Horned Turtle", "Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Spellbook", "Forest", "Glorious Anthem");
    }

    @CardTest("Confusion in the Ranks")
    @Rule({"603.6a", "701.12b"})
    void confusionInTheRanksIsExchangedItselfWhenItEnters(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Confusion in the Ranks")
                                .battlefield("Grizzly Bears")
                                .mana("{C}{C}{C}{R}{R}"))
                .player(BOB, p -> p.battlefield("Glorious Anthem", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(4, 4);

        game.cast(ALICE, "Confusion in the Ranks");
        game.assertIllegal("cannot choose Hill Giant", () -> game.resolve(targeting("Hill Giant")));
        game.resolve(targeting("Glorious Anthem"));
        assertThat(game.stack()).containsExactly("ability of Confusion in the Ranks");
        game.resolve();

        assertThat(game.permanent("Confusion in the Ranks")).isControlledBy(BOB);
        assertThat(game.permanent("Glorious Anthem")).isControlledBy(ALICE);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3).isControlledBy(BOB);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3).isControlledBy(ALICE);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Confusion in the Ranks")
    @Rule({"603.6a", "301.1"})
    void confusionInTheRanksLetsAnArtifactCreatureTakeAnArtifactOrACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Confusion in the Ranks")
                                .hand("2 Ornithopter")
                                .mana("{C}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Spellbook", "Forest", "Glorious Anthem"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Ornithopter");
        game.assertIllegal("cannot choose Glorious Anthem", () -> game.resolve(targeting("Glorious Anthem")));
        game.assertIllegal("cannot choose Forest", () -> game.resolve(targeting("Forest")));
        game.resolve(targeting("Spellbook"));
        game.resolve();
        assertThat(game.permanent("Spellbook")).isControlledBy(ALICE);
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant", "Forest", "Glorious Anthem", "Ornithopter");

        game.cast(ALICE, "Ornithopter");
        game.resolve(targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
        assertThat(game.battlefield(BOB)).containsExactly("Forest", "Glorious Anthem", "Ornithopter", "Ornithopter");
    }

    @CardTest("Confusion in the Ranks")
    @Rule({"603.6a", "305.1"})
    void confusionInTheRanksIgnoresALandThatEnters(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Confusion in the Ranks").hand("Forest"))
                .player(BOB, p -> p.battlefield("Mountain", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Forest");

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Forest")).isControlledBy(ALICE);
        assertThat(game.permanent("Mountain")).isControlledBy(BOB);
    }

    @CardTest(table = """
            Confusion in the Ranks | Hill Giant
            Confusion in the Ranks | Grizzly Bears
            """)
    @Rule({"701.12a", "608.2b"})
    void confusionInTheRanksExchangesNothingWhenOnePermanentIsGone(Scenario scenario, String card, String bounced) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(card).hand("Grizzly Bears").mana("{C}{G}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Island").hand("Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears");
        game.resolve(targeting("Hill Giant"));
        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting(bounced));
        game.resolve();
        game.resolve();

        assertThat(game.stack()).isEmpty();
        if ("Hill Giant".equals(bounced)) {
            assertThat(game.hand(BOB)).containsExactly("Hill Giant");
            assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE);
        } else {
            assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
            assertThat(game.permanent("Hill Giant")).isControlledBy(BOB);
        }
    }

    @CardTest("Confusion in the Ranks")
    @Rule({"603.2c", "603.3b", "608.2b"})
    void confusionInTheRanksTriggersForEachTokenAndASecondExchangeOfTheSameTargetFails(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Confusion in the Ranks")
                                .hand("Raise the Alarm")
                                .mana("{C}{W}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Raise the Alarm");
        game.resolve(
                targeting("Hill Giant"),
                targeting("Hill Giant"),
                ordering("Confusion in the Ranks: 1", "Confusion in the Ranks: 2"));
        assertThat(game.stack())
                .containsExactly("ability of Confusion in the Ranks", "ability of Confusion in the Ranks");
        game.resolve();
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
        assertThat(game.battlefield(BOB)).containsExactly("Soldier Token");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
        assertThat(game.battlefield(BOB)).containsExactly("Soldier Token");
        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder("Confusion in the Ranks", "Soldier Token", "Hill Giant");
    }

    @CardTest("Confusion in the Ranks")
    @Rule({"603.6a", "701.12b", "603.3a"})
    void confusionInTheRanksWithThreePlayersInvolvesOnlyTheTwoControllers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Confusion in the Ranks", "Craw Wurm"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .player(
                        CAROL,
                        p -> p.battlefield("Horned Turtle")
                                .hand("Grizzly Bears")
                                .mana("{C}{G}"))
                .startAt(CAROL, PRECOMBAT_MAIN);

        game.cast(CAROL, "Grizzly Bears");
        game.assertIllegal("cannot choose Horned Turtle", () -> game.resolve(by(CAROL, targeting("Horned Turtle"))));
        game.resolve(by(CAROL, targeting("Hill Giant")));
        assertThat(game.stack()).containsExactly("ability of Confusion in the Ranks");
        game.resolve();

        assertThat(game.permanent("Hill Giant")).isControlledBy(CAROL);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB);
        assertThat(game.permanent("Horned Turtle")).isControlledBy(CAROL);
        assertThat(game.battlefield(ALICE)).containsExactly("Confusion in the Ranks", "Craw Wurm");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Confusion in the Ranks")
    @Rule({"603.6a", "701.12b", "303.4e"})
    void confusionInTheRanksExchangesAnAuraThatStaysAttached(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Confusion in the Ranks", "Grizzly Bears")
                                .hand("Holy Strength")
                                .mana("{W}"))
                .player(BOB, p -> p.battlefield("Glorious Anthem", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Holy Strength", targeting("Grizzly Bears"));
        game.assertIllegal("cannot choose Hill Giant", () -> game.resolve(targeting("Hill Giant")));
        game.resolve(targeting("Glorious Anthem"));
        game.resolve();

        assertThat(game.permanent("Holy Strength")).isControlledBy(BOB).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Glorious Anthem")).isControlledBy(ALICE);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE).hasPowerToughness(4, 5);
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB).hasPowerToughness(3, 3);
    }

    // Sculpting Steel

    @CardTest("Sculpting Steel")
    @Rule({"614.1c", "707.2", "707.5"})
    void sculptingSteelEntersAsACopyOfAnArtifactAndWorksAsIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sculpting Steel#steel").mana("{C}{C}{C}{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#steel");
        assertThat(game.stack()).containsExactly("Sculpting Steel#steel");
        game.resolve(accepting(), choosing("Rod of Ruin"));

        assertThat(game.battlefield(ALICE)).containsExactly("Rod of Ruin#steel");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin", "Grizzly Bears");
        assertThat(game.permanent("#steel"))
                .hasExactTypes("artifact")
                .hasExactColors()
                .isControlledBy(ALICE)
                .isUntapped();

        game.activate(ALICE, "#steel", targeting(BOB));
        assertThat(game.permanent("#steel")).isTapped();
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);
    }

    @CardTest("Sculpting Steel")
    @Rule({"614.1c", "707.2"})
    void sculptingSteelCopiesAnArtifactCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Sculpting Steel#steel")
                                .battlefield("Spellbook")
                                .mana("{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#steel");
        game.resolve(accepting(), choosing("Ornithopter"));

        assertThat(game.battlefield(ALICE)).containsExactly("Spellbook", "Ornithopter#steel");
        assertThat(game.permanent("#steel"))
                .hasPowerToughness(0, 2)
                .has("flying")
                .hasExactTypes("artifact", "creature", "thopter")
                .isControlledBy(ALICE);
    }

    @CardTest("Sculpting Steel")
    @Rule("614.1c")
    void sculptingSteelStaysItselfWhenItsControllerDeclines(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sculpting Steel#steel").mana("{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#steel");
        game.resolve(declining());

        assertThat(game.battlefield(ALICE)).containsExactly("Sculpting Steel#steel");
        assertThat(game.permanent("#steel"))
                .hasExactTypes("artifact")
                .hasExactColors()
                .isUntapped();
    }

    @CardTest("Sculpting Steel")
    @Rule({"614.1c", "608.2d"})
    void sculptingSteelStaysItselfWithoutAnArtifactToCopy(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Sculpting Steel#steel")
                                .battlefield("Grizzly Bears", "Glorious Anthem")
                                .mana("{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#steel");
        game.resolve();

        assertThat(game.battlefield(ALICE))
                .containsExactly("Grizzly Bears", "Glorious Anthem", "Sculpting Steel#steel");
        assertThat(game.permanent("#steel")).hasExactTypes("artifact");
    }

    @CardTest("Sculpting Steel")
    @Rule("614.1c")
    void sculptingSteelCannotCopyAPermanentThatIsNotAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sculpting Steel#steel").mana("{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Forest", "Glorious Anthem", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#steel");
        game.assertIllegal("cannot choose Grizzly Bears", () -> game.resolve(accepting(), choosing("Grizzly Bears")));
        game.assertIllegal("cannot choose Forest", () -> game.resolve(accepting(), choosing("Forest")));
        game.assertIllegal(
                "cannot choose Glorious Anthem", () -> game.resolve(accepting(), choosing("Glorious Anthem")));
        game.resolve(accepting(), choosing("Spellbook"));

        assertThat(game.battlefield(ALICE)).containsExactly("Spellbook#steel");
    }

    @CardTest("Sculpting Steel")
    @Rule({"707.5", "614.1c"})
    void sculptingSteelEntersTappedAsACopyOfAnArtifactThatEntersTapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sculpting Steel#steel").mana("{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Star Compass"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#steel");
        game.resolve(accepting(), choosing("Star Compass"));

        assertThat(game.permanent("#steel")).isTapped().isControlledBy(ALICE);
        assertThat(game.battlefield(ALICE)).containsExactly("Star Compass#steel");
        assertThat(game.battlefield(BOB)).containsExactly("Star Compass");
    }

    @CardTest("Sculpting Steel")
    @Rule({"707.5", "707.2"})
    void sculptingSteelEntersWithTheCountersThatTheCopiedTextGives(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sculpting Steel#steel").mana("{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Clockwork Beetle#original").counters("#original", 1, "+1/+1"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("#original")).hasPowerToughness(1, 1);

        game.cast(ALICE, "#steel");
        game.resolve(accepting(), choosing("#original"));

        assertThat(game.permanent("#steel"))
                .hasCounters(2, "+1/+1")
                .hasPowerToughness(2, 2)
                .hasExactTypes("artifact", "creature", "insect");
        assertThat(game.permanent("#original")).hasCounters(1, "+1/+1").hasPowerToughness(1, 1);
    }

    @CardTest("Sculpting Steel")
    @Rule({"707.2", "115.10a"})
    void sculptingSteelCopiesNeitherCountersNorAurasNorEquipmentNorTheTappedStatus(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sculpting Steel#steel").mana("{C}{C}{C}"))
                .player(
                        BOB,
                        p -> p.tapped("Ornithopter#original")
                                .attached("Holy Strength", "Ornithopter#original")
                                .attached("Lightning Greaves", "Ornithopter#original")
                                .counters("#original", 1, "+1/+1"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("#original")).hasPowerToughness(2, 5).has("shroud", "haste");

        game.cast(ALICE, "#steel");
        game.resolve(accepting(), choosing("#original"));

        assertThat(game.permanent("#steel"))
                .hasPowerToughness(0, 2)
                .hasCounters(0, "+1/+1")
                .has("flying")
                .doesNotHave("shroud", "haste")
                .isUntapped()
                .isControlledBy(ALICE);
        assertThat(game.permanent("#original")).hasPowerToughness(2, 5).isTapped();
        assertThat(game.permanent("Holy Strength")).isAttachedTo("Ornithopter#original");
        assertThat(game.permanent("Lightning Greaves")).isAttachedTo("Ornithopter#original");
    }

    @CardTest("Sculpting Steel")
    @Rule({"707.2", "301.5b"})
    void sculptingSteelCopiesAnEquipmentThatItsControllerCanAttach(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Sculpting Steel#steel")
                                .battlefield("Grizzly Bears")
                                .mana("{C}{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Hill Giant").attached("Bonesplitter", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#steel");
        game.resolve(accepting(), choosing("Bonesplitter"));
        assertThat(game.permanent("#steel")).isNotAttached().hasExactTypes("artifact", "equipment");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);

        game.activate(ALICE, "#steel", targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.permanent("#steel")).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 2);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(5, 3);
    }

    @CardTest("Sculpting Steel")
    @Rule({"707.5", "603.6a"})
    void sculptingSteelTriggersTheEnterAbilityThatItCopies(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Sculpting Steel#steel")
                                .battlefield("Serum Tank#original")
                                .mana("{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#steel");
        game.resolve(accepting(), choosing("#original"), ordering("#original", "#steel"));
        assertThat(game.stack()).containsExactly("ability of Serum Tank", "ability of Serum Tank");
        game.resolveStack();

        assertThat(game.permanent("#steel")).hasCounters(1, "charge");
        assertThat(game.permanent("#original")).hasCounters(1, "charge");
    }

    @CardTest("Sculpting Steel")
    @Rule({"707.3", "707.2"})
    void sculptingSteelCopiesWhatAnotherSculptingSteelCopied(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Sculpting Steel#first", "Sculpting Steel#second")
                                .mana("{C}{C}{C}{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Ornithopter#original"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#first");
        game.resolve(accepting(), choosing("#original"));
        game.cast(ALICE, "#second");
        game.resolve(accepting(), choosing("#first"));

        assertThat(game.battlefield(ALICE)).containsExactly("Ornithopter#first", "Ornithopter#second");
        assertThat(game.permanent("#second"))
                .hasPowerToughness(0, 2)
                .has("flying")
                .hasExactTypes("artifact", "creature", "thopter");
    }

    @CardTest("Sculpting Steel")
    @Rule({"111.3", "707.2", "111.7"})
    void sculptingSteelCopiesATokenWithoutBecomingOne(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Sculpting Steel#steel", "Unsummon")
                                .battlefield("Nuisance Engine", "Island")
                                .mana("{C}{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nuisance Engine");
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Nuisance Engine", "Island", "Pest Token");

        game.cast(ALICE, "#steel");
        game.resolve(accepting(), choosing("Pest Token"));
        assertThat(game.battlefield(ALICE))
                .containsExactly("Nuisance Engine", "Island", "Pest Token", "Pest Token#steel");
        assertThat(game.permanent("#steel"))
                .hasPowerToughness(0, 1)
                .hasExactColors()
                .hasExactTypes("artifact", "creature", "pest")
                .hasNoAbilities();

        game.cast(ALICE, "Unsummon", paying("Island"), targeting("#steel"));
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Sculpting Steel#steel");
        assertThat(game.battlefield(ALICE)).containsExactly("Nuisance Engine", "Island", "Pest Token");
    }

    @CardTest("Sculpting Steel")
    @Rule({"400.7", "707.2"})
    void sculptingSteelIsItselfAgainWhenItLeavesTheBattlefield(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sculpting Steel#steel").mana("{C}{C}{C}"))
                .player(
                        BOB,
                        p -> p.battlefield("Ornithopter#original", "Island").hand("Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#steel");
        game.resolve(accepting(), choosing("#original"));
        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("#steel"));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Sculpting Steel#steel");
        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.battlefield(BOB)).containsExactly("Ornithopter#original", "Island");
    }

    @CardTest("Sculpting Steel")
    @Rule({"707.2", "704.5j"})
    void sculptingSteelAsACopyOfYourLegendaryArtifactFallsUnderTheLegendRule(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Sculpting Steel#steel")
                                .battlefield("Sword of Kaldra#original")
                                .mana("{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#steel");
        game.resolve(accepting(), choosing("#original"), keeping("#steel"));

        assertThat(game.battlefield(ALICE)).containsExactly("Sword of Kaldra#steel");
        assertThat(game.permanent("#steel")).hasExactTypes("legendary", "artifact", "equipment");
        assertThat(game.graveyard(ALICE)).containsExactly("Sword of Kaldra#original");
    }

    @CardTest("Sculpting Steel")
    @Rule({"707.2", "704.5j"})
    void sculptingSteelAsACopyOfAnOpponentsLegendaryArtifactKeepsBoth(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sculpting Steel#steel").mana("{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Sword of Kaldra#original"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#steel");
        game.resolve(accepting(), choosing("#original"));

        assertThat(game.battlefield(ALICE)).containsExactly("Sword of Kaldra#steel");
        assertThat(game.battlefield(BOB)).containsExactly("Sword of Kaldra#original");
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.graveyard(BOB)).isEmpty();
    }
}
