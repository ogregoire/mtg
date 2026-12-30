package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.producing;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.x;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;
import java.util.List;

/** Spells that gain life or change creatures. */
class SpellsCreaturesTest {
    @CardTest("Sacred Nectar")
    @Rule("119.3")
    void sacredNectarGainsLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sacred Nectar").mana("{W}{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Sacred Nectar");
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(24);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Stream of Life")
    @Rule({"107.3a", "119.3"})
    void streamOfLifeGainsXForItsTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Stream of Life").mana("{G}{G}{G}{G}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Hill Giant", () -> game.cast(ALICE, "Stream of Life", x(3), targeting("Hill Giant")));
        game.cast(ALICE, "Stream of Life", x(3), targeting(BOB));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(23);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Peach Garden Oath")
    @Rule("608.2h")
    void peachGardenOathCountsYourCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Peach Garden Oath")
                                .mana("{W}")
                                .battlefield("Grizzly Bears", "Hill Giant", "Phyrexian Hulk", "Forest"))
                .player(BOB, p -> p.battlefield("Craw Wurm").hand("Shock").mana("{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Peach Garden Oath");
        game.pass();
        game.cast(BOB, "Shock", targeting("Grizzly Bears"));
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(24);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Soul Feast")
    @Rule("119.3")
    void soulFeastDrainsAPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Soul Feast").mana("{B}{B}{B}{B}{B}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Hill Giant", () -> game.cast(ALICE, "Soul Feast", targeting("Hill Giant")));
        game.cast(ALICE, "Soul Feast", targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.life(ALICE)).isEqualTo(24);
        assertThat(game.life(CAROL)).isEqualTo(20);
        assertThat(game.events()).contains("Bob loses 4 life", "Alice gains 4 life");
    }

    @CardTest("Blessed Reversal")
    @Rule("608.2h")
    void blessedReversalCountsTheCreaturesAttackingYou(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Blessed Reversal").battlefield("2 Plains", "Craw Wurm"))
                .player(
                        BOB,
                        p -> p.hand("Unsummon")
                                .battlefield("Island", "Hill Giant", "Grizzly Bears", "Savannah Lions", "Raging Goblin")
                                .battlefield("Scathe Zombies"))
                .player(CAROL)
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(
                DECLARE_ATTACKERS,
                attacking(ALICE, "Hill Giant", "Grizzly Bears", "Savannah Lions"),
                attacking(CAROL, "Raging Goblin"));
        game.pass();
        game.pass();
        game.cast(ALICE, "Blessed Reversal", paying("2 Plains"));
        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Savannah Lions"));
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(26);
        assertThat(game.life(CAROL)).isEqualTo(20);
    }

