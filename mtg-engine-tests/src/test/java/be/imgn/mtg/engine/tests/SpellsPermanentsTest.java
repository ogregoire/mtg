package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.spending;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.BEGINNING_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.Answer;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Player;
import be.imgn.mtg.engine.testing.Scenario;
import java.util.List;

/** Spells that return, tap, untap or exchange permanents, or change their text. */
class SpellsPermanentsTest {
    @CardTest(table = """
            Unsummon  | {U}    | Hill Giant     | Spellbook
            Unsummon  | {U}    | Grizzly Bears  | Forest
            Boomerang | {U}{U} | Hill Giant     | Bob
            Boomerang | {U}{U} | Spellbook      | Bob
            Boomerang | {U}{U} | Treasure Trove | Alice
            Boomerang | {U}{U} | Forest         | Bob
            """)
    @Rule({"115.1", "400.3"})
    void returnsOnlyItsTarget(Scenario scenario, String card, String mana, String target, String illegal) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears", "Spellbook", "Treasure Trove", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose " + illegal, () -> game.cast(ALICE, card, targeting(illegal)));
        game.cast(ALICE, card, targeting(target));
        game.resolve();

        assertThat(game.hand(BOB)).containsExactly(target);
        assertThat(game.battlefield(BOB)).hasSize(4).doesNotContain(target);
        assertThat(game.graveyard(BOB)).isEmpty();
    }

    @CardTest(table = """
            Unsummon    | {U}             | one
            Boomerang   | {U}{U}          | one
            Evacuation  | {U}{U}{U}{U}{U} | all
            Hibernation | {U}{U}{U}       | all
            """)
    @Rule({"400.3", "704.5m"})
    void returnsToTheHandOfTheOwner(Scenario scenario, String card, String mana, String count) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana).attached("Confiscate", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE);

        if ("one".equals(count)) {
            game.cast(ALICE, card, targeting("Grizzly Bears"));
        } else {
            game.cast(ALICE, card);
        }
        game.resolve();

        assertThat(game.hand(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Confiscate", card);
    }

    @CardTest("Evacuation")
    @Rule("400.3")
    void evacuationReturnsAllCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Evacuation")
                                .mana("{U}{U}{U}{U}{U}")
                                .battlefield("Hill Giant", "Spellbook", "Island"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Phyrexian Hulk", "Treasure Trove"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Evacuation");
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Hill Giant");
        assertThat(game.hand(BOB)).containsExactlyInAnyOrder("Grizzly Bears", "Phyrexian Hulk");
        assertThat(game.battlefield(ALICE)).containsExactly("Spellbook", "Island");
        assertThat(game.battlefield(BOB)).containsExactly("Treasure Trove");
    }

    @CardTest("Hibernation")
    @Rule({"105.2", "400.3"})
    void hibernationReturnsAllGreenPermanents(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Hibernation")
                                .mana("{U}{U}{U}")
                                .battlefield("Grizzly Bears", "Forest", "Spellbook"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Fecundity", "Hill Giant", "Treasure Trove"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Hibernation");
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.hand(BOB)).containsExactlyInAnyOrder("Craw Wurm", "Fecundity");
        assertThat(game.battlefield(ALICE)).containsExactly("Forest", "Spellbook");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant", "Treasure Trove");
    }

    @CardTest("Plow Under")
    @Rule({"115.3", "401.4"})
    void plowUnderPutsTwoLandsOnTopOfALibrary(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Plow Under").mana("{G}{G}{G}{G}{G}"))
                .player(
                        BOB,
                        p -> p.battlefield("Island", "Forest", "Mountain", "Hill Giant")
                                .library("Shock", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("must choose", () -> game.cast(ALICE, "Plow Under", targeting("Island")));
        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Plow Under", targeting("Island", "Island")));
        game.assertIllegal(
                "cannot choose Hill Giant", () -> game.cast(ALICE, "Plow Under", targeting("Island", "Hill Giant")));
        game.cast(ALICE, "Plow Under", targeting("Island", "Forest"));
        game.resolve(by(BOB, ordering("Forest", "Island")));

        assertThat(game.battlefield(BOB)).containsExactly("Mountain", "Hill Giant");
        assertThat(game.library(BOB)).containsExactly("Forest", "Island", "Shock", "Swamp");
    }

    @CardTest("Plow Under")
    @Rule("608.2b")
    void plowUnderStillMovesTheOtherLand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Plow Under")
                                .mana("{G}{G}{G}{G}{G}")
                                .battlefield("Swamp")
                                .library("Shock"))
                .player(
                        BOB,
                        p -> p.battlefield("Island", "Mountain")
                                .hand("Boomerang")
                                .mana("{U}{U}")
                                .library("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Plow Under", targeting("Island", "Swamp"));
        game.pass();
        game.cast(BOB, "Boomerang", targeting("Island"));
        game.resolveStack();

        assertThat(game.library(ALICE)).containsExactly("Swamp", "Shock");
        assertThat(game.library(BOB)).containsExactly("Shock");
        assertThat(game.hand(BOB)).containsExactly("Island");
        assertThat(game.battlefield(BOB)).containsExactly("Mountain");
    }

    @CardTest(table = """
            Twiddle | Spellbook
            Twiddle | Hill Giant
            Twiddle | Forest
            """)
    @Rule({"701.26a", "701.26b", "608.2d"})
    void twiddleTapsOrUntaps(Scenario scenario, String card, String target) {
        var game = scenario.player(ALICE, p -> p.hand("3 Twiddle").mana("{U}{U}{U}"))
                .player(BOB, p -> p.battlefield(target, "Treasure Trove"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Treasure Trove", () -> game.cast(ALICE, card, targeting("Treasure Trove")));
        game.assertIllegal("cannot choose Bob", () -> game.cast(ALICE, card, targeting(BOB)));
        game.cast(ALICE, card, targeting(target));
        game.resolve(accepting());
        assertThat(game.permanent(target)).isTapped();

        game.cast(ALICE, card, targeting(target));
        game.resolve(declining());
        assertThat(game.permanent(target)).isTapped();

        game.cast(ALICE, card, targeting(target));
        game.resolve(accepting());
        assertThat(game.permanent(target)).isUntapped();
    }

    @CardTest("Relentless Assault")
    @Rule({"500.8", "505.1a"})
    void relentlessAssaultLetsAttackersAttackAgain(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Relentless Assault")
                                .battlefield("4 Mountain", "Grizzly Bears")
                                .tapped("Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).isTapped();
        game.cast(ALICE, "Relentless Assault", paying("4 Mountain"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();
        assertThat(game.permanent("Hill Giant")).isTapped();
        assertThat(game.permanent("Mountain")).isTapped();

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        assertThat(game.life(BOB)).isEqualTo(16);

        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(BOB);
    }

    @CardTest("Relentless Assault")
    @Rule({"500.8", "505.1a"})
    void relentlessAssaultAddsPhasesAfterTheFirstMainPhase(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Relentless Assault").mana("{R}{R}{R}{R}").battlefield("Serra Angel"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Relentless Assault");
        game.resolve();
        for (var combat = 1; combat <= 2; combat++) {
            game.advanceTo(DECLARE_ATTACKERS, attacking("Serra Angel"));
            game.advanceTo(POSTCOMBAT_MAIN);
            assertThat(game.activePlayer()).isEqualTo(ALICE);
            assertThat(game.life(BOB)).isEqualTo(20 - 4 * combat);
        }

        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(BOB);
    }

    private static Answer pick(Player player, String card) {
        return by(player, choosing(card));
    }

    @CardTest("Thieves' Auction")
    @Rule({"701.13a", "101.4", "110.2", "603.3"})
    void thievesAuctionDealsOutAllPermanents(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thieves' Auction")
                                .mana("{R}{R}{R}{R}{R}{R}{R}")
                                .battlefield("Forest", "Spellbook"))
                .player(BOB, p -> p.battlefield("Angel of Mercy"))
                .player(CAROL, p -> p.battlefield("Hill Giant", "Treasure Trove"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thieves' Auction");
        game.resolve(
                pick(ALICE, "Hill Giant"),
                pick(BOB, "Angel of Mercy"),
                pick(CAROL, "Forest"),
                pick(ALICE, "Treasure Trove"),
                pick(BOB, "Spellbook"));

        assertThat(game.battlefield(ALICE)).containsExactly("Hill Giant", "Treasure Trove");
        assertThat(game.battlefield(BOB)).containsExactly("Angel of Mercy", "Spellbook");
        assertThat(game.battlefield(CAROL)).containsExactly("Forest");
        for (var card : List.of("Hill Giant", "Treasure Trove", "Angel of Mercy", "Spellbook", "Forest")) {
            assertThat(game.permanent(card)).isTapped();
        }
        assertThat(game.stack()).containsExactly("ability of Angel of Mercy");
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(23);
    }

    @CardTest("Thieves' Auction")
    @Rule({"303.4f", "303.4g"})
    void thievesAuctionReturnsAurasOnlyOntoSomethingLegal(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thieves' Auction")
                                .mana("{R}{R}{R}{R}{R}{R}{R}")
                                .battlefield("Forest"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").attached("Holy Strength", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thieves' Auction");
        game.assertIllegal("cannot choose Holy Strength", () -> game.resolve(pick(ALICE, "Holy Strength")));
        game.resolve(pick(ALICE, "Forest"), pick(BOB, "Grizzly Bears"), pick(ALICE, "Holy Strength"));

        assertThat(game.permanent("Holy Strength"))
                .isControlledBy(ALICE)
                .isAttachedTo("Grizzly Bears")
                .isTapped();
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB).hasPowerToughness(3, 4);
    }

    @CardTest("Thieves' Auction")
    @Rule("303.4g")
    void thievesAuctionLeavesAnAuraInExileThatCanEnchantNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Natural Affinity", "Holy Strength", "Thieves' Auction")
                                .mana("{G}{G}{G}{W}{R}{R}{R}{R}{R}{R}{R}")
                                .battlefield("Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Natural Affinity", spending("{G}{G}{G}"));
        game.resolve();
        game.cast(ALICE, "Holy Strength", targeting("Forest"));
        game.resolve();
        game.cast(ALICE, "Thieves' Auction");
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Forest");
        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.exile(ALICE)).containsExactly("Holy Strength");
    }

    @CardTest("Thieves' Auction")
    @Rule("701.13a")
    void thievesAuctionLeavesTokens(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thieves' Auction", "Volcanic Hammer")
                                .mana("{R}{R}")
                                .battlefield("7 Mountain", "Rukh Egg"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Volcanic Hammer", targeting("Rukh Egg"));
        game.resolveStack();
        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, "Thieves' Auction", paying("7 Mountain"));
        game.resolve(
                pick(ALICE, "Mountain"),
                pick(BOB, "Mountain"),
                pick(ALICE, "Mountain"),
                pick(BOB, "Mountain"),
                pick(ALICE, "Mountain"),
                pick(BOB, "Mountain"),
                pick(ALICE, "Mountain"));

        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder("Bird Token", "Mountain", "Mountain", "Mountain", "Mountain");
        assertThat(game.permanent("Bird Token")).isUntapped().hasPowerToughness(4, 4);
        assertThat(game.battlefield(BOB)).containsExactly("Mountain", "Mountain", "Mountain");
    }

    @CardTest("Mind Bend")
    @Rule({"612.1", "612.2", "611.2a"})
    void mindBendChangesALandwalk(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mind Bend").mana("{U}"))
                .player(BOB, p -> p.battlefield("Bog Wraith"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mind Bend", targeting("Bog Wraith"));
        game.resolve(choosing("swamp"), choosing("island"));
        assertThat(game.permanent("Bog Wraith")).has("islandwalk").doesNotHave("swampwalk");

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Bog Wraith")).has("islandwalk").doesNotHave("swampwalk");
    }

    @CardTest("Mind Bend")
    @Rule({"612.1", "612.2", "305.6"})
    void mindBendChangesABasicLand(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Mind Bend", "Unsummon").mana("{U}").battlefield("Forest"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Bob", () -> game.cast(ALICE, "Mind Bend", targeting(BOB)));
        game.cast(ALICE, "Mind Bend", targeting("Forest"));
        game.resolve(choosing("forest"), choosing("island"));

        assertThat(game.permanent("Forest")).hasExactTypes("basic", "land", "island");
        game.cast(ALICE, "Unsummon", paying("Forest"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.hand(BOB)).containsExactly("Hill Giant");
    }

    /** An ability that another permanent grants is not in the text of the permanent that has it. */
    @CardTest("Mind Bend")
    @Rule({"612.3", "613.1c", "613.1f"})
    void mindBendDoesNotChangeAGrantedAbility(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("2 Mind Bend").mana("{U}{U}"))
                .player(BOB, p -> p.battlefield("Goblin King", "Raging Goblin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mind Bend", targeting("Raging Goblin"));
        game.resolve(choosing("mountain"), choosing("island"));
        assertThat(game.permanent("Raging Goblin")).has("mountainwalk").doesNotHave("islandwalk");

        game.cast(ALICE, "Mind Bend", targeting("Goblin King"));
        game.resolve(choosing("mountain"), choosing("island"));
        assertThat(game.permanent("Raging Goblin")).has("islandwalk").doesNotHave("mountainwalk");
    }

    @CardTest("Mind Bend")
    @Rule({"612.1", "612.2"})
    void mindBendChangesAColorWord(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Mind Bend").mana("{U}{B}{B}").battlefield("Western Paladin"))
                .player(BOB, p -> p.battlefield("Savannah Lions", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mind Bend", targeting("Western Paladin"));
        game.resolve(choosing("white"), choosing("green"));
        game.assertIllegal(
                "cannot choose Savannah Lions",
                () -> game.activate(ALICE, "Western Paladin", targeting("Savannah Lions")));
        game.activate(ALICE, "Western Paladin", targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Western Paladin")).hasExactColors("black");
    }

    @CardTest("Mind Bend")
    @Rule({"612.2", "105.2"})
    void mindBendChangesNothingWithoutTheWord(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mind Bend").mana("{U}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mind Bend", targeting("Grizzly Bears"));
        game.assertIllegal("cannot choose green", () -> game.resolve(choosing("green"), choosing("green")));
        game.resolve(choosing("green"), choosing("blue"));

        assertThat(game.permanent("Grizzly Bears"))
                .hasExactColors("green")
                .hasPowerToughness(2, 2)
                .hasExactTypes("creature", "bear");
    }

    @CardTest("Plow Under")
    @Rule("400.3")
    void plowUnderUsesTheLibraryOfTheOwner(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Plow Under")
                                .mana("{G}{G}{G}{G}{G}")
                                .attached("Confiscate", "Island")
                                .battlefield("Swamp")
                                .library("Shock"))
                .player(BOB, p -> p.battlefield("Island").library("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Island")).isControlledBy(ALICE);

        game.cast(ALICE, "Plow Under", targeting("Island", "Swamp"));
        game.resolve();

        assertThat(game.library(ALICE)).containsExactly("Swamp", "Shock");
        assertThat(game.library(BOB)).containsExactly("Island", "Shock");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Plow Under", "Confiscate");
    }
}
