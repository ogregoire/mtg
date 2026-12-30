package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.finding;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.spending;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;
import java.util.ArrayList;
import java.util.List;

/** Spells that draw, discard, find or return cards. */
class SpellsCardsTest {
    private static final String[] LIBRARY = {
        "Island",
        "Swamp",
        "Shock",
        "Forest",
        "Boomerang",
        "Mountain",
        "Hill Giant",
        "Coastal Tower",
        "Concentrate",
        "Plains"
    };

    @CardTest(table = """
            Concentrate     | {U}{U}{U}{U} | 3 | 0
            Ambition's Cost | {B}{B}{B}{B} | 3 | 3
            """)
    @Rule({"121.2", "119.3"})
    void drawsThreeCards(Scenario scenario, String card, String mana, int drawn, int life) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana).library(LIBRARY))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Island", "Swamp", "Shock");
        assertThat(game.library(ALICE)).hasSize(LIBRARY.length - drawn);
        assertThat(game.life(ALICE)).isEqualTo(20 - life);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.hand(BOB)).isEmpty();
    }

    @CardTest("Inspiration")
    @Rule("121.2")
    void inspirationMakesAnyPlayerDraw(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Inspiration").mana("{U}{U}{U}{U}"))
                .player(BOB, p -> p.library(LIBRARY).battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Hill Giant", () -> game.cast(ALICE, "Inspiration", targeting("Hill Giant")));
        game.cast(ALICE, "Inspiration", targeting(BOB));
        game.resolve();

        assertThat(game.hand(BOB)).containsExactly("Island", "Swamp");
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Catalog")
    @Rule({"608.2c", "701.9b"})
    void catalogDrawsBeforeDiscarding(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Catalog", "Grizzly Bears")
                                .mana("{U}{U}{U}")
                                .library(LIBRARY))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Catalog");
        game.resolve(discarding("Swamp"));

        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears", "Island");
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Swamp", "Catalog");
    }

    @CardTest("Collective Unconscious")
    @Rule("608.2h")
    void collectiveUnconsciousCountsYourCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Collective Unconscious")
                                .mana("{G}{G}{G}{G}{G}{G}")
                                .library(LIBRARY)
                                .battlefield("Grizzly Bears", "Hill Giant", "Phyrexian Hulk", "Forest", "Spellbook"))
                .player(
                        BOB,
                        p -> p.battlefield("Craw Wurm", "Hill Giant")
                                .hand("Shock")
                                .mana("{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Collective Unconscious");
        game.pass();
        game.cast(BOB, "Shock", targeting("Grizzly Bears"));
        game.resolveStack();

        assertThat(game.hand(ALICE)).containsExactly("Island", "Swamp");
        assertThat(game.hand(BOB)).isEmpty();
    }

    @CardTest("Mind Rot")
    @Rule("701.9b")
    void mindRotLetsTheTargetChoose(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mind Rot", "Swamp").mana("{B}{B}{B}"))
                .player(BOB, p -> p.hand("Island", "Hill Giant", "Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mind Rot", targeting(BOB));
        game.resolve(by(BOB, discarding("Island", "Shock")), by(BOB, ordering("1", "2")));

        assertThat(game.hand(BOB)).containsExactly("Hill Giant");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Island", "Shock");
        assertThat(game.hand(ALICE)).containsExactly("Swamp");
    }

    @CardTest("Mind Rot")
    @Rule("609.3")
    void mindRotDiscardsAsManyAsPossible(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mind Rot").mana("{B}{B}{B}"))
                .player(BOB, p -> p.hand("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mind Rot", targeting(BOB));
        game.resolve();

        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
    }

    @CardTest("Mind Sludge")
    @Rule({"608.2h", "109.5"})
    void mindSludgeCountsYourSwamps(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Mind Sludge", "Island")
                                .mana("{B}{B}{B}{B}{B}")
                                .battlefield("2 Swamp", "Forest"))
                .player(BOB, p -> p.hand("Island", "Hill Giant", "Shock").battlefield("3 Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mind Sludge", targeting(BOB));
        game.resolve(by(BOB, discarding("Hill Giant", "Shock")), by(BOB, ordering("1", "2")));

        assertThat(game.hand(BOB)).containsExactly("Island");
        assertThat(game.hand(ALICE)).containsExactly("Island");
    }

    @CardTest("Persecute")
    @Rule({"608.2d", "701.20a", "105.2"})
    void persecuteDiscardsAllCardsOfTheColor(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Persecute", "Hill Giant").mana("{B}{B}{B}{B}"))
                .player(
                        BOB,
                        p -> p.hand("Raging Goblin", "Nori, Teller of Tales", "Shock", "Mountain", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Persecute", targeting(BOB));
        game.resolve(by(ALICE, choosing("red")), by(BOB, ordering("1", "2", "3")));

        assertThat(game.hand(BOB)).containsExactly("Mountain", "Grizzly Bears");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Raging Goblin", "Nori, Teller of Tales", "Shock");
        assertThat(game.events()).contains("Mountain is revealed", "Grizzly Bears is revealed", "Shock is revealed");
        assertThat(game.hand(ALICE)).containsExactly("Hill Giant");
    }

    @CardTest(table = """
            Balance of Power | 1 | 4 | 3
            Balance of Power | 0 | 1 | 1
            Balance of Power | 2 | 2 | 0
            Balance of Power | 3 | 1 | 0
            """)
    @Rule("608.2h")
    void balanceOfPowerDrawsTheDifference(Scenario scenario, String card, int yours, int theirs, int drawn) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card).hand("%d Forest".formatted(yours)).mana("{U}{U}{U}{U}{U}"))
                .player(BOB, p -> p.hand("%d Forest".formatted(theirs)))
                .player(CAROL, p -> p.hand("7 Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Alice", () -> game.cast(ALICE, card, targeting(ALICE)));
        game.cast(ALICE, card, targeting(BOB));
        game.resolve();

        assertThat(game.hand(ALICE)).hasSize(yours + drawn);
        assertThat(game.hand(BOB)).hasSize(theirs);
    }

    @CardTest("Balance of Power")
    @Rule("608.2h")
    void balanceOfPowerCountsWhenItResolves(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Balance of Power").mana("{U}{U}{U}{U}{U}"))
                .player(BOB, p -> p.hand("Shock", "2 Forest").mana("{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Balance of Power", targeting(BOB));
        game.pass();
        game.cast(BOB, "Shock", targeting(ALICE));
        game.resolveStack();

        assertThat(game.hand(ALICE)).hasSize(2);
    }

    @CardTest("Coercion")
    @Rule({"701.20a", "701.9b"})
    void coercionLetsYouChooseTheCard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Coercion", "Swamp").mana("{B}{B}{B}"))
                .player(BOB, p -> p.hand("Island", "Hill Giant", "Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Alice", () -> game.cast(ALICE, "Coercion", targeting(ALICE)));
        game.cast(ALICE, "Coercion", targeting(BOB));
        game.resolve(by(ALICE, choosing("Island")));

        assertThat(game.hand(BOB)).containsExactly("Hill Giant", "Shock");
        assertThat(game.graveyard(BOB)).containsExactly("Island");
        assertThat(game.events())
                .contains("Island is revealed", "Hill Giant is revealed", "Shock is revealed", "Island is discarded");
        assertThat(game.canSee(ALICE, BOB, "Hill Giant")).isFalse();
        assertThat(game.hand(ALICE)).containsExactly("Swamp");
    }

    @CardTest("Coercion")
    @Rule("609.3")
    void coercionDoesNothingToAnEmptyHand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Coercion").mana("{B}{B}{B}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Coercion", targeting(BOB));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Coercion");
        assertThat(game.graveyard(BOB)).isEmpty();
    }

    /** Checks that a library lost some cards and was shuffled. Chance would leave its order about never. */
    private static void assertShuffled(List<String> library, List<String> before, String... gone) {
        var left = new ArrayList<>(before);
        List.of(gone).forEach(left::remove);
        assertThat(library).containsExactlyInAnyOrderElementsOf(left).isNotEqualTo(left);
    }

    @CardTest("Diabolic Tutor")
    @Rule({"701.23a", "701.23d", "701.23e", "701.24a"})
    void diabolicTutorFindsAnyCardInSecret(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Diabolic Tutor").mana("{B}{B}{B}{B}").library(LIBRARY))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Diabolic Tutor");
        game.assertIllegal("must choose from 1 to 1", () -> game.resolve(finding()));
        game.resolve(finding("Coastal Tower"));

        assertThat(game.hand(ALICE)).containsExactly("Coastal Tower");
        assertThat(game.canSee(BOB, ALICE, "Coastal Tower")).isFalse();
        assertThat(game.events()).doesNotContain("Coastal Tower is revealed");
        assertShuffled(game.library(ALICE), List.of(LIBRARY), "Coastal Tower");
    }

    @CardTest("Merchant Scroll")
    @Rule({"701.23a", "701.20a", "701.24a"})
    void merchantScrollFindsABlueInstant(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Merchant Scroll").mana("{U}{U}").library(LIBRARY))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Merchant Scroll");
        game.assertIllegal("cannot choose Shock", () -> game.resolve(finding("Shock")));
        game.assertIllegal("cannot choose Concentrate", () -> game.resolve(finding("Concentrate")));
        game.resolve(finding("Boomerang"));

        assertThat(game.hand(ALICE)).containsExactly("Boomerang");
        assertThat(game.events()).contains("Boomerang is revealed");
        assertShuffled(game.library(ALICE), List.of(LIBRARY), "Boomerang");
    }

    @CardTest(table = """
            Merchant Scroll | {U}{U}
            Rampant Growth  | {G}{G}
            """)
    @Rule({"701.23b", "701.24a"})
    void mayFindNothing(Scenario scenario, String card, String mana) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana).library(LIBRARY))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve(finding());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.battlefield(ALICE)).isEmpty();
        assertShuffled(game.library(ALICE), List.of(LIBRARY));
    }

    @CardTest("Rampant Growth")
    @Rule({"701.23a", "701.24a", "305.4"})
    void rampantGrowthPutsABasicLandOntoTheBattlefieldTapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Rampant Growth", "Swamp").mana("{G}{G}").library(LIBRARY))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Rampant Growth");
        game.assertIllegal("cannot choose Coastal Tower", () -> game.resolve(finding("Coastal Tower")));
        game.assertIllegal("cannot choose Hill Giant", () -> game.resolve(finding("Hill Giant")));
        game.resolve(finding("Mountain"));

        assertThat(game.permanent("Mountain")).isTapped().isControlledBy(ALICE);
        assertShuffled(game.library(ALICE), List.of(LIBRARY), "Mountain");
        game.play(ALICE, "Swamp");
        assertThat(game.battlefield(ALICE)).containsExactly("Mountain", "Swamp");
    }

    @CardTest("Index")
    @Rule("608.2d")
    void indexOrdersTheTopFiveCards(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Index").mana("{U}").library(LIBRARY))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Index");
        game.resolve(ordering("Forest", "Boomerang", "Island", "Shock", "Swamp"));

        assertThat(game.library(ALICE))
                .containsExactly(
                        "Forest",
                        "Boomerang",
                        "Island",
                        "Shock",
                        "Swamp",
                        "Mountain",
                        "Hill Giant",
                        "Coastal Tower",
                        "Concentrate",
                        "Plains");
        assertThat(game.events()).contains("Alice looks at Boomerang").doesNotContain("Alice looks at Mountain");
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Index")
    @Rule("609.3")
    void indexLooksAtAsManyCardsAsThereAre(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Index").mana("{U}").library("Forest", "Island"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Index");
        game.resolve(ordering("Island", "Forest"));

        assertThat(game.library(ALICE)).containsExactly("Island", "Forest");
    }

    @CardTest("Bribery")
    @Rule({"701.23a", "110.2", "400.3"})
    void briberyTakesACreatureFromAnOpponent(Scenario scenario) {
        var library = List.of(
                "Island",
                "Angel of Mercy",
                "Shock",
                "Forest",
                "Hill Giant",
                "Mountain",
                "Swamp",
                "Boomerang",
                "Plains");
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Bribery", "Shock")
                                .mana("{U}{U}{U}{U}{U}{R}")
                                .library("Craw Wurm"))
                .player(
                        BOB,
                        p -> p.library(library.toArray(String[]::new))
                                .hand("Lightning Blast")
                                .battlefield("4 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Alice", () -> game.cast(ALICE, "Bribery", targeting(ALICE)));
        game.cast(ALICE, "Bribery", targeting(BOB), spending("{U}{U}{U}{U}{U}"));
        game.assertIllegal("cannot choose Shock", () -> game.resolve(by(ALICE, finding("Shock"))));
        game.resolve(by(ALICE, finding("Angel of Mercy")));
        assertThat(game.permanent("Angel of Mercy")).isControlledBy(ALICE).isUntapped();
        assertThat(game.library(ALICE)).containsExactly("Craw Wurm");
        assertShuffled(game.library(BOB), library, "Angel of Mercy");
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(23);

        game.pass();
        game.cast(BOB, "Lightning Blast", paying("4 Mountain"), targeting("Angel of Mercy"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Angel of Mercy", "Lightning Blast");
    }

    @CardTest("Bribery")
    @Rule("701.23b")
    void briberyMayFindNothing(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Bribery").mana("{U}{U}{U}{U}{U}"))
                .player(BOB, p -> p.library(LIBRARY))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Bribery", targeting(BOB));
        game.resolve(finding());

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertShuffled(game.library(BOB), List.of(LIBRARY));
    }

    @CardTest(table = """
            Revive     | {G}{G} | Giant Growth  | Shock        | Forest
            Revive     | {G}{G} | Grizzly Bears | Hill Giant   | Forest
            Raise Dead | {B}    | Grizzly Bears | Giant Growth | Forest
            Raise Dead | {B}    | Hill Giant    | Shock        | Forest
            """)
    @Rule({"115.1", "400.3"})
    void returnsACardToYourHand(
            Scenario scenario, String card, String mana, String target, String illegal, String alsoIllegal) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card)
                                .mana(mana)
                                .graveyard("Giant Growth", "Shock", "Grizzly Bears", "Hill Giant", "Forest"))
                .player(BOB, p -> p.graveyard("Trained Armodon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        for (var other : List.of(illegal, alsoIllegal, "Trained Armodon")) {
            game.assertIllegal("cannot choose " + other, () -> game.cast(ALICE, card, targeting(other)));
        }
        game.cast(ALICE, card, targeting(target));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly(target);
        assertThat(game.graveyard(ALICE)).hasSize(5).contains(card).doesNotContain(target);
    }

    @CardTest("Zombify")
    @Rule({"110.2", "603.2"})
    void zombifyReturnsACreatureToTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Zombify")
                                .mana("{B}{B}{B}{B}")
                                .graveyard("Angel of Mercy", "Spellbook", "Hill Giant"))
                .player(BOB, p -> p.graveyard("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Spellbook", () -> game.cast(ALICE, "Zombify", targeting("Spellbook")));
        game.assertIllegal("cannot choose Craw Wurm", () -> game.cast(ALICE, "Zombify", targeting("Craw Wurm")));
        game.cast(ALICE, "Zombify", targeting("Angel of Mercy"));
        game.resolve();
        assertThat(game.permanent("Angel of Mercy"))
                .isControlledBy(ALICE)
                .isUntapped()
                .hasPowerToughness(3, 3);
        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook", "Hill Giant", "Zombify");
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(23);
    }
}
