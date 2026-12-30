package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;
import be.imgn.mtg.engine.testing.TestGame;

/** Spells that destroy permanents. */
class SpellsDestroyTest {
    private static final String TROLL = "Horned Troll";

    private static TestGame againstEverything(Scenario scenario, String card, String mana) {
        return scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(
                        BOB,
                        p -> p.battlefield(
                                "Grizzly Bears",
                                "Hill Giant",
                                "Savannah Lions",
                                "Scathe Zombies",
                                "Wind Drake",
                                "Spellbook",
                                "Treasure Trove",
                                "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);
    }

    @CardTest(table = """
            Stone Rain     | {R}{R}{R}       | Forest         | Spellbook      | Grizzly Bears
            Shatter        | {R}{R}          | Spellbook      | Treasure Trove | Forest
            Demystify      | {W}             | Treasure Trove | Spellbook      | Grizzly Bears
            Demolish       | {R}{R}{R}{R}    | Spellbook      | Treasure Trove | Grizzly Bears
            Demolish       | {R}{R}{R}{R}    | Forest         | Hill Giant     | Bob
            Naturalize     | {G}{G}          | Spellbook      | Forest         | Grizzly Bears
            Naturalize     | {G}{G}          | Treasure Trove | Hill Giant     | Bob
            Creeping Mold  | {G}{G}{G}{G}    | Spellbook      | Grizzly Bears  | Bob
            Creeping Mold  | {G}{G}{G}{G}    | Treasure Trove | Hill Giant     | Bob
            Creeping Mold  | {G}{G}{G}{G}    | Forest         | Wind Drake     | Bob
            Wing Snare     | {G}{G}{G}       | Wind Drake     | Grizzly Bears  | Spellbook
            Dark Banishing | {B}{B}{B}       | Hill Giant     | Scathe Zombies | Spellbook
            Sever Soul     | {B}{B}{B}{B}{B} | Hill Giant     | Scathe Zombies | Forest
            Execute        | {B}{B}{B}       | Savannah Lions | Grizzly Bears  | Hill Giant
            Slay           | {B}{B}{B}       | Grizzly Bears  | Savannah Lions | Forest
            """)
    @Rule({"115.1", "701.8a"})
    void destroysOnlyItsTarget(
            Scenario scenario, String card, String mana, String target, String illegal, String alsoIllegal) {
        var game = againstEverything(scenario, card, mana);

        game.assertIllegal("cannot choose " + illegal, () -> game.cast(ALICE, card, targeting(illegal)));
        game.assertIllegal("cannot choose " + alsoIllegal, () -> game.cast(ALICE, card, targeting(alsoIllegal)));
        game.cast(ALICE, card, targeting(target));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly(target);
        assertThat(game.battlefield(BOB)).hasSize(7).doesNotContain(target);
        assertThat(game.graveyard(ALICE)).containsExactly(card);
        assertThat(game.events()).contains(target + " is destroyed");
    }

    @CardTest("Vengeance")
    @Rule("701.8a")
    void vengeanceDestroysOnlyATappedCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Vengeance").mana("{W}{W}{W}{W}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant").tapped("Craw Wurm", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Grizzly Bears", () -> game.cast(ALICE, "Vengeance", targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose Forest", () -> game.cast(ALICE, "Vengeance", targeting("Forest")));
        game.cast(ALICE, "Vengeance", targeting("Craw Wurm"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(BOB)).containsExactlyInAnyOrder("Grizzly Bears", "Hill Giant", "Forest");
    }

    @CardTest("Vengeance")
    @Rule("608.2b")
    void vengeanceDoesNothingIfTheCreatureBecomesUntapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Vengeance").mana("{W}{W}{W}{W}"))
                .player(BOB, p -> p.hand("Twiddle").mana("{U}").tapped("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Vengeance", targeting("Craw Wurm"));
        game.pass();
        game.cast(BOB, "Twiddle", targeting("Craw Wurm"));
        game.resolve(accepting());
        assertThat(game.permanent("Craw Wurm")).isUntapped();
        game.resolve();

        assertThat(game.battlefield(BOB)).containsExactly("Craw Wurm");
        assertThat(game.graveyard(ALICE)).containsExactly("Vengeance");
    }

    @CardTest(table = """
            Shatter    | {R}{R}       | Phyrexian Hulk
            Naturalize | {G}{G}       | Phyrexian Hulk
            Demolish   | {R}{R}{R}{R} | Phyrexian Hulk
            Wing Snare | {G}{G}{G}    | Wind Drake
            """)
    @Rule({"701.8c", "701.19a"})
    void letsItsTargetRegenerate(Scenario scenario, String card, String mana, String target) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(
                        BOB,
                        p -> p.battlefield(target)
                                .attached("Regeneration", target)
                                .mana("{G}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.activate(BOB, "Regeneration");
        game.resolve();
        game.cast(ALICE, card, targeting(target));
        game.resolve();

        assertThat(game.permanent(target)).isTapped();
        assertThat(game.graveyard(BOB)).isEmpty();
    }

    @CardTest(table = """
            Dark Banishing | {B}{B}{B}       | Hill Giant
            Sever Soul     | {B}{B}{B}{B}{B} | Hill Giant
            Slay           | {B}{B}{B}       | Grizzly Bears
            Execute        | {B}{B}{B}       | Savannah Lions
            """)
    @Rule("701.19c")
    void doesNotLetItsTargetRegenerate(Scenario scenario, String card, String mana, String target) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(
                        BOB,
                        p -> p.battlefield(target)
                                .attached("Regeneration", target)
                                .mana("{G}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.activate(BOB, "Regeneration");
        game.resolve();
        game.cast(ALICE, card, targeting(target));
        game.resolve();

        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder(target, "Regeneration");
    }

    @CardTest(table = """
            Execute | Savannah Lions
            Slay    | Grizzly Bears
            """)
    @Rule("608.2c")
    void drawsACard(Scenario scenario, String card, String target) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana("{B}{B}{B}").library("Island", "Swamp"))
                .player(BOB, p -> p.battlefield(target))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card, targeting(target));
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Island");
        assertThat(game.hand(BOB)).isEmpty();
    }

    @CardTest(table = """
            Execute    | {B}{B}{B}       | Savannah Lions
            Slay       | {B}{B}{B}       | Grizzly Bears
            Sever Soul | {B}{B}{B}{B}{B} | Hill Giant
            """)
    @Rule("608.2b")
    void doesNothingWithoutItsTarget(Scenario scenario, String card, String mana, String target) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(BOB, p -> p.hand("Unsummon").mana("{U}").battlefield(target))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card, targeting(target));
        game.pass();
        game.cast(BOB, "Unsummon", targeting(target));
        game.resolveStack();

        assertThat(game.hand(BOB)).containsExactly(target);
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).containsExactly(card);
    }

    @CardTest("Sever Soul")
    @Rule("608.2h")
    void severSoulGainsTheLastToughness(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sever Soul").mana("{B}{B}{B}{B}{B}"))
                .player(BOB, p -> p.battlefield("Craw Wurm").attached("Holy Strength", "Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Sever Soul", targeting("Craw Wurm"));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(26);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Chastise")
    @Rule("608.2h")
    void chastiseDestroysAnAttackerAndGainsItsPower(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Chastise").battlefield("4 Plains"))
                .player(
                        BOB,
                        p -> p.battlefield("Hill Giant", "Grizzly Bears").attached("Unholy Strength", "Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);
        game.pass();
        game.assertIllegal(
                "no legal targets", () -> game.cast(ALICE, "Chastise", paying("4 Plains"), targeting("Grizzly Bears")));

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.pass();
        game.assertIllegal(
                "cannot choose Grizzly Bears",
                () -> game.cast(ALICE, "Chastise", paying("4 Plains"), targeting("Grizzly Bears")));
        game.cast(ALICE, "Chastise", paying("4 Plains"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Hill Giant", "Unholy Strength");
        assertThat(game.life(ALICE)).isEqualTo(25);
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(25);
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest("Chastise")
    @Rule("608.2b")
    void chastiseGainsNothingWithoutItsTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Chastise").battlefield("4 Plains"))
                .player(BOB, p -> p.hand("Unsummon").battlefield("Island", "Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.pass();
        game.cast(ALICE, "Chastise", paying("4 Plains"), targeting("Hill Giant"));
        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Hill Giant"));
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.hand(BOB)).containsExactly("Hill Giant");
    }

    @CardTest(table = """
            Flashfires | Plains | Island
            Boil       | Island | Plains
            """)
    @Rule("701.8a")
    void destroysAllLandsOfOneType(Scenario scenario, String card, String destroyed, String other) {
        var game = scenario.player(
                        ALICE, p -> p.hand(card).mana("{R}{R}{R}{R}").battlefield(destroyed, other, "Grizzly Bears"))
                .player(BOB, p -> p.battlefield(destroyed, other).tapped(destroyed))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve(by(BOB, ordering("1", "2")));

        assertThat(game.battlefield(ALICE)).containsExactly(other, "Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly(other);
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder(destroyed, card);
        assertThat(game.graveyard(BOB)).containsExactly(destroyed, destroyed);
    }

    @CardTest("Wrath of God")
    @Rule({"701.8a", "701.19c"})
    void wrathOfGodDestroysAllCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Wrath of God")
                                .mana("{W}{W}{W}{W}")
                                .battlefield("Savannah Lions", "Spellbook", "Plains"))
                .player(
                        BOB,
                        p -> p.battlefield(TROLL, "Phyrexian Hulk", "Treasure Trove")
                                .mana("{G}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.activate(BOB, TROLL);
        game.resolve();
        game.cast(ALICE, "Wrath of God");
        game.resolve(by(BOB, ordering("1", "2")));

        assertThat(game.battlefield(ALICE)).containsExactly("Spellbook", "Plains");
        assertThat(game.battlefield(BOB)).containsExactly("Treasure Trove");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder(TROLL, "Phyrexian Hulk");
    }

    @CardTest("Plague Wind")
    @Rule({"109.5", "701.19c"})
    void plagueWindSparesYourCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Plague Wind")
                                .mana("{B}{B}{B}{B}{B}{B}{B}{B}{B}")
                                .battlefield("Scathe Zombies"))
                .player(BOB, p -> p.battlefield(TROLL, "Forest").mana("{G}"))
                .player(CAROL, p -> p.battlefield("Grizzly Bears", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.activate(BOB, TROLL);
        game.resolve();
        game.cast(ALICE, "Plague Wind");
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Scathe Zombies");
        assertThat(game.battlefield(BOB)).containsExactly("Forest");
        assertThat(game.battlefield(CAROL)).containsExactly("Spellbook");
    }

    @CardTest("Obliterate")
    @Rule({"701.8a", "701.19c"})
    void obliterateDestroysArtifactsCreaturesAndLands(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Obliterate")
                                .mana("{R}{R}{R}{R}{R}{R}{R}{R}")
                                .battlefield("Hill Giant", "Mountain", "Spellbook", "Treasure Trove"))
                .player(BOB, p -> p.battlefield(TROLL, "Forest", "Telepathy").mana("{G}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.activate(BOB, TROLL);
        game.resolve();
        game.cast(ALICE, "Obliterate");
        game.resolve(by(ALICE, ordering("1", "2", "3")), by(BOB, ordering("1", "2")));

        assertThat(game.battlefield(ALICE)).containsExactly("Treasure Trove");
        assertThat(game.battlefield(BOB)).containsExactly("Telepathy");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder(TROLL, "Forest");
    }

    @CardTest("Obliterate")
    @Rule("101.2")
    void obliterateCannotBeCountered(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Obliterate").mana("{R}{R}{R}{R}{R}{R}{R}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Daring Apprentice"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Obliterate");
        game.pass();
        game.activate(BOB, "Daring Apprentice", targeting("Obliterate"));
        game.resolve();
        assertThat(game.stack()).containsExactly("Obliterate");
        game.resolve();

        assertThat(game.battlefield(BOB)).isEmpty();
    }

    @CardTest("Chastise")
    @Rule({"701.19a", "506.4", "608.2c"})
    void chastiseGainsLifeEvenIfTheCreatureRegenerates(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Chastise").battlefield("4 Plains"))
                .player(BOB, p -> p.battlefield("Forest", TROLL))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(TROLL));
        game.activate(BOB, TROLL, paying("Forest"));
        game.resolve();
        game.pass();
        game.cast(ALICE, "Chastise", paying("4 Plains"), targeting(TROLL));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(22);
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.battlefield(BOB)).containsExactly("Forest", TROLL);
        assertThat(game.life(ALICE)).isEqualTo(22);
    }
}
