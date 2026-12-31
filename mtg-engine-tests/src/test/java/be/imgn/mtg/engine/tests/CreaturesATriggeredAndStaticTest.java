package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.finding;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;
import be.imgn.mtg.engine.testing.TestGame;

/** Creatures with triggered abilities, and with static abilities that change power and toughness. */
class CreaturesATriggeredAndStaticTest {
    @CardTest("Merchant of Secrets")
    @Rule({"603.6a", "121.1"})
    void merchantOfSecretsDrawsACard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.library("Forest", "Island")
                                .hand("Merchant of Secrets")
                                .mana("{C}{C}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Merchant of Secrets");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Merchant of Secrets");
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.library(ALICE)).containsExactly("Island");
        assertThat(game.hand(BOB)).isEmpty();
    }

    @CardTest(table = """
            Staunch Defenders | {C}{C}{C}{W}{W}    | 24
            Angel of Mercy    | {C}{C}{C}{C}{W}    | 23
            Vampiric Spirit   | {C}{C}{B}{B}       | 16
            Lava Hounds       | {C}{C}{R}{R}       | 16
            """)
    @Rule({"603.6a", "119.3"})
    void changesTheLifeOfItsController(Scenario scenario, String card, String mana, int life) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of " + card);
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(life);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.battlefield(ALICE)).containsExactly(card);
    }

    @CardTest("Lava Hounds")
    @Rule({"120.3", "615.7"})
    void lavaHoundsDealDamageThatCanBePrevented(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Lava Hounds").mana("{C}{C}{R}{R}").battlefield("Samite Healer"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Lava Hounds");
        game.resolve();
        game.activate(ALICE, "Samite Healer", targeting(ALICE));
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.events()).contains("Lava Hounds deals 3 damage to Alice");
    }

    @CardTest("Vampiric Spirit")
    @Rule("119.3")
    void vampiricSpiritDoesNotDealDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Vampiric Spirit").mana("{C}{C}{B}{B}").battlefield("Samite Healer"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Vampiric Spirit");
        game.resolve();
        game.activate(ALICE, "Samite Healer", targeting(ALICE));
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(16);
    }

    private static TestGame gravedigger(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Gravedigger")
                                .mana("{C}{C}{C}{B}")
                                .graveyard("Grizzly Bears", "Phyrexian Hulk", "Shock"))
                .player(BOB, p -> p.graveyard("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, "Gravedigger");
        return game;
    }

    @CardTest("Gravedigger")
    @Rule({"603.3d", "603.5"})
    void gravediggerReturnsACreatureCard(Scenario scenario) {
        var game = gravedigger(scenario);

        game.assertIllegal("cannot choose Shock for TARGETS", () -> game.resolve(targeting("Shock")));
        game.assertIllegal("cannot choose Hill Giant for TARGETS", () -> game.resolve(targeting("Hill Giant")));
        game.resolve(targeting("Phyrexian Hulk"));
        assertThat(game.stack()).containsExactly("ability of Gravedigger");
        game.resolve(accepting());

        assertThat(game.hand(ALICE)).containsExactly("Phyrexian Hulk");
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears", "Shock");
    }

    @CardTest("Gravedigger")
    @Rule("603.5")
    void gravediggerMayLeaveTheCard(Scenario scenario) {
        var game = gravedigger(scenario);

        game.resolve(targeting("Grizzly Bears"));
        game.resolve(declining());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears", "Phyrexian Hulk", "Shock");
    }

    @CardTest("Gravedigger")
    @Rule("603.3d")
    void gravediggerDoesNothingWithoutACreatureCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Gravedigger").mana("{C}{C}{C}{B}").graveyard("Shock"))
                .player(BOB, p -> p.graveyard("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Gravedigger");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Gravedigger");
    }

    private static TestGame elvishPioneer(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Elvish Pioneer", "Forest", "Mountain", "Urborg Volcano")
                                .mana("{G}"))
                .player(BOB, p -> p.hand("Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, "Elvish Pioneer");
        game.resolve();
        return game;
    }

    @CardTest("Elvish Pioneer")
    @Rule({"603.5", "305.4", "205.4c"})
    void elvishPioneerPutsABasicLandOntoTheBattlefield(Scenario scenario) {
        var game = elvishPioneer(scenario);
        assertThat(game.stack()).containsExactly("ability of Elvish Pioneer");

        game.assertIllegal("cannot choose Urborg Volcano", () -> game.resolve(accepting(), choosing("Urborg Volcano")));
        game.resolve(accepting(), choosing("Forest"));
        assertThat(game.permanent("Forest")).isTapped().isControlledBy(ALICE);
        assertThat(game.hand(ALICE)).containsExactly("Mountain", "Urborg Volcano");

        game.play(ALICE, "Mountain");
        assertThat(game.permanent("Mountain")).isUntapped();
    }

    @CardTest("Elvish Pioneer")
    @Rule("603.5")
    void elvishPioneerMayPutNoLand(Scenario scenario) {
        var game = elvishPioneer(scenario);

        game.resolve(declining());

        assertThat(game.battlefield(ALICE)).containsExactly("Elvish Pioneer");
        assertThat(game.hand(ALICE)).containsExactly("Forest", "Mountain", "Urborg Volcano");
    }

    @CardTest("Hunted Wumpus")
    @Rule({"603.5", "608.2d"})
    void huntedWumpusLetsEachOtherPlayerPutACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Hunted Wumpus", "Grizzly Bears").mana("{C}{C}{C}{G}"))
                .player(BOB, p -> p.hand("Hill Giant", "Craw Wurm", "Shock"))
                .player(CAROL, p -> p.hand("Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Hunted Wumpus");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Hunted Wumpus");
        game.assertIllegal(
                "cannot choose Shock",
                () -> game.resolve(by(BOB, accepting()), by(BOB, choosing("Shock")), by(CAROL, declining())));
        game.resolve(by(BOB, accepting()), by(BOB, choosing("Craw Wurm")), by(CAROL, declining()));

        assertThat(game.permanent("Craw Wurm")).isControlledBy(BOB).isUntapped();
        assertThat(game.hand(BOB)).containsExactly("Hill Giant", "Shock");
        assertThat(game.hand(CAROL)).containsExactly("Glory Seeker");
        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Hunted Wumpus");
    }

    @CardTest("Hunted Wumpus")
    @Rule("608.2d")
    void huntedWumpusLetsAllOtherPlayersPutACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Hunted Wumpus").mana("{C}{C}{C}{G}"))
                .player(BOB, p -> p.hand("Hill Giant"))
                .player(CAROL, p -> p.hand("Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Hunted Wumpus");
        game.resolve();
        game.resolve(
                by(BOB, accepting()),
                by(BOB, choosing("Hill Giant")),
                by(CAROL, accepting()),
                by(CAROL, choosing("Glory Seeker")));

        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
        assertThat(game.battlefield(CAROL)).containsExactly("Glory Seeker");
    }

    private static TestGame woodElves(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.library("Island", "Forest", "Mountain")
                                .hand("Wood Elves")
                                .mana("{C}{C}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, "Wood Elves");
        game.resolve();
        return game;
    }

    @CardTest("Wood Elves")
    @Rule({"603.6a", "701.23a"})
    void woodElvesFindAForest(Scenario scenario) {
        var game = woodElves(scenario);
        assertThat(game.stack()).containsExactly("ability of Wood Elves");

        game.assertIllegal("cannot choose Island for SEARCH", () -> game.resolve(finding("Island")));
        game.resolve(finding("Forest"));

        assertThat(game.permanent("Forest")).isUntapped().isControlledBy(ALICE);
        assertThat(game.events()).contains("Alice shuffles their library");
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Island", "Mountain");
    }

    @CardTest("Wood Elves")
    @Rule("701.23b")
    void woodElvesMayFindNothing(Scenario scenario) {
        var game = woodElves(scenario);

        game.resolve(finding());

        assertThat(game.battlefield(ALICE)).containsExactly("Wood Elves");
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Island", "Forest", "Mountain");
    }

    private static TestGame avenFisherDies(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.library("Forest", "Island").battlefield("Aven Fisher"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Shock", targeting("Aven Fisher"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Aven Fisher");
        assertThat(game.stack()).containsExactly("ability of Aven Fisher");
        return game;
    }

    @CardTest("Aven Fisher")
    @Rule({"700.4", "603.10a", "603.5"})
    void avenFisherDrawsACardWhenItDies(Scenario scenario) {
        var game = avenFisherDies(scenario);

        game.resolve(by(ALICE, accepting()));

        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.hand(BOB)).isEmpty();
    }

    @CardTest("Aven Fisher")
    @Rule("603.5")
    void avenFisherMayDrawNoCard(Scenario scenario) {
        var game = avenFisherDies(scenario);

        game.resolve(by(ALICE, declining()));

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactly("Forest", "Island");
    }

    @CardTest("Aven Fisher")
    @Rule("700.4")
    void avenFisherDoesNotTriggerWhenItReturnsToHand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Unsummon").mana("{U}").battlefield("Aven Fisher"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Unsummon", targeting("Aven Fisher"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).containsExactly("Aven Fisher");
    }

    @CardTest("Aven Cloudchaser")
    @Rule({"603.3d", "701.8a"})
    void avenCloudchaserDestroysAnEnchantment(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Aven Cloudchaser").mana("{C}{C}{C}{W}").battlefield("Glorious Anthem"))
                .player(BOB, p -> p.battlefield("Hill Giant").attached("Flight", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Aven Cloudchaser");
        game.assertIllegal("cannot choose Hill Giant for TARGETS", () -> game.resolve(targeting("Hill Giant")));
        game.resolve(targeting("Flight"));
        assertThat(game.stack()).containsExactly("ability of Aven Cloudchaser");
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Flight");
        assertThat(game.battlefield(ALICE)).containsExactly("Glorious Anthem", "Aven Cloudchaser");
    }

    @CardTest("Aven Cloudchaser")
    @Rule("603.3d")
    void avenCloudchaserMustDestroyTheOnlyEnchantment(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Aven Cloudchaser").mana("{C}{C}{C}{W}").battlefield("Glorious Anthem"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Aven Cloudchaser");
        game.resolveStack();

        assertThat(game.graveyard(ALICE)).containsExactly("Glorious Anthem");
        assertThat(game.permanent("Aven Cloudchaser")).hasPowerToughness(2, 2);
    }

    @CardTest("Aven Cloudchaser")
    @Rule("603.3d")
    void avenCloudchaserDoesNothingWithoutAnEnchantment(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Aven Cloudchaser").mana("{C}{C}{C}{W}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Aven Cloudchaser");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    @CardTest("Thieving Magpie")
    @Rule({"603.2", "510.3a"})
    void thievingMagpieDrawsACardForDamageToAnOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.library("Forest", "Island").battlefield("Thieving Magpie"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Thieving Magpie"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.stack()).containsExactly("ability of Thieving Magpie");
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.hand(BOB)).isEmpty();
    }

    @CardTest("Thieving Magpie")
    @Rule("603.2")
    void thievingMagpieDrawsNothingForDamageToACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Thieving Magpie"))
                .player(BOB, p -> p.battlefield("Storm Crow"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Thieving Magpie"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Storm Crow", "Thieving Magpie"));

        assertThat(game.permanent("Storm Crow")).hasDamage(1);
        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Emperor Crocodile")
    @Rule({"603.8", "701.21a"})
    void emperorCrocodileIsSacrificedWhenItIsAlone(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Emperor Crocodile", "Fugitive Wizard", "Forest"))
                .player(BOB, p -> p.hand("Shock").mana("{R}").battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.stack()).isEmpty();

        game.cast(BOB, "Shock", targeting("Fugitive Wizard"));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Emperor Crocodile");
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Forest");
        assertThat(game.graveyard(ALICE)).containsExactly("Fugitive Wizard", "Emperor Crocodile");
        assertThat(game.events()).doesNotContain("Emperor Crocodile is destroyed");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    @CardTest("Emperor Crocodile")
    @Rule({"603.8", "603.4"})
    void emperorCrocodileIsSacrificedEvenIfItIsNoLongerAlone(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shock", "Natural Affinity")
                                .mana("{C}{C}{G}{R}")
                                .battlefield("Emperor Crocodile", "Fugitive Wizard", "Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Fugitive Wizard"));
        game.resolve();
        game.cast(ALICE, "Natural Affinity");
        game.resolve();
        assertThat(game.permanent("Forest")).hasExactTypes("basic", "land", "forest", "creature");
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Forest");
        assertThat(game.graveyard(ALICE)).contains("Emperor Crocodile");
    }

    @CardTest(table = """
            Goblin King     | Goblin Raider  | 3 | 3 | mountainwalk
            Elvish Champion | Norwood Ranger | 2 | 3 | forestwalk
            """)
    @Rule({"611.3a", "109.2"})
    void strengthensAllOthersOfItsType(
            Scenario scenario, String card, String other, int power, int toughness, String keyword) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, other + "#mine", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield(other + "#theirs"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("#mine")).hasPowerToughness(power, toughness).has(keyword);
        assertThat(game.permanent("#theirs"))
                .hasPowerToughness(power, toughness)
                .has(keyword);
        assertThat(game.permanent(card)).hasPowerToughness(2, 2).doesNotHave(keyword);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2).doesNotHave(keyword);
    }

    @CardTest(table = """
            Goblin King     | mountainwalk
            Elvish Champion | forestwalk
            """)
    @Rule("611.3a")
    void strengthensAnotherCopyWhileItIsThere(Scenario scenario, String card, String keyword) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Unsummon").mana("{U}").battlefield(card + "#stays", card + "#leaves"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("#stays")).hasPowerToughness(3, 3).has(keyword);
        assertThat(game.permanent("#leaves")).hasPowerToughness(3, 3).has(keyword);

        game.cast(ALICE, "Unsummon", targeting("#leaves"));
        game.resolve();

        assertThat(game.permanent("#stays")).hasPowerToughness(2, 2).doesNotHave(keyword);
    }

    @CardTest(table = """
            Goblin King     | Goblin Raider  | Mountain
            Elvish Champion | Norwood Ranger | Forest
            """)
    @Rule("702.14c")
    void makesOthersUnblockableForAPlayerWithTheLand(Scenario scenario, String card, String other, String land) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, other))
                .player(BOB, p -> p.battlefield("Hill Giant", land))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card, other));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", other)));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", card));

        assertThat(game.permanent("Hill Giant")).isBlocking();
    }

    @CardTest("Lhurgoyf")
    @Rule({"208.2a", "604.3"})
    void lhurgoyfCountsCreatureCardsInAllGraveyards(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shock")
                                .mana("{R}")
                                .graveyard("Grizzly Bears", "Shock", "Forest")
                                .battlefield("Lhurgoyf", "Fugitive Wizard"))
                .player(BOB, p -> p.graveyard("Hill Giant", "Phyrexian Hulk").exile("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Lhurgoyf")).hasPowerToughness(3, 4);

        game.cast(ALICE, "Shock", targeting("Fugitive Wizard"));
        game.resolve();

        assertThat(game.permanent("Lhurgoyf")).hasPowerToughness(4, 5);
    }

    @CardTest("Lhurgoyf")
    @Rule({"208.2a", "604.3"})
    void lhurgoyfHasItsPowerOnTheStack(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Lhurgoyf").mana("{C}{C}{G}{G}").graveyard("Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Lhurgoyf");

        assertThat(game.onStack("Lhurgoyf")).hasPowerToughness(1, 2);
    }

    @CardTest("Yavimaya Enchantress")
    @Rule({"611.3a", "109.2"})
    void yavimayaEnchantressCountsAllEnchantments(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Demystify")
                                .mana("{W}")
                                .graveyard("Glorious Anthem")
                                .battlefield("Yavimaya Enchantress", "Forest")
                                .attached("Flight", "Yavimaya Enchantress"))
                .player(BOB, p -> p.battlefield("Glorious Anthem"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Yavimaya Enchantress")).hasPowerToughness(4, 4);

        game.cast(ALICE, "Demystify", targeting("Glorious Anthem"));
        game.resolve();

        assertThat(game.permanent("Yavimaya Enchantress")).hasPowerToughness(3, 3);
    }
}
