package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.keeping;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.to;
import static be.imgn.mtg.engine.testing.Answers.x;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.BEGINNING_OF_COMBAT;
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
import java.util.List;

/** Cards of Mirrodin of various kinds, from Auriok Bladewarden to Wanderguard Sentry. */
class MirrodinAssortedTest {
    private static final String SICK = "is new under the control";
    private static final String TOO_EARLY = "cannot do this now";
    private static final String WRONG_TIME = "time is not the right one";

    // ---------------------------------------------------------------- Auriok Bladewarden

    @CardTest("Auriok Bladewarden")
    @Rule({"514.2", "602.2b"})
    void auriokBladewardenGivesItsPowerUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Auriok Bladewarden", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Auriok Bladewarden", targeting(BOB)));
        game.activate(ALICE, "Auriok Bladewarden", targeting("Grizzly Bears"));
        assertThat(game.permanent("Auriok Bladewarden")).isTapped();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Auriok Bladewarden")).hasPowerToughness(1, 1);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Auriok Bladewarden")
    @Rule("115.1")
    void auriokBladewardenCanTargetACreatureOfAnOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Auriok Bladewarden"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Auriok Bladewarden", targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Hill Giant")).hasPowerToughness(4, 4).isControlledBy(BOB);
    }

    @CardTest("Auriok Bladewarden")
    @Rule("608.2h")
    void auriokBladewardenCountsItsPowerAsItIsWhenTheAbilityResolves(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Auriok Bladewarden", "Grizzly Bears", "Forest")
                                .hand("Giant Growth"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Auriok Bladewarden", targeting("Grizzly Bears"));
        game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Auriok Bladewarden"));
        game.resolve();
        assertThat(game.permanent("Auriok Bladewarden")).hasPowerToughness(4, 4);
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(6, 6);
    }

    @CardTest("Auriok Bladewarden")
    @Rule("608.2h")
    void auriokBladewardenDoesNotFollowItsPowerAfterTheAbilityResolved(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Auriok Bladewarden", "Grizzly Bears", "Forest")
                                .hand("Giant Growth"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Auriok Bladewarden", targeting("Grizzly Bears"));
        game.resolve();
        game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Auriok Bladewarden"));
        game.resolve();

        assertThat(game.permanent("Auriok Bladewarden")).hasPowerToughness(4, 4);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
    }

    @CardTest("Auriok Bladewarden")
    @Rule("608.2h")
    void auriokBladewardenCountsEquipmentAndCanTargetItself(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Auriok Bladewarden").attached("Bonesplitter", "Auriok Bladewarden"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Auriok Bladewarden")).hasPowerToughness(3, 1);
        game.activate(ALICE, "Auriok Bladewarden", targeting("Auriok Bladewarden"));
        game.resolve();

        assertThat(game.permanent("Auriok Bladewarden")).hasPowerToughness(6, 4);
    }

    @CardTest("Auriok Bladewarden")
    @Rule({"113.7a", "608.2h"})
    void auriokBladewardenUsesItsLastPowerWhenItDiedMeanwhile(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Auriok Bladewarden", "Grizzly Bears")
                                .attached("Bonesplitter", "Auriok Bladewarden"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Auriok Bladewarden", targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Auriok Bladewarden"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Auriok Bladewarden");
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(5, 5);
    }

    @CardTest(table = """
            Auriok Bladewarden | {C}{W}    | Auriok Bladewarden
            Myr Mindservant    | {C}{C}{C} | Myr Mindservant
            Spikeshot Goblin   | {C}{R}{R} | Bob
            """)
    @Rule("302.6")
    void cannotBeTappedForItsAbilityOnTheTurnItArrives(Scenario scenario, String card, String mana, String target) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();

        if ("Myr Mindservant".equals(card)) {
            game.assertIllegal(SICK, () -> game.activate(ALICE, card));
        } else {
            game.assertIllegal(SICK, () -> game.activate(ALICE, card, targeting(target)));
        }
        assertThat(game.permanent(card)).isUntapped();
        assertThat(game.stack()).isEmpty();
    }

    // ---------------------------------------------------------------- Bosh, Iron Golem

    @CardTest(table = """
            Bosh, Iron Golem | Rod of Ruin          | 4
            Bosh, Iron Golem | Phyrexian Hulk       | 6
            Bosh, Iron Golem | Copper Myr           | 2
            Bosh, Iron Golem | Ornithopter          | 0
            Bosh, Iron Golem | Welding Jar          | 0
            Bosh, Iron Golem | Chalice of the Void  | 0
            """)
    @Rule({"107.3g", "202.3", "202.3e", "608.2h"})
    void boshDealsTheManaValueOfTheSacrificedArtifact(Scenario scenario, String card, String artifact, int damage) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, artifact).mana("{C}{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, sacrificing(artifact), targeting(BOB));
        assertThat(game.graveyard(ALICE)).containsExactly(artifact);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(20 - damage);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.battlefield(ALICE)).containsExactly(card);
        assertThat(game.permanent(card)).isUntapped();
    }

    @CardTest("Bosh, Iron Golem")
    @Rule({"113.7a", "608.2h"})
    void boshCanBeSacrificedToItsOwnAbility(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Bosh, Iron Golem", "Rod of Ruin").mana("{C}{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Bosh, Iron Golem", sacrificing("Bosh, Iron Golem"), targeting(BOB));
        assertThat(game.graveyard(ALICE)).containsExactly("Bosh, Iron Golem");
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(12);
        assertThat(game.events()).contains("Bosh, Iron Golem deals 8 damage to Bob");
        assertThat(game.battlefield(ALICE)).containsExactly("Rod of Ruin");
    }

    @CardTest("Bosh, Iron Golem")
    @Rule({"120.3e", "704.5g"})
    void boshDealsTheDamageToACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Bosh, Iron Golem", "Rod of Ruin").mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Bosh, Iron Golem", sacrificing("Rod of Ruin"), targeting("Craw Wurm"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Bosh, Iron Golem")
    @Rule({"118.3", "701.21a"})
    void boshNeedsAnArtifactOfItsControllerAndRedMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Bosh, Iron Golem", "Grizzly Bears", "Rod of Ruin", "4 Island", "Mountain"))
                .player(BOB, p -> p.battlefield("Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose",
                () -> game.activate(
                        ALICE,
                        "Bosh, Iron Golem",
                        paying("3 Island", "Mountain"),
                        sacrificing("Grizzly Bears"),
                        targeting(BOB)));
        game.assertIllegal(
                "cannot choose",
                () -> game.activate(
                        ALICE,
                        "Bosh, Iron Golem",
                        paying("3 Island", "Mountain"),
                        sacrificing("Ornithopter"),
                        targeting(BOB)));
        game.assertIllegal(
                "cannot pay",
                () -> game.activate(
                        ALICE, "Bosh, Iron Golem", paying("4 Island"), sacrificing("Rod of Ruin"), targeting(BOB)));

        assertThat(game.battlefield(ALICE))
                .containsExactly(
                        "Bosh, Iron Golem",
                        "Grizzly Bears",
                        "Rod of Ruin",
                        "Island",
                        "Island",
                        "Island",
                        "Island",
                        "Mountain");
        assertThat(game.battlefield(BOB)).containsExactly("Ornithopter");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Bosh, Iron Golem")
    @Rule("702.19b")
    void boshTramplesOverItsBlocker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Bosh, Iron Golem"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Bosh, Iron Golem")).hasPowerToughness(6, 7).has("trample");
        game.advanceTo(DECLARE_ATTACKERS, attacking("Bosh, Iron Golem"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Bosh, Iron Golem"));
        game.assertIllegal(
                "must assign lethal damage to all its blockers first",
                () -> game.advanceTo(
                        COMBAT_DAMAGE, assigning("Bosh, Iron Golem", to("Grizzly Bears", 1), to("Bob", 5))));
        game.advanceTo(COMBAT_DAMAGE, assigning("Bosh, Iron Golem", to("Grizzly Bears", 2), to("Bob", 4)));

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Bosh, Iron Golem")).hasDamage(2);
    }

    @CardTest("Bosh, Iron Golem")
    @Rule("704.5j")
    void boshIsLegendary(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Bosh, Iron Golem#old")
                                .hand("Bosh, Iron Golem#new")
                                .mana("{C}{C}{C}{C}{C}{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Bosh, Iron Golem#other"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#new");
        game.resolve(keeping("#new"));

        assertThat(game.graveyard(ALICE)).containsExactly("Bosh, Iron Golem#old");
        assertThat(game.battlefield(ALICE)).containsExactly("Bosh, Iron Golem#new");
        assertThat(game.battlefield(BOB)).containsExactly("Bosh, Iron Golem#other");
    }

    // ---------------------------------------------------------------- Chimney Imp

    @CardTest("Chimney Imp")
    @Rule({"603.6c", "608.2d", "700.4"})
    void chimneyImpMakesAnOpponentPutACardOfTheirChoiceOnTheirLibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Chimney Imp", "Mountain").hand("Shock", "Swamp"))
                .player(BOB, p -> p.hand("Forest", "Hill Giant").library("Island", "Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Chimney Imp"));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting(ALICE)));
        game.resolve(targeting(BOB));
        assertThat(game.stack()).containsExactly("ability of Chimney Imp");
        assertThat(game.hand(BOB)).containsExactly("Forest", "Hill Giant");
        game.resolve(by(BOB, choosing("Hill Giant")));

        assertThat(game.hand(BOB)).containsExactly("Forest");
        assertThat(game.library(BOB)).containsExactly("Hill Giant", "Island", "Plains");
        assertThat(game.events()).doesNotContain("Hill Giant is revealed", "Forest is revealed");
        assertThat(game.hand(ALICE)).containsExactly("Swamp");
        assertThat(game.library(ALICE)).hasSize(20);
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Chimney Imp", "Shock");
    }

    @CardTest("Chimney Imp")
    @Rule("609.3")
    void chimneyImpDoesNothingToAnEmptyHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Chimney Imp", "Mountain").hand("Shock"))
                .player(BOB, p -> p.library("Island", "Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Chimney Imp"));
        game.resolve(targeting(BOB));
        game.resolve();

        assertThat(game.library(BOB)).containsExactly("Island", "Plains");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Chimney Imp")
    @Rule("115.1")
    void chimneyImpAffectsOnlyTheTargetOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Chimney Imp"))
                .player(
                        BOB,
                        p -> p.hand("Shock", "Forest").battlefield("Mountain").library("Island"))
                .player(CAROL, p -> p.hand("Swamp", "Hill Giant").library("Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Chimney Imp"));
        game.resolve(targeting(CAROL));
        game.resolve(by(CAROL, choosing("Swamp")));

        assertThat(game.library(CAROL)).containsExactly("Swamp", "Plains");
        assertThat(game.hand(CAROL)).containsExactly("Hill Giant");
        assertThat(game.hand(BOB)).containsExactly("Forest");
        assertThat(game.library(BOB)).containsExactly("Island");
    }

    @CardTest("Chimney Imp")
    @Rule("700.4")
    void chimneyImpDoesNotTriggerWhenItReturnsToTheHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Chimney Imp", "Island").hand("Unsummon"))
                .player(BOB, p -> p.hand("Forest", "Hill Giant").library("Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Unsummon", paying("Island"), targeting("Chimney Imp"));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Chimney Imp");
        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(BOB)).containsExactly("Forest", "Hill Giant");
        assertThat(game.library(BOB)).containsExactly("Plains");
    }

    @CardTest(table = """
            Chimney Imp     | 1 | 2
            Neurok Familiar | 1 | 1
            """)
    @Rule("702.9b")
    void fliesOverCreaturesWithoutFlying(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Wind Drake"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent(card)).hasPowerToughness(power, toughness).has("flying");
        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", card)));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wind Drake", card));
        assertThat(game.permanent("Wind Drake")).isBlocking();
    }

    // ---------------------------------------------------------------- Detonate

    @CardTest("Detonate")
    @Rule({"107.3a", "601.2c", "701.8a"})
    void detonateDestroysAnArtifactOfThatManaValueAndDamagesItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Detonate").mana("{C}{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Ornithopter", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("no legal targets", () -> game.cast(ALICE, "Detonate", x(3), targeting("Rod of Ruin")));
        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Detonate", x(4), targeting("Ornithopter")));
        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Detonate", x(4), targeting("Hill Giant")));
        game.cast(ALICE, "Detonate", x(4), targeting("Rod of Ruin"));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.battlefield(BOB)).containsExactly("Ornithopter", "Hill Giant");
        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.events()).contains("Detonate deals 4 damage to Bob");
        assertThat(game.graveyard(ALICE)).containsExactly("Detonate");
    }

    @CardTest("Detonate")
    @Rule({"107.3a", "202.3"})
    void detonateWithXZeroDestroysAnArtifactThatCostsNothing(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Detonate").mana("{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Detonate", x(0), targeting("Rod of Ruin")));
        game.cast(ALICE, "Detonate", x(0), targeting("Ornithopter"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Ornithopter");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Detonate")
    @Rule("601.2f")
    void detonateCostsXMoreThanRed(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Detonate").mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.cast(ALICE, "Detonate", x(4), targeting("Rod of Ruin")));
        assertThat(game.hand(ALICE)).containsExactly("Detonate");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
    }

    @CardTest("Detonate")
    @Rule({"608.2c", "701.19c"})
    void detonateIgnoresRegeneration(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Detonate").mana("{C}{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Welding Jar"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Detonate", x(4), targeting("Rod of Ruin"));
        game.pass();
        game.activate(BOB, "Welding Jar", targeting("Rod of Ruin"));
        game.resolve();
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Welding Jar", "Rod of Ruin");
        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(16);
    }

    @CardTest("Detonate")
    @Rule("608.2c")
    void detonateDamagesItsOwnControllerForTheirArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Detonate").battlefield("Rod of Ruin").mana("{C}{C}{C}{C}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Detonate", x(4), targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Rod of Ruin", "Detonate");
        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Detonate")
    @Rule({"108.3", "608.2h"})
    void detonateDamagesTheControllerOfAStolenArtifactNotItsOwner(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Steal Artifact", "Detonate").battlefield("4 Island", "5 Mountain"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Steal Artifact", paying("4 Island"), targeting("Rod of Ruin"));
        game.resolve();
        assertThat(game.permanent("Rod of Ruin")).isControlledBy(ALICE);
        game.cast(ALICE, "Detonate", x(4), paying("5 Mountain"), targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Steal Artifact", "Detonate");
        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Detonate")
    @Rule("608.2b")
    void detonateDealsNoDamageWhenTheArtifactIsGone(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Detonate").mana("{C}{R}"))
                .player(BOB, p -> p.battlefield("Aether Spellbomb", "Island").library("Forest", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Detonate", x(1), targeting("Aether Spellbomb"));
        game.pass();
        game.activate(BOB, "Aether Spellbomb: 2", paying("Island"));
        game.resolve();
        assertThat(game.hand(BOB)).containsExactly("Forest");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).containsExactly("Detonate");
        assertThat(game.events()).doesNotContain("Detonate deals 1 damage to Bob");
    }

    @CardTest("Detonate")
    @Rule("307.1")
    void detonateIsASorcery(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Detonate").mana("{C}{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.assertIllegal(TOO_EARLY, () -> game.cast(ALICE, "Detonate", x(4), targeting("Rod of Ruin")));
        assertThat(game.hand(ALICE)).containsExactly("Detonate");
    }

    // ---------------------------------------------------------------- Disciple of the Vault

    @CardTest("Disciple of the Vault")
    @Rule({"603.5", "603.6c"})
    void discipleOfTheVaultDrainsWhenAnArtifactOfItsControllerIsSacrificed(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Disciple of the Vault", "Aether Spellbomb")
                                .mana("{C}")
                                .library("Forest", "Swamp"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Aether Spellbomb: 2", targeting(ALICE)));
        game.activate(ALICE, "Aether Spellbomb: 2", targeting(BOB));
        assertThat(game.stack()).containsExactly("ability of Disciple of the Vault", "ability of Aether Spellbomb");
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve(accepting());

        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.permanent("Disciple of the Vault")).hasPowerToughness(1, 1);
    }

    @CardTest("Disciple of the Vault")
    @Rule("603.6c")
    void discipleOfTheVaultDrainsWhenAnArtifactOfAnOpponentIsDestroyed(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Disciple of the Vault")
                                .hand("Shatter")
                                .mana("{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shatter", targeting("Rod of Ruin"));
        game.resolve(targeting(BOB));
        assertThat(game.stack()).containsExactly("ability of Disciple of the Vault");
        game.resolve(accepting());

        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Disciple of the Vault")
    @Rule("603.5")
    void discipleOfTheVaultMayLeaveTheOpponentAlone(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Disciple of the Vault")
                                .hand("Shatter")
                                .mana("{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shatter", targeting("Rod of Ruin"));
        game.resolve(targeting(BOB));
        game.resolve(declining());

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Disciple of the Vault")
    @Rule("603.6c")
    void discipleOfTheVaultIgnoresACreatureThatIsNotAnArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Disciple of the Vault")
                                .hand("Shock")
                                .mana("{R}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Disciple of the Vault")
    @Rule("603.6c")
    void discipleOfTheVaultIgnoresAnArtifactThatReturnsToTheHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Disciple of the Vault")
                                .hand("Boomerang")
                                .mana("{U}{U}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Boomerang", targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.hand(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Disciple of the Vault")
    @Rule("603.6c")
    void discipleOfTheVaultIgnoresAnArtifactCardMilledFromALibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Disciple of the Vault", "Millstone").mana("{C}{C}"))
                .player(BOB, p -> p.library("Ornithopter", "Rod of Ruin", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Millstone", targeting(BOB));
        game.resolve(by(BOB, ordering("Ornithopter", "Rod of Ruin")));

        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Ornithopter", "Rod of Ruin");
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Disciple of the Vault")
    @Rule({"603.2c", "603.10a"})
    void discipleOfTheVaultSeesTheArtifactsThatDieTogetherWithIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Disciple of the Vault", "2 Ornithopter")
                                .hand("Wrath of God")
                                .mana("{C}{C}{W}{W}"))
                .player(BOB, p -> p.battlefield("Yotian Soldier", "Grizzly Bears", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrath of God");
        game.resolve(
                by(ALICE, ordering("1", "2", "3")),
                by(BOB, ordering("Yotian Soldier", "Grizzly Bears")),
                by(ALICE, ordering("Disciple of the Vault: 1", "Disciple of the Vault: 2", "Disciple of the Vault: 3")),
                targeting(BOB),
                targeting(BOB),
                targeting(BOB));
        assertThat(game.stack())
                .containsExactly(
                        "ability of Disciple of the Vault",
                        "ability of Disciple of the Vault",
                        "ability of Disciple of the Vault");
        game.resolveStack(accepting(), accepting(), accepting());

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
    }

    @CardTest("Disciple of the Vault")
    @Rule("115.1")
    void discipleOfTheVaultDrainsOnlyTheTargetOpponent(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Disciple of the Vault")
                                .hand("Shatter")
                                .mana("{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shatter", targeting("Rod of Ruin"));
        game.resolve(targeting(CAROL));
        game.resolve(accepting());

        assertThat(game.life(CAROL)).isEqualTo(19);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Leveler

    @CardTest("Leveler")
    @Rule({"603.6a", "701.13a"})
    void levelerExilesTheLibraryOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Leveler", "Shock").mana("{C}{C}{C}{C}{C}").library("Forest", "Island", "Swamp"))
                .player(BOB, p -> p.library("Mountain", "Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Leveler");
        game.resolve();
        assertThat(game.permanent("Leveler")).hasPowerToughness(10, 10);
        assertThat(game.stack()).containsExactly("ability of Leveler");
        assertThat(game.library(ALICE)).containsExactly("Forest", "Island", "Swamp");
        game.resolve();

        assertThat(game.library(ALICE)).isEmpty();
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder("Forest", "Island", "Swamp");
        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.library(BOB)).containsExactly("Mountain", "Plains");
        assertThat(game.exile(BOB)).isEmpty();
        assertThat(game.winner()).isEmpty();
    }

    @CardTest("Leveler")
    @Rule({"104.3c", "704.5b"})
    void levelerLosesTheGameOnlyAtTheNextDraw(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Leveler").mana("{C}{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Leveler");
        game.resolveStack();
        assertThat(game.library(ALICE)).isEmpty();
        assertThat(game.exile(ALICE)).hasSize(20);

        game.advanceTo(BOB, UPKEEP);
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.winner()).isEmpty();
        game.pass();
        game.pass();

        assertThat(game.winner()).contains(BOB);
    }

    // ---------------------------------------------------------------- Lifespark Spellbomb

    @CardTest("Lifespark Spellbomb")
    @Rule({"205.1b", "514.2", "601.2c"})
    void lifesparkSpellbombMakesALandACreatureUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lifespark Spellbomb", "Forest", "Grizzly Bears", "Rod of Ruin")
                                .mana("{G}")
                                .library("Island", "Swamp"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, "Lifespark Spellbomb: 1", targeting("Grizzly Bears")));
        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, "Lifespark Spellbomb: 1", targeting("Rod of Ruin")));
        game.activate(ALICE, "Lifespark Spellbomb: 1", targeting("Forest"));
        assertThat(game.graveyard(ALICE)).containsExactly("Lifespark Spellbomb");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.permanent("Forest"))
                .hasPowerToughness(3, 3)
                .hasExactTypes("basic", "land", "creature", "forest")
                .hasExactColors()
                .isUntapped()
                .isControlledBy(ALICE);
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactly("Island", "Swamp");

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Forest")).hasExactTypes("basic", "land", "forest");
    }

    @CardTest("Lifespark Spellbomb")
    @Rule({"302.6", "508.1a"})
    void lifesparkSpellbombLetsALandAttackThatWasThereSinceTheTurnBegan(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lifespark Spellbomb", "Forest").mana("{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Lifespark Spellbomb: 1", targeting("Forest"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Forest"));
        assertThat(game.permanent("Forest")).isAttacking().isTapped();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(17);
    }

    @CardTest("Lifespark Spellbomb")
    @Rule({"302.6", "508.1a"})
    void lifesparkSpellbombLeavesANewLandUnableToAttackOrBeTappedForMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lifespark Spellbomb", "Grizzly Bears")
                                .hand("Forest")
                                .mana("{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Forest");
        game.activate(ALICE, "Lifespark Spellbomb: 1", targeting("Forest"));
        game.resolve();
        assertThat(game.permanent("Forest")).hasPowerToughness(3, 3);

        game.assertIllegal(SICK, () -> game.activate(ALICE, "Forest"));
        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Forest")));
        assertThat(game.permanent("Forest")).isUntapped();
    }

    @CardTest("Lifespark Spellbomb")
    @Rule({"205.1b", "302.6"})
    void lifesparkSpellbombLeavesTheLandItsManaAbility(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lifespark Spellbomb", "Forest")
                                .hand("Giant Growth")
                                .mana("{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Lifespark Spellbomb: 1", targeting("Forest"));
        game.resolve();
        game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Forest"));
        game.resolve();

        assertThat(game.permanent("Forest")).hasPowerToughness(6, 6).isTapped();
    }

    @CardTest("Lifespark Spellbomb")
    @Rule({"115.1", "704.5g"})
    void lifesparkSpellbombMakesALandOfAnOpponentACreatureThatDamageDestroys(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lifespark Spellbomb")
                                .hand("Volcanic Hammer")
                                .mana("{G}{C}{R}"))
                .player(BOB, p -> p.battlefield("Mountain", "Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Lifespark Spellbomb: 1", targeting("Mountain"));
        game.resolve();
        assertThat(game.permanent("Mountain")).hasPowerToughness(3, 3).isControlledBy(BOB);
        assertThat(game.permanent("Island")).hasExactTypes("basic", "land", "island");

        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Volcanic Hammer", targeting("Island")));
        game.cast(ALICE, "Volcanic Hammer", targeting("Mountain"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Mountain");
        assertThat(game.battlefield(BOB)).containsExactly("Island");
    }

    @CardTest("Lifespark Spellbomb")
    @Rule({"121.1", "701.21a"})
    void lifesparkSpellbombDrawsACard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lifespark Spellbomb", "Forest")
                                .mana("{C}")
                                .library("Island", "Swamp"))
                .player(BOB, p -> p.library("Mountain", "Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Lifespark Spellbomb: 2");
        assertThat(game.graveyard(ALICE)).containsExactly("Lifespark Spellbomb");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Island");
        assertThat(game.library(ALICE)).containsExactly("Swamp");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.permanent("Forest")).hasExactTypes("basic", "land", "forest");
    }

    @CardTest("Lifespark Spellbomb")
    @Rule("118.3")
    void lifesparkSpellbombNeedsGreenManaForTheLandAndManaForTheCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lifespark Spellbomb", "Forest").mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Lifespark Spellbomb: 1", targeting("Forest")));
        assertThat(game.battlefield(ALICE)).containsExactly("Lifespark Spellbomb", "Forest");
        game.activate(ALICE, "Lifespark Spellbomb: 2");
        game.resolve();

        game.assertIllegal(
                "zone or time is not the right one",
                () -> game.activate(ALICE, "Lifespark Spellbomb: 1", targeting("Forest")));
        assertThat(game.graveyard(ALICE)).containsExactly("Lifespark Spellbomb");
    }

    // ---------------------------------------------------------------- Myr Mindservant

    @CardTest("Myr Mindservant")
    @Rule("701.24a")
    void myrMindservantShufflesTheLibraryOfItsController(Scenario scenario) {
        var library = List.of(
                "Forest",
                "Island",
                "Swamp",
                "Mountain",
                "Plains",
                "Shock",
                "Grizzly Bears",
                "Hill Giant",
                "Ornithopter",
                "Rod of Ruin",
                "Craw Wurm",
                "Wind Drake");
        var names = library.toArray(String[]::new);
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Mindservant").mana("{C}{C}").library(names))
                .player(BOB, p -> p.library(names))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Myr Mindservant")).hasPowerToughness(1, 1);
        game.activate(ALICE, "Myr Mindservant");
        assertThat(game.permanent("Myr Mindservant")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactlyElementsOf(library);
        game.resolve();

        // Chance would leave the order of twelve cards about never.
        assertThat(game.library(ALICE))
                .containsExactlyInAnyOrderElementsOf(library)
                .isNotEqualTo(library);
        assertThat(game.library(BOB)).containsExactlyElementsOf(library);
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Myr Mindservant")
    @Rule("118.3")
    void myrMindservantNeedsTwoMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Myr Mindservant").mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Myr Mindservant"));
        assertThat(game.permanent("Myr Mindservant")).isUntapped();
    }

    // ---------------------------------------------------------------- Myr Retriever

    @CardTest("Myr Retriever")
    @Rule({"603.6c", "700.4"})
    void myrRetrieverReturnsAnArtifactCardFromTheGraveyardOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Retriever", "Mountain")
                                .hand("Shock")
                                .graveyard("Ornithopter", "Grizzly Bears", "Welding Jar"))
                .player(BOB, p -> p.graveyard("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Myr Retriever")).hasPowerToughness(1, 1);
        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Myr Retriever"));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Rod of Ruin")));
        game.resolve(targeting("Ornithopter"));
        assertThat(game.stack()).containsExactly("ability of Myr Retriever");
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Ornithopter");
        assertThat(game.graveyard(ALICE))
                .containsExactlyInAnyOrder("Grizzly Bears", "Welding Jar", "Myr Retriever", "Shock");
        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin");
    }

    @CardTest("Myr Retriever")
    @Rule("603.3d")
    void myrRetrieverCannotReturnItself(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Retriever", "Mountain")
                                .hand("Shock")
                                .graveyard("Grizzly Bears"))
                .player(BOB, p -> p.graveyard("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Myr Retriever"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Myr Retriever", "Shock");
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Myr Retriever")
    @Rule("601.2c")
    void myrRetrieverCannotTargetItselfAmongOtherArtifactCards(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Retriever", "Mountain")
                                .hand("Shock")
                                .graveyard("Ornithopter"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Myr Retriever"));
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Myr Retriever")));
        game.resolve(targeting("Ornithopter"));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Ornithopter");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Myr Retriever", "Shock");
    }

    @CardTest("Myr Retriever")
    @Rule("603.10a")
    void myrRetrieverCanReturnAnArtifactThatDiedTogetherWithIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Retriever", "Ornithopter")
                                .hand("Wrath of God")
                                .mana("{C}{C}{W}{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrath of God");
        game.resolve(ordering("Myr Retriever", "Ornithopter"), targeting("Ornithopter"));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Ornithopter");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Myr Retriever", "Wrath of God");
    }

    @CardTest("Myr Retriever")
    @Rule({"400.7", "603.10a"})
    void twoMyrRetrieversThatDieTogetherReturnEachOther(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Retriever#first", "Myr Retriever#second")
                                .hand("Wrath of God")
                                .mana("{C}{C}{W}{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wrath of God");
        game.resolve(
                ordering("#first", "#second"),
                ordering("#first", "#second"),
                targeting("#second"),
                targeting("#first"));
        assertThat(game.stack()).containsExactly("ability of Myr Retriever", "ability of Myr Retriever");
        game.resolveStack();

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Myr Retriever#first", "Myr Retriever#second");
        assertThat(game.graveyard(ALICE)).containsExactly("Wrath of God");
    }

    @CardTest("Myr Retriever")
    @Rule("700.4")
    void myrRetrieverDoesNotTriggerWhenItReturnsToTheHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Retriever", "Island")
                                .hand("Unsummon")
                                .graveyard("Ornithopter"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Unsummon", paying("Island"), targeting("Myr Retriever"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).containsExactly("Myr Retriever");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Ornithopter", "Unsummon");
    }

    // ---------------------------------------------------------------- Neurok Familiar

    @CardTest(table = """
            Neurok Familiar | Ornithopter   | hand
            Neurok Familiar | Rod of Ruin   | hand
            Neurok Familiar | Forest        | graveyard
            Neurok Familiar | Grizzly Bears | graveyard
            Neurok Familiar | Shock         | graveyard
            """)
    @Rule({"603.6a", "701.20a"})
    void neurokFamiliarKeepsARevealedArtifactCardAndBuriesAnotherCard(
            Scenario scenario, String card, String top, String zone) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana("{C}{U}").library(top, "Island", "Swamp"))
                .player(BOB, p -> p.library("Rod of Ruin", "Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of " + card);
        assertThat(game.library(ALICE)).containsExactly(top, "Island", "Swamp");
        game.resolve();

        assertThat(game.events()).contains(top + " is revealed").doesNotContain("Island is revealed");
        assertThat(game.library(ALICE)).containsExactly("Island", "Swamp");
        if ("hand".equals(zone)) {
            assertThat(game.hand(ALICE)).containsExactly(top);
            assertThat(game.graveyard(ALICE)).isEmpty();
        } else {
            assertThat(game.hand(ALICE)).isEmpty();
            assertThat(game.graveyard(ALICE)).containsExactly(top);
        }
        assertThat(game.library(BOB)).containsExactly("Rod of Ruin", "Plains");
        assertThat(game.hand(BOB)).isEmpty();
    }

    @CardTest("Neurok Familiar")
    @Rule({"609.3", "704.5b"})
    void neurokFamiliarDoesNothingWithAnEmptyLibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Neurok Familiar").mana("{C}{U}").library())
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Neurok Familiar");
        game.resolveStack();

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.winner()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Neurok Familiar");
    }

    // ---------------------------------------------------------------- Nim Devourer

    @CardTest("Nim Devourer")
    @Rule({"604.3", "613.4c"})
    void nimDevourerGrowsWithTheArtifactsOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Nim Devourer", "Rod of Ruin", "Grizzly Bears", "Swamp")
                                .hand("Ornithopter"))
                .player(
                        BOB,
                        p -> p.battlefield("Yotian Soldier", "Welding Jar", "Spellbook")
                                .hand("Shatter")
                                .mana("{C}{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Nim Devourer")).hasPowerToughness(5, 1);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        game.cast(ALICE, "Ornithopter");
        game.resolve();
        assertThat(game.permanent("Nim Devourer")).hasPowerToughness(6, 1);

        game.pass();
        game.cast(BOB, "Shatter", targeting("Rod of Ruin"));
        game.resolve();
        assertThat(game.permanent("Nim Devourer")).hasPowerToughness(5, 1);
    }

    @CardTest("Nim Devourer")
    @Rule("604.3")
    void nimDevourerHasItsPrintedPowerWithoutArtifacts(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Nim Devourer"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Nim Devourer")).hasPowerToughness(4, 1);
    }

    @CardTest("Nim Devourer")
    @Rule({"110.2a", "113.6b", "701.21a"})
    void nimDevourerReturnsFromTheGraveyardThenItsControllerSacrificesACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.graveyard("Nim Devourer").battlefield("Grizzly Bears", "2 Swamp", "Rod of Ruin"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, UPKEEP);

        game.activate(ALICE, "Nim Devourer", paying("2 Swamp"));
        assertThat(game.stack()).containsExactly("ability of Nim Devourer");
        assertThat(game.graveyard(ALICE)).containsExactly("Nim Devourer");
        game.assertIllegal("cannot choose", () -> game.resolve(sacrificing("Hill Giant")));
        game.assertIllegal("cannot choose", () -> game.resolve(sacrificing("Rod of Ruin")));
        game.resolve(sacrificing("Grizzly Bears"));

        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Swamp", "Swamp", "Rod of Ruin", "Nim Devourer");
        assertThat(game.permanent("Nim Devourer"))
                .isControlledBy(ALICE)
                .isUntapped()
                .hasPowerToughness(5, 1);
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    @CardTest("Nim Devourer")
    @Rule("701.21a")
    void nimDevourerMayBeTheCreatureThatIsSacrificed(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.graveyard("Nim Devourer").battlefield("Grizzly Bears", "2 Swamp"))
                .player(BOB)
                .startAt(ALICE, UPKEEP);

        game.activate(ALICE, "Nim Devourer", paying("2 Swamp"));
        game.resolve(sacrificing("Nim Devourer"));

        assertThat(game.graveyard(ALICE)).containsExactly("Nim Devourer");
        assertThat(game.battlefield(ALICE)).containsExactly("Grizzly Bears", "Swamp", "Swamp");
    }

    @CardTest("Nim Devourer")
    @Rule("701.21a")
    void nimDevourerIsSacrificedWhenItIsTheOnlyCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.graveyard("Nim Devourer").battlefield("2 Swamp"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, UPKEEP);

        game.activate(ALICE, "Nim Devourer", paying("2 Swamp"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Nim Devourer");
        assertThat(game.battlefield(ALICE)).containsExactly("Swamp", "Swamp");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    @CardTest("Nim Devourer")
    @Rule("602.1b")
    void nimDevourerReturnsOnlyDuringTheUpkeepOfItsOwner(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.graveyard("Nim Devourer").battlefield("Grizzly Bears", "2 Swamp"))
                .player(BOB)
                .startAt(BOB, UPKEEP);

        game.pass();
        game.assertIllegal(WRONG_TIME, () -> game.activate(ALICE, "Nim Devourer", paying("2 Swamp")));
        game.advanceTo(ALICE, UPKEEP);
        game.activate(ALICE, "Nim Devourer", paying("2 Swamp"));
        game.resolve(sacrificing("Grizzly Bears"));
        assertThat(game.battlefield(ALICE)).contains("Nim Devourer");
    }

    @CardTest("Nim Devourer")
    @Rule("602.1b")
    void nimDevourerDoesNotReturnDuringTheMainPhase(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.graveyard("Nim Devourer").battlefield("Grizzly Bears", "2 Swamp"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(WRONG_TIME, () -> game.activate(ALICE, "Nim Devourer", paying("2 Swamp")));
        assertThat(game.graveyard(ALICE)).containsExactly("Nim Devourer");
        assertThat(game.permanent("Swamp")).isUntapped();
    }

    @CardTest("Nim Devourer")
    @Rule("113.6b")
    void nimDevourerHasNoAbilityToActivateOnTheBattlefield(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Nim Devourer", "Grizzly Bears", "2 Swamp"))
                .player(BOB)
                .startAt(ALICE, UPKEEP);

        game.assertIllegal(
                "zone or time is not the right one", () -> game.activate(ALICE, "Nim Devourer", paying("2 Swamp")));
        assertThat(game.battlefield(ALICE)).containsExactly("Nim Devourer", "Grizzly Bears", "Swamp", "Swamp");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Nim Devourer")
    @Rule("118.3")
    void nimDevourerNeedsTwoBlackMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.graveyard("Nim Devourer").battlefield("Grizzly Bears", "Swamp", "Island"))
                .player(BOB)
                .startAt(ALICE, UPKEEP);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Nim Devourer", paying("Swamp", "Island")));
        assertThat(game.graveyard(ALICE)).containsExactly("Nim Devourer");
    }

    @CardTest("Nim Devourer")
    @Rule({"101.3", "608.2c", "609.3"})
    void nimDevourerStillMakesItsControllerSacrificeWhenItWasExiledMeanwhile(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.graveyard("Nim Devourer").battlefield("Grizzly Bears", "Hill Giant", "2 Swamp"))
                .player(BOB, p -> p.battlefield("Scrabbling Claws").mana("{C}").library("Forest", "Island"))
                .startAt(ALICE, UPKEEP);

        game.activate(ALICE, "Nim Devourer", paying("2 Swamp"));
        game.pass();
        game.activate(BOB, "Scrabbling Claws: 2", targeting("Nim Devourer"));
        game.resolve();
        assertThat(game.exile(ALICE)).containsExactly("Nim Devourer");
        assertThat(game.hand(BOB)).containsExactly("Forest");
        game.resolve(sacrificing("Grizzly Bears"));

        assertThat(game.exile(ALICE)).containsExactly("Nim Devourer");
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Hill Giant", "Swamp", "Swamp");
    }

    // ---------------------------------------------------------------- Ogre Leadfoot

    @CardTest("Ogre Leadfoot")
    @Rule({"509.1h", "509.3d", "510.1c"})
    void ogreLeadfootDestroysAnArtifactCreatureThatBlocksIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Ogre Leadfoot"))
                .player(BOB, p -> p.battlefield("Phyrexian Hulk"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Ogre Leadfoot")).hasPowerToughness(3, 3);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Ogre Leadfoot"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Phyrexian Hulk", "Ogre Leadfoot"));
        assertThat(game.stack()).containsExactly("ability of Ogre Leadfoot");
        assertThat(game.battlefield(BOB)).containsExactly("Phyrexian Hulk");
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Phyrexian Hulk");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.permanent("Ogre Leadfoot")).hasDamage(0);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Ogre Leadfoot")
    @Rule("509.3d")
    void ogreLeadfootFightsACreatureThatIsNotAnArtifactNormally(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Ogre Leadfoot"))
                .player(BOB, p -> p.battlefield("Giant Spider"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Ogre Leadfoot"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Giant Spider", "Ogre Leadfoot"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.permanent("Giant Spider")).hasDamage(3);
        assertThat(game.permanent("Ogre Leadfoot")).hasDamage(2);
    }

    @CardTest("Ogre Leadfoot")
    @Rule({"509.3d", "510.1c"})
    void ogreLeadfootDestroysOnlyTheArtifactAmongItsBlockers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Ogre Leadfoot"))
                .player(BOB, p -> p.battlefield("Yotian Soldier", "Giant Spider"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Ogre Leadfoot"));
        game.advanceTo(
                DECLARE_BLOCKERS,
                blocking("Yotian Soldier", "Ogre Leadfoot"),
                blocking("Giant Spider", "Ogre Leadfoot"));
        assertThat(game.stack()).containsExactly("ability of Ogre Leadfoot");
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Yotian Soldier");
        assertThat(game.permanent("Giant Spider")).isBlocking();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.permanent("Giant Spider")).hasDamage(3);
        assertThat(game.permanent("Ogre Leadfoot")).hasDamage(2);
    }

    @CardTest("Ogre Leadfoot")
    @Rule({"603.2c", "509.3d"})
    void ogreLeadfootDestroysEachArtifactCreatureThatBlocksIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Ogre Leadfoot"))
                .player(BOB, p -> p.battlefield("Yotian Soldier", "Phyrexian Hulk"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Ogre Leadfoot"));
        game.advanceTo(
                DECLARE_BLOCKERS,
                blocking("Yotian Soldier", "Ogre Leadfoot"),
                blocking("Phyrexian Hulk", "Ogre Leadfoot"),
                ordering("Ogre Leadfoot: 1", "Ogre Leadfoot: 2"));
        assertThat(game.stack()).containsExactly("ability of Ogre Leadfoot", "ability of Ogre Leadfoot");
        game.resolveStack();

        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Yotian Soldier", "Phyrexian Hulk");
        assertThat(game.battlefield(ALICE)).containsExactly("Ogre Leadfoot");
    }

    @CardTest("Ogre Leadfoot")
    @Rule("509.3d")
    void ogreLeadfootDoesNotDestroyAnArtifactCreatureThatItBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Ogre Leadfoot"))
                .player(BOB, p -> p.battlefield("Phyrexian Hulk"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Phyrexian Hulk"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Ogre Leadfoot", "Phyrexian Hulk"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.graveyard(ALICE)).containsExactly("Ogre Leadfoot");
        assertThat(game.permanent("Phyrexian Hulk")).hasDamage(3);
    }

    @CardTest("Ogre Leadfoot")
    @Rule("509.3d")
    void ogreLeadfootIgnoresTheBlockerOfAnotherAttacker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Ogre Leadfoot", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Phyrexian Hulk"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Ogre Leadfoot", "Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Phyrexian Hulk", "Grizzly Bears"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.battlefield(BOB)).containsExactly("Phyrexian Hulk");
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.life(BOB)).isEqualTo(17);
    }

    @CardTest("Ogre Leadfoot")
    @Rule({"509.1h", "701.19a"})
    void ogreLeadfootDestroysABlockerThatRegenerationCanSave(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Ogre Leadfoot"))
                .player(BOB, p -> p.battlefield("Phyrexian Hulk", "Welding Jar"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Ogre Leadfoot"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Phyrexian Hulk", "Ogre Leadfoot"));
        game.pass();
        game.activate(BOB, "Welding Jar", targeting("Phyrexian Hulk"));
        game.resolve();
        game.resolve();
        assertThat(game.permanent("Phyrexian Hulk")).isTapped().isNotInCombat();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.battlefield(BOB)).containsExactly("Phyrexian Hulk");
        assertThat(game.permanent("Phyrexian Hulk")).hasDamage(0);
        assertThat(game.permanent("Ogre Leadfoot")).hasDamage(0);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Rustmouth Ogre

    @CardTest("Rustmouth Ogre")
    @Rule({"510.2", "603.5"})
    void rustmouthOgreMayDestroyAnArtifactOfThePlayerItDamaged(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rustmouth Ogre", "Ornithopter"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Spellbook", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Rustmouth Ogre")).hasPowerToughness(5, 4);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Rustmouth Ogre"));
        game.advanceTo(DECLARE_BLOCKERS);
        game.assertIllegal("cannot choose", () -> game.advanceTo(COMBAT_DAMAGE, targeting("Ornithopter")));
        game.assertIllegal("cannot choose", () -> game.advanceTo(COMBAT_DAMAGE, targeting("Grizzly Bears")));
        game.advanceTo(COMBAT_DAMAGE, targeting("Rod of Ruin"));
        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.stack()).containsExactly("ability of Rustmouth Ogre");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin", "Spellbook", "Grizzly Bears");
        game.resolve(accepting());

        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.battlefield(BOB)).containsExactly("Spellbook", "Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Rustmouth Ogre", "Ornithopter");
    }

    @CardTest("Rustmouth Ogre")
    @Rule("603.5")
    void rustmouthOgreMayLeaveTheArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rustmouth Ogre"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Rustmouth Ogre"));
        game.advanceTo(COMBAT_DAMAGE, targeting("Rod of Ruin"));
        game.resolve(declining());

        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Rustmouth Ogre")
    @Rule("603.3d")
    void rustmouthOgreDoesNothingMoreToAPlayerWithoutArtifacts(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rustmouth Ogre", "Ornithopter"))
                .player(BOB, p -> p.battlefield("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Rustmouth Ogre"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Rustmouth Ogre", "Ornithopter");
    }

    @CardTest("Rustmouth Ogre")
    @Rule("510.1c")
    void rustmouthOgreDoesNotTriggerWhenItDamagesACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rustmouth Ogre"))
                .player(BOB, p -> p.battlefield("Yotian Soldier", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Rustmouth Ogre"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Yotian Soldier", "Rustmouth Ogre"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Yotian Soldier");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Rustmouth Ogre")
    @Rule("608.2k")
    void rustmouthOgreReachesOnlyTheArtifactsOfThePlayerItDamaged(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Rustmouth Ogre"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .player(CAROL, p -> p.battlefield("Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(CAROL, "Rustmouth Ogre"));
        game.advanceTo(DECLARE_BLOCKERS);
        game.assertIllegal("cannot choose", () -> game.advanceTo(COMBAT_DAMAGE, targeting("Rod of Ruin")));
        game.advanceTo(COMBAT_DAMAGE, targeting("Spellbook"));
        game.resolve(accepting());

        assertThat(game.life(CAROL)).isEqualTo(15);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(CAROL)).containsExactly("Spellbook");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
    }

    // ---------------------------------------------------------------- Scrabbling Claws

    @CardTest("Scrabbling Claws")
    @Rule({"608.2d", "701.13a"})
    void scrabblingClawsMakesAPlayerExileACardOfTheirChoice(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Scrabbling Claws").graveyard("Plains", "Island"))
                .player(BOB, p -> p.graveyard("Forest", "Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Scrabbling Claws: 1", targeting(BOB));
        assertThat(game.permanent("Scrabbling Claws")).isTapped();
        game.resolve(by(BOB, choosing("Shock")));

        assertThat(game.exile(BOB)).containsExactly("Shock");
        assertThat(game.graveyard(BOB)).containsExactly("Forest");
        assertThat(game.graveyard(ALICE)).containsExactly("Plains", "Island");
        assertThat(game.battlefield(ALICE)).containsExactly("Scrabbling Claws");
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Scrabbling Claws")
    @Rule("115.1")
    void scrabblingClawsCanTargetItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Scrabbling Claws").graveyard("Plains", "Island"))
                .player(BOB, p -> p.graveyard("Forest", "Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Scrabbling Claws: 1", targeting(ALICE));
        game.assertIllegal("cannot choose", () -> game.resolve(by(ALICE, choosing("Shock"))));
        game.resolve(by(ALICE, choosing("Plains")));

        assertThat(game.exile(ALICE)).containsExactly("Plains");
        assertThat(game.graveyard(ALICE)).containsExactly("Island");
        assertThat(game.graveyard(BOB)).containsExactly("Forest", "Shock");
    }

    @CardTest("Scrabbling Claws")
    @Rule("609.3")
    void scrabblingClawsDoesNothingToAnEmptyGraveyard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Scrabbling Claws").graveyard("Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Scrabbling Claws: 1", targeting(BOB));
        game.resolve();

        assertThat(game.exile(BOB)).isEmpty();
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Plains");
    }

    @CardTest(table = """
            Scrabbling Claws | Shock
            Scrabbling Claws | Plains
            """)
    @Rule({"121.1", "701.13a", "701.21a"})
    void scrabblingClawsExilesACardFromAnyGraveyardAndDraws(Scenario scenario, String card, String target) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card)
                                .mana("{C}")
                                .graveyard("Plains", "Island")
                                .library("Swamp", "Mountain"))
                .player(BOB, p -> p.graveyard("Forest", "Shock").library("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card + ": 2", targeting(target));
        assertThat(game.graveyard(ALICE)).contains(card);
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        if ("Shock".equals(target)) {
            assertThat(game.exile(BOB)).containsExactly("Shock");
            assertThat(game.graveyard(BOB)).containsExactly("Forest");
            assertThat(game.graveyard(ALICE)).containsExactly("Plains", "Island", card);
        } else {
            assertThat(game.exile(ALICE)).containsExactly("Plains");
            assertThat(game.graveyard(ALICE)).containsExactly("Island", card);
            assertThat(game.graveyard(BOB)).containsExactly("Forest", "Shock");
        }
        assertThat(game.hand(ALICE)).containsExactly("Swamp");
        assertThat(game.library(ALICE)).containsExactly("Mountain");
        assertThat(game.hand(BOB)).isEmpty();
    }

    @CardTest("Scrabbling Claws")
    @Rule({"601.2c", "601.2h", "602.2b"})
    void scrabblingClawsCannotExileItselfBecauseItIsSacrificedAfterTheTargetIsChosen(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Scrabbling Claws", "Grizzly Bears").mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "no legal targets", () -> game.activate(ALICE, "Scrabbling Claws: 2", targeting("Scrabbling Claws")));
        game.assertIllegal(
                "no legal targets", () -> game.activate(ALICE, "Scrabbling Claws: 2", targeting("Grizzly Bears")));
        game.assertIllegal("no legal targets", () -> game.activate(ALICE, "Scrabbling Claws: 2"));
        assertThat(game.battlefield(ALICE)).containsExactly("Scrabbling Claws", "Grizzly Bears");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
    }

    @CardTest("Scrabbling Claws")
    @Rule("118.3")
    void scrabblingClawsNeedsManaToBeSacrificed(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Scrabbling Claws"))
                .player(BOB, p -> p.graveyard("Forest", "Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Scrabbling Claws: 2", targeting("Shock")));
        assertThat(game.battlefield(ALICE)).containsExactly("Scrabbling Claws");
        assertThat(game.graveyard(BOB)).containsExactly("Forest", "Shock");
    }

    @CardTest("Scrabbling Claws")
    @Rule("608.2b")
    void scrabblingClawsDrawsNothingWhenTheCardLeftTheGraveyard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Scrabbling Claws").mana("{C}").library("Forest", "Island"))
                .player(BOB, p -> p.graveyard("Nim Devourer").battlefield("Grizzly Bears", "Hill Giant", "2 Swamp"))
                .startAt(BOB, UPKEEP);

        game.pass();
        game.activate(ALICE, "Scrabbling Claws: 2", targeting("Nim Devourer"));
        game.pass();
        game.activate(BOB, "Nim Devourer", paying("2 Swamp"));
        game.resolve(sacrificing("Grizzly Bears"));
        assertThat(game.battlefield(BOB)).contains("Nim Devourer");
        assertThat(game.stack()).containsExactly("ability of Scrabbling Claws");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactly("Forest", "Island");
        assertThat(game.exile(BOB)).isEmpty();
        assertThat(game.battlefield(BOB)).contains("Nim Devourer");
    }

    // ---------------------------------------------------------------- Spikeshot Goblin

    @CardTest(table = """
            Bob           | Spikeshot Goblin deals 1 damage to Bob
            Alice         | Spikeshot Goblin deals 1 damage to Alice
            Grizzly Bears | Spikeshot Goblin deals 1 damage to Grizzly Bears
            """)
    @Rule({"120.3a", "120.3e", "602.2b"})
    void spikeshotGoblinDealsItsPowerToAnyTarget(Scenario scenario, String target, String event) {
        var game = scenario.player(ALICE, p -> p.battlefield("Spikeshot Goblin").mana("{R}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Spikeshot Goblin")).hasPowerToughness(1, 2);
        game.activate(ALICE, "Spikeshot Goblin", targeting(target));
        assertThat(game.permanent("Spikeshot Goblin")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.events()).contains(event);
        assertThat(game.life(BOB)).isEqualTo("Bob".equals(target) ? 19 : 20);
        assertThat(game.life(ALICE)).isEqualTo("Alice".equals(target) ? 19 : 20);
        assertThat(game.permanent("Grizzly Bears")).hasDamage("Grizzly Bears".equals(target) ? 1 : 0);
    }

    @CardTest("Spikeshot Goblin")
    @Rule({"608.2h", "704.5g"})
    void spikeshotGoblinCountsItsEquipment(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Spikeshot Goblin")
                                .attached("Bonesplitter", "Spikeshot Goblin")
                                .mana("{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Spikeshot Goblin", targeting("Hill Giant"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.events()).contains("Spikeshot Goblin deals 3 damage to Hill Giant");
    }

    @CardTest("Spikeshot Goblin")
    @Rule("608.2h")
    void spikeshotGoblinCountsItsPowerAsItIsWhenTheAbilityResolves(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Spikeshot Goblin")
                                .hand("Giant Growth")
                                .mana("{R}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Spikeshot Goblin", targeting(BOB));
        game.cast(ALICE, "Giant Growth", targeting("Spikeshot Goblin"));
        game.resolve();
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(16);
    }

    @CardTest("Spikeshot Goblin")
    @Rule({"113.7a", "608.2h"})
    void spikeshotGoblinDealsItsLastPowerWhenItDiedMeanwhile(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Spikeshot Goblin")
                                .attached("Bonesplitter", "Spikeshot Goblin")
                                .mana("{R}"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Spikeshot Goblin", targeting(BOB));
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Spikeshot Goblin"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Spikeshot Goblin");
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.events()).contains("Spikeshot Goblin deals 3 damage to Bob");
    }

    @CardTest("Spikeshot Goblin")
    @Rule("118.3")
    void spikeshotGoblinNeedsRedMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Spikeshot Goblin").mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Spikeshot Goblin", targeting(BOB)));
        assertThat(game.permanent("Spikeshot Goblin")).isUntapped();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Tangleroot

    @CardTest(table = """
            Tangleroot | Grizzly Bears | 2
            Tangleroot | Ornithopter   | 0
            """)
    @Rule({"106.4", "603.2", "605.1b"})
    void tanglerootGivesGreenManaToThePlayerWhoCastsACreatureSpell(
            Scenario scenario, String card, String creature, int cost) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "2 Forest").hand(creature))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        if (cost == 0) {
            game.cast(ALICE, creature);
        } else {
            game.cast(ALICE, creature, paying(cost + " Forest"));
        }
        assertThat(game.stack()).containsExactly("ability of " + card, creature);
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.mana(ALICE)).isEqualTo("{G}");
        assertThat(game.mana(BOB)).isEmpty();
        assertThat(game.stack()).containsExactly(creature);
    }

    @CardTest("Tangleroot")
    @Rule("603.2")
    void tanglerootGivesTheManaToAnOpponentWhoCastsACreatureSpell(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Tangleroot"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{C}{G}"))
                .player(CAROL)
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        assertThat(game.stack()).containsExactly("ability of Tangleroot", "Grizzly Bears");
        game.resolve();

        assertThat(game.mana(BOB)).isEqualTo("{G}");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.mana(CAROL)).isEmpty();
    }

    @CardTest("Tangleroot")
    @Rule("603.2")
    void tanglerootIgnoresSpellsThatAreNotCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Tangleroot", "Grizzly Bears")
                                .hand("Welding Jar", "Shock", "Forest")
                                .mana("{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Welding Jar");
        assertThat(game.stack()).containsExactly("Welding Jar");
        game.resolve();
        game.cast(ALICE, "Shock", targeting(BOB));
        assertThat(game.stack()).containsExactly("Shock");
        game.resolve();
        game.play(ALICE, "Forest");

        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEmpty();
    }

    @CardTest("Tangleroot")
    @Rule("106.4")
    void tanglerootGivesManaThatPaysForASpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Tangleroot", "Hill Giant").hand("Ornithopter", "Giant Growth"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.cast(ALICE, "Giant Growth", targeting("Hill Giant")));
        game.cast(ALICE, "Ornithopter");
        game.resolve();
        game.cast(ALICE, "Giant Growth", targeting("Hill Giant"));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.permanent("Hill Giant")).hasPowerToughness(6, 6);
    }

    @CardTest("Tangleroot")
    @Rule("500.5")
    void tanglerootGivesManaThatIsLostWhenThePhaseEnds(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Tangleroot").hand("Ornithopter"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Ornithopter");
        game.resolveStack();
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
        game.advanceTo(BEGINNING_OF_COMBAT);

        assertThat(game.mana(ALICE)).isEmpty();
    }

    @CardTest("Tangleroot")
    @Rule("603.2")
    void twoTanglerootsGiveTwoMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Tangleroot").hand("Ornithopter"))
                .player(BOB, p -> p.battlefield("Tangleroot"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Ornithopter");
        assertThat(game.stack()).containsExactly("ability of Tangleroot", "ability of Tangleroot", "Ornithopter");
        game.resolveStack();

        assertThat(game.mana(ALICE)).isEqualTo("{G}{G}");
        assertThat(game.mana(BOB)).isEmpty();
    }

    // ---------------------------------------------------------------- Tel-Jilad Stylus

    @CardTest(table = """
            Tel-Jilad Stylus | Grizzly Bears
            Tel-Jilad Stylus | Forest
            Tel-Jilad Stylus | Tel-Jilad Stylus
            """)
    @Rule({"108.3", "602.2b"})
    void telJiladStylusPutsAPermanentOfItsOwnerOnTheBottomOfTheirLibrary(
            Scenario scenario, String card, String target) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, "Grizzly Bears", "Forest").library("Island", "Swamp"))
                .player(BOB, p -> p.library("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, targeting(target));
        assertThat(game.permanent(card)).isTapped();
        assertThat(game.library(ALICE)).containsExactly("Island", "Swamp");
        game.resolve();

        assertThat(game.library(ALICE)).containsExactly("Island", "Swamp", target);
        assertThat(game.battlefield(ALICE)).hasSize(2).doesNotContain(target);
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.library(BOB)).containsExactly("Mountain");
    }

    @CardTest("Tel-Jilad Stylus")
    @Rule({"108.3", "601.2c"})
    void telJiladStylusCannotTargetAPermanentOfAnotherOwner(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Tel-Jilad Stylus", "4 Island").hand("Steal Artifact"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Tel-Jilad Stylus", targeting("Hill Giant")));
        game.cast(ALICE, "Steal Artifact", paying("4 Island"), targeting("Ornithopter"));
        game.resolve();
        assertThat(game.permanent("Ornithopter")).isControlledBy(ALICE);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Tel-Jilad Stylus", targeting("Ornithopter")));
        assertThat(game.permanent("Tel-Jilad Stylus")).isUntapped();
    }

    @CardTest("Tel-Jilad Stylus")
    @Rule({"108.3", "704.5m"})
    void telJiladStylusTakesBackAPermanentThatAnOpponentControls(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Tel-Jilad Stylus", "Ornithopter").library("Island"))
                .player(
                        BOB,
                        p -> p.battlefield("4 Island").hand("Steal Artifact").library("Mountain"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Steal Artifact", paying("4 Island"), targeting("Ornithopter"));
        game.resolve();
        assertThat(game.permanent("Ornithopter")).isControlledBy(BOB);

        game.pass();
        game.activate(ALICE, "Tel-Jilad Stylus", targeting("Ornithopter"));
        game.resolve();

        assertThat(game.library(ALICE)).containsExactly("Island", "Ornithopter");
        assertThat(game.library(BOB)).containsExactly("Mountain");
        assertThat(game.graveyard(BOB)).containsExactly("Steal Artifact");
        assertThat(game.battlefield(BOB)).containsExactly("Island", "Island", "Island", "Island");
    }

    // ---------------------------------------------------------------- Wanderguard Sentry

    @CardTest("Wanderguard Sentry")
    @Rule({"402.3", "603.6a", "701.20e"})
    void wanderguardSentryShowsItsControllerTheHandOfAnOpponent(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Wanderguard Sentry", "Plains").mana("{C}{C}{C}{C}{U}"))
                .player(BOB, p -> p.hand("Shock", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wanderguard Sentry");
        game.assertIllegal("cannot choose", () -> game.resolve(targeting(ALICE)));
        game.resolve(targeting(BOB));
        assertThat(game.permanent("Wanderguard Sentry")).hasPowerToughness(3, 3);
        assertThat(game.stack()).containsExactly("ability of Wanderguard Sentry");
        assertThat(game.events()).doesNotContain("Alice looks at Shock");
        game.resolve();

        assertThat(game.events())
                .contains("Alice looks at Shock", "Alice looks at Forest")
                .doesNotContain("Shock is revealed", "Forest is revealed", "Bob looks at Plains");
        assertThat(game.hand(BOB)).containsExactly("Shock", "Forest");
        assertThat(game.hand(ALICE)).containsExactly("Plains");
        // Looking lasts only as long as the ability needs it.
        assertThat(game.canSee(ALICE, BOB, "Shock")).isFalse();
    }

    @CardTest("Wanderguard Sentry")
    @Rule({"115.1", "701.20e"})
    void wanderguardSentryShowsOnlyTheHandOfTheTargetAndOnlyToItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Wanderguard Sentry").mana("{C}{C}{C}{C}{U}"))
                .player(BOB, p -> p.hand("Shock", "Forest"))
                .player(CAROL, p -> p.hand("Swamp", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wanderguard Sentry");
        game.resolve(targeting(CAROL));
        game.resolve();

        assertThat(game.events())
                .contains("Alice looks at Swamp", "Alice looks at Hill Giant")
                .doesNotContain(
                        "Alice looks at Shock",
                        "Alice looks at Forest",
                        "Bob looks at Swamp",
                        "Bob looks at Hill Giant",
                        "Swamp is revealed");
        assertThat(game.canSee(BOB, CAROL, "Swamp")).isFalse();
    }

    @CardTest("Wanderguard Sentry")
    @Rule("609.3")
    void wanderguardSentryShowsNothingOfAnEmptyHand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Wanderguard Sentry").mana("{C}{C}{C}{C}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Wanderguard Sentry");
        game.resolve(targeting(BOB));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly("Wanderguard Sentry");
    }
}