    @CardTest("Nausea")
    @Rule({"611.2c", "704.5f", "514.2"})
    void nauseaWeakensAllCreaturesThisTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Nausea", "Raging Goblin")
                                .mana("{B}{B}")
                                .battlefield("Eager Cadet", "Hill Giant", "Mountain"))
                .player(
                        BOB,
                        p -> p.battlefield("Drudge Skeletons", "Grizzly Bears").mana("{B}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.activate(BOB, "Drudge Skeletons");
        game.resolve();
        game.cast(ALICE, "Nausea");
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Nausea", "Eager Cadet");
        assertThat(game.graveyard(BOB)).containsExactly("Drudge Skeletons");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(1, 1);

        game.cast(ALICE, "Raging Goblin", paying("Mountain"));
        game.resolve();
        assertThat(game.permanent("Raging Goblin")).hasPowerToughness(1, 1);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Enrage")
    @Rule({"107.3a", "514.2"})
    void enrageAddsXPower(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Enrage").mana("{R}{R}{R}{R}").battlefield("Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Bob", () -> game.cast(ALICE, "Enrage", x(3), targeting(BOB)));
        game.cast(ALICE, "Enrage", x(3), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(5, 2);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest(table = """
            Might of Oaks    | {G}{G}{G}{G} | 7
            Monstrous Growth | {G}{G}       | 4
            """)
    @Rule({"613.4c", "514.2"})
    void growsACreatureUntilEndOfTurn(Scenario scenario, String card, String mana, int bonus) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana).battlefield("Grizzly Bears", "Forest"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Forest", () -> game.cast(ALICE, card, targeting("Forest")));
        game.cast(ALICE, card, targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2 + bonus, 2 + bonus);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Solidarity")
    @Rule({"611.2c", "514.2"})
    void solidarityToughensYourCreaturesThisTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Solidarity", "Raging Goblin")
                                .mana("{W}{W}{W}{W}")
                                .battlefield("Mountain", "Grizzly Bears", "Hill Giant"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Solidarity");
        game.resolve();
        game.cast(ALICE, "Raging Goblin", paying("Mountain"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 7);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 8);
        assertThat(game.permanent("Craw Wurm")).hasPowerToughness(6, 4);
        assertThat(game.permanent("Raging Goblin")).hasPowerToughness(1, 1);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Panic Attack")
    @Rule({"509.1b", "514.2"})
    void panicAttackStopsUpToThreeBlockers(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Panic Attack").mana("{R}{R}{R}").battlefield("Craw Wurm"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears", "Scathe Zombies", "Savannah Lions"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "must choose",
                () -> game.cast(
                        ALICE,
                        "Panic Attack",
                        targeting("Hill Giant", "Grizzly Bears", "Scathe Zombies", "Savannah Lions")));
        game.cast(ALICE, "Panic Attack", targeting("Hill Giant", "Grizzly Bears", "Scathe Zombies"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        for (var frightened : List.of("Hill Giant", "Grizzly Bears", "Scathe Zombies")) {
            game.assertIllegal(
                    "Bob cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking(frightened, "Craw Wurm")));
        }
        game.advanceTo(DECLARE_BLOCKERS, blocking("Savannah Lions", "Craw Wurm"));
        assertThat(game.permanent("Savannah Lions")).isBlocking();

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Craw Wurm"));
        assertThat(game.permanent("Hill Giant")).isBlocking();
    }

    @CardTest("Panic Attack")
    @Rule("115.6")
    void panicAttackMayTargetFewerCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("2 Panic Attack").mana("{R}{R}{R}{R}{R}{R}").battlefield("Craw Wurm"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears", "Scathe Zombies"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Panic Attack", targeting());
        game.resolve();
        game.cast(ALICE, "Panic Attack", targeting("Hill Giant"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.assertIllegal(
                "Bob cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Craw Wurm")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Craw Wurm"));

        assertThat(game.permanent("Grizzly Bears")).isBlocking();
    }

    @CardTest("Natural Affinity")
    @Rule({"205.1b", "611.2c", "514.2"})
    void naturalAffinityMakesLandsCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Natural Affinity", "Swamp")
                                .mana("{G}{G}{G}")
                                .battlefield("Forest", "Spellbook"))
                .player(BOB, p -> p.battlefield("Island", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Natural Affinity");
        game.resolve();
        game.play(ALICE, "Swamp");

        assertThat(game.permanent("Forest"))
                .hasPowerToughness(2, 2)
                .hasExactTypes("basic", "land", "forest", "creature");
        assertThat(game.permanent("Island"))
                .hasPowerToughness(2, 2)
                .hasExactTypes("basic", "land", "island", "creature")
                .hasExactColors();
        assertThat(game.permanent("Swamp")).hasExactTypes("basic", "land", "swamp");
        assertThat(game.permanent("Spellbook")).hasExactTypes("artifact", "book");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Forest"));
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.permanent("Forest")).hasExactTypes("basic", "land", "forest");
    }

    @CardTest("Natural Affinity")
    @Rule("302.6")
    void naturalAffinityMakesNewLandsSummoningSick(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Natural Affinity", "Mountain", "Shock")
                                .mana("{G}{G}{G}")
                                .battlefield("Shivan Oasis"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Mountain");
        game.cast(ALICE, "Natural Affinity");
        game.resolve();

        game.assertIllegal(
                "cannot choose Mountain", () -> game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB)));
        game.cast(ALICE, "Shock", paying("Shivan Oasis"), producing("red"), targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);
    }
}
