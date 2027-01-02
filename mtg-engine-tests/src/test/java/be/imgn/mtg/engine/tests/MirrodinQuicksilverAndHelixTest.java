package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** Quicksilver Elemental, Quicksilver Fountain and Spellweaver Helix. */
class MirrodinQuicksilverAndHelixTest {
    private static final String CANNOT_PAY = "cannot pay";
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

    // ---------------------------------------------------------------- Spellweaver Helix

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
}
