package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.dividing;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.to;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;
import be.imgn.mtg.engine.testing.TestGame;

/** Spells that counter or change other spells. */
class SpellsCounterTest {
    @CardTest(table = """
            Flash Counter | {U}{U}       | Shock         | {R}    | Grizzly Bears | {G}{G}
            Flash Counter | {U}{U}       | Shock         | {R}    | Sizzle        | {R}{R}{R}
            Remove Soul   | {U}{U}       | Grizzly Bears | {G}{G} | Shock         | {R}
            Remove Soul   | {U}{U}       | Phyrexian Hulk | {R}{R}{R}{R}{R}{R} | Howling Mine | {R}{R}
            """)
    @Rule({"115.1", "701.6a"})
    void countersOneKindOfSpell(
            Scenario scenario, String card, String mana, String spell, String cost, String other, String otherCost) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(BOB, p -> p.hand(spell, other).battlefield("4 Forest", "8 Mountain"))
                .startAt(BOB, PRECOMBAT_MAIN);

        castByBob(game, other, otherCost);
        game.pass();
        game.assertIllegal("no legal targets", () -> game.cast(ALICE, card, targeting(other)));
        game.resolve();

        castByBob(game, spell, cost);
        game.pass();
        game.cast(ALICE, card, targeting(spell));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).contains(spell);
        assertThat(game.battlefield(BOB)).doesNotContain(spell);
        assertThat(game.graveyard(ALICE)).containsExactly(card);
        assertThat(game.life(ALICE)).isGreaterThanOrEqualTo(17);
    }

    /** Casts a spell for mana of one color. Shock targets Alice. */
    private static void castByBob(TestGame game, String card, String cost) {
        var lands = "%d %s".formatted(cost.length() / 3, cost.contains("G") ? "Forest" : "Mountain");
        if ("Shock".equals(card)) {
            game.cast(BOB, card, paying(lands), targeting(ALICE));
        } else {
            game.cast(BOB, card, paying(lands));
        }
    }

    @CardTest("Flash Counter")
    @Rule("701.6a")
    void flashCounterStopsTheEffects(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Flash Counter").mana("{U}{U}"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", targeting(ALICE));
        game.pass();
        game.cast(ALICE, "Flash Counter", targeting("Shock"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
    }

    @CardTest("Rewind")
    @Rule({"701.6a", "608.2d"})
    void rewindCountersAndUntapsAnyFourLands(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Rewind").battlefield("4 Island").tapped("Swamp"))
                .player(
                        BOB,
                        p -> p.hand("Grizzly Bears")
                                .battlefield("Forest#one", "Forest#two")
                                .tapped("Spellbook"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears", paying("#one", "#two"));
        game.pass();
        game.cast(ALICE, "Rewind", paying("4 Island"), targeting("Grizzly Bears"));
        game.assertIllegal("cannot choose Spellbook", () -> game.resolve(by(ALICE, choosing("Spellbook"))));
        game.resolve(by(ALICE, choosing("Swamp", "#one")));

        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Swamp")).isUntapped();
        assertThat(game.permanent("Spellbook")).isTapped();
        assertThat(game.permanent("#one")).isUntapped();
        assertThat(game.permanent("#two")).isTapped();
    }

    @CardTest("Rewind")
    @Rule("608.2d")
    void rewindUntapsNoMoreThanFourLands(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Rewind").battlefield("4 Island").tapped("Swamp"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.cast(ALICE, "Rewind", paying("4 Island"), targeting("Grizzly Bears"));
        game.assertIllegal("must choose", () -> game.resolve(choosing("4 Island", "Swamp")));
        game.resolve(choosing("4 Island"));

        assertThat(game.permanent("Island")).isUntapped();
        assertThat(game.permanent("Swamp")).isTapped();
    }

    @CardTest("Rewind")
    @Rule("608.2b")
    void rewindUntapsNothingWithoutItsTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Rewind").battlefield("4 Island"))
                .player(BOB, p -> p.hand("Shock", "Flash Counter").mana("{R}{U}{U}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", targeting(ALICE));
        game.pass();
        game.cast(ALICE, "Rewind", paying("4 Island"), targeting("Shock"));
        game.pass();
        game.cast(BOB, "Flash Counter", targeting("Shock"));
        game.resolveStack();

        assertThat(game.permanent("Island")).isTapped();
        assertThat(game.graveyard(ALICE)).containsExactly("Rewind");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Rewind")
    @Rule({"101.2", "608.2c"})
    void rewindUntapsLandsEvenIfItCountersNothing(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Rewind").battlefield("4 Island"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("Gaea's Herald"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.cast(ALICE, "Rewind", paying("4 Island"), targeting("Grizzly Bears"));
        game.resolve(choosing("4 Island"));

        assertThat(game.permanent("Island")).isUntapped();
        assertThat(game.stack()).containsExactly("Grizzly Bears");
    }

    @CardTest("Mana Leak")
    @Rule("118.12a")
    void manaLeakLetsTheControllerPay(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mana Leak").mana("{U}{U}"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("3 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.cast(ALICE, "Mana Leak", targeting("Grizzly Bears"));
        game.resolve(by(BOB, accepting()), by(BOB, paying("3 Forest")));
        assertThat(game.stack()).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Forest")).isTapped();
        game.resolve();

        assertThat(game.battlefield(BOB)).contains("Grizzly Bears");
    }

    @CardTest("Mana Leak")
    @Rule({"118.12a", "701.6a"})
    void manaLeakCountersIfTheControllerDoesNotPay(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mana Leak").mana("{U}{U}"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("3 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.cast(ALICE, "Mana Leak", targeting("Grizzly Bears"));
        game.resolve(by(BOB, declining()));

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Forest")).isUntapped();
    }

    @CardTest("Deflection")
    @Rule("115.7a")
    void deflectionChangesTheTarget(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Deflection").mana("{U}{U}{U}{U}").battlefield("Spellbook"))
                .player(BOB, p -> p.hand("Shock").mana("{R}").battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", targeting(ALICE));
        game.pass();
        game.cast(ALICE, "Deflection", targeting("Shock"));
        game.assertIllegal("cannot choose Spellbook", () -> game.resolve(by(ALICE, targeting("Spellbook"))));
        game.assertIllegal("cannot choose Alice", () -> game.resolve(by(ALICE, targeting(ALICE))));
        game.resolve(by(ALICE, targeting("Grizzly Bears")));
        assertThat(game.stack()).containsExactly("Shock");
        assertThat(game.onStack("Shock")).isControlledBy(BOB);
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Grizzly Bears", "Shock");
    }

    @CardTest("Deflection")
    @Rule("115.1")
    void deflectionNeedsASpellWithASingleTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Deflection").mana("{U}{U}{U}{U}"))
                .player(
                        BOB,
                        p -> p.hand("Pyrotechnics", "Pyroclasm")
                                .battlefield("Hill Giant")
                                .mana("{R}{R}{R}{R}{R}{R}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Pyroclasm");
        game.pass();
        game.assertIllegal("no legal targets", () -> game.cast(ALICE, "Deflection", targeting("Pyroclasm")));
        game.resolve();
        game.cast(BOB, "Pyrotechnics", targeting("Alice", "Hill Giant"), dividing(to("Alice", 3), to("Hill Giant", 1)));
        game.pass();
        game.assertIllegal("no legal targets", () -> game.cast(ALICE, "Deflection", targeting("Pyrotechnics")));
        assertThat(game.stack()).containsExactly("Pyrotechnics");
    }

    @CardTest("Deflection")
    @Rule("115.7a")
    void deflectionChangesNothingWithoutAnotherLegalTarget(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Deflection").mana("{U}{U}{U}{U}").battlefield("Spellbook"))
                .player(BOB, p -> p.hand("Shatter").mana("{R}{R}").battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shatter", targeting("Spellbook"));
        game.pass();
        game.cast(ALICE, "Deflection", targeting("Shatter"));
        game.resolve();
        assertThat(game.stack()).containsExactly("Shatter");
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Spellbook", "Deflection");
    }

    @CardTest("Deflection")
    @Rule({"115.7a", "115.5", "608.2b"})
    void deflectionCanBecomeTheTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Shock", "Deflection").mana("{R}{U}{U}{U}{U}"))
                .player(BOB, p -> p.hand("Flash Counter").mana("{U}{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting(BOB));
        game.pass();
        game.cast(BOB, "Flash Counter", targeting("Shock"));
        game.pass();
        game.cast(ALICE, "Deflection", targeting("Flash Counter"));
        game.assertIllegal("cannot choose Flash Counter", () -> game.resolve(targeting("Flash Counter")));
        game.resolve(targeting("Deflection"));
        assertThat(game.stack()).containsExactly("Flash Counter", "Shock");
        game.resolveStack();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.graveyard(BOB)).containsExactly("Flash Counter");
    }

    @CardTest("Mana Leak")
    @Rule({"118.3", "118.12a"})
    void manaLeakCountersIfTheControllerCannotPay(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mana Leak").mana("{U}{U}"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("2 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.cast(ALICE, "Mana Leak", targeting("Grizzly Bears"));
        game.assertIllegal("cannot pay", () -> game.resolve(by(BOB, accepting()), by(BOB, paying("2 Forest"))));
        assertThat(game.stack()).containsExactly("Mana Leak", "Grizzly Bears");
        game.resolve(by(BOB, declining()));

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Forest", "Forest");
    }

    @CardTest("Deflection")
    @Rule({"115.7a", "109.5"})
    void deflectionLeavesTheControllerOfTheSpell(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Deflection").mana("{U}{U}{U}{U}"))
                .player(BOB, p -> p.hand("Soul Feast").mana("{B}{B}{B}{B}{B}"))
                .player(CAROL)
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Soul Feast", targeting(ALICE));
        game.pass();
        game.pass();
        game.cast(ALICE, "Deflection", targeting("Soul Feast"));
        game.resolve(by(ALICE, targeting(CAROL)));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(CAROL)).isEqualTo(16);
        assertThat(game.life(BOB)).isEqualTo(24);
    }

    @CardTest("Deflection")
    @Rule({"115.7a", "601.2d"})
    void deflectionChangesAnIllegalTargetOfADividedSpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Deflection", "Unsummon")
                                .mana("{U}{U}{U}{U}{U}")
                                .battlefield("Hill Giant"))
                .player(BOB, p -> p.hand("Pyrotechnics").mana("{R}{R}{R}{R}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Pyrotechnics", targeting("Hill Giant"));
        game.pass();
        game.cast(ALICE, "Unsummon", targeting("Hill Giant"));
        game.resolve();
        game.pass();
        game.cast(ALICE, "Deflection", targeting("Pyrotechnics"));
        game.resolve(by(ALICE, targeting(BOB)));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }
}
