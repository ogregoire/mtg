package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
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
import be.imgn.mtg.engine.testing.TestGame;

/** Creatures with keyword abilities, and what those do in combat. */
class CreaturesBKeywordsTest {
    private static void assertCannotBlock(TestGame game, String blocker, String attacker) {
        game.assertIllegal("cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking(blocker, attacker)));
    }

    @CardTest(table = """
            Air Elemental   | 4
            Fighting Drake  | 2
            Suntail Hawk    | 1
            Bog Imp         | 1
            Storm Crow      | 1
            Aven Flock      | 2
            Sage Owl        | 1
            Abyssal Specter | 2
            Avatar of Hope  | 4
            Blinding Angel  | 2
            """)
    @Rule("702.9b")
    void creatureWithoutFlyingOrReachCannotBlockFlyer(Scenario scenario, String card, int damage) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Eager Cadet"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).has("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking(card, "Eager Cadet"));
        assertCannotBlock(game, "Grizzly Bears", card);

        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(19 - damage);
        assertThat(game.permanent(card)).isTapped();
    }

    @CardTest("Air Elemental")
    @Rule("702.9b")
    void flyerCanBeBlockedByFlyingAndReach(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Air Elemental"))
                .player(BOB, p -> p.battlefield("Wind Drake", "Giant Spider"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Air Elemental"));
        game.advanceTo(
                DECLARE_BLOCKERS, blocking("Wind Drake", "Air Elemental"), blocking("Giant Spider", "Air Elemental"));

        assertThat(game.permanent("Wind Drake")).isBlocking();
        assertThat(game.permanent("Giant Spider")).isBlocking();
    }

    @CardTest(table = """
            Fighting Drake  | Air Elemental
            Fighting Drake  | Grizzly Bears
            Wall of Swords  | Wind Drake
            Wall of Swords  | Grizzly Bears
            Canopy Spider   | Suntail Hawk
            Canopy Spider   | Eager Cadet
            Spitting Spider | Suntail Hawk
            Spitting Spider | Eager Cadet
            """)
    @Rule({"702.9b", "702.17b"})
    void canBlockWithAndWithoutFlying(Scenario scenario, String card, String attacker) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield(attacker))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(attacker));
        game.advanceTo(DECLARE_BLOCKERS, blocking(card, attacker));
        assertThat(game.permanent(card)).isBlocking();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest({"Canopy Spider", "Spitting Spider"})
    @Rule("702.17b")
    void reachIsNotFlying(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).has("reach").doesNotHave("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", card));

        assertThat(game.permanent("Grizzly Bears")).isBlocking();
    }

    @CardTest("Ardent Militia")
    @Rule({"508.1f", "702.20b"})
    void vigilanceAttacksWithoutTapping(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Ardent Militia", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Ardent Militia")).has("vigilance");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Ardent Militia", "Grizzly Bears"));
        assertThat(game.permanent("Ardent Militia")).isAttacking().isUntapped();
        assertThat(game.permanent("Grizzly Bears")).isAttacking().isTapped();

        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(16);
    }

    @CardTest(table = """
            Sabretooth Tiger | Grizzly Bears
            Tundra Wolves    | Eager Cadet
            Nekrataal        | Grizzly Bears
            """)
    @Rule({"510.4", "702.7b"})
    void firstStrikeKillsBeforeTheOtherDealsDamage(Scenario scenario, String card, String blocker) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield(blocker))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).has("first strike");

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.advanceTo(DECLARE_BLOCKERS, blocking(blocker, card));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(BOB)).containsExactly(blocker);
        assertThat(game.permanent(card)).hasDamage(0);
    }

    @CardTest({"Sabretooth Tiger", "Tundra Wolves", "Nekrataal"})
    @Rule("702.7b")
    void survivorOfFirstStrikeDealsDamageAfterwards(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking(card, "Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.battlefield(ALICE)).containsExactly(card);

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.graveyard(ALICE)).containsExactly(card);
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
    }

    @CardTest({"Wall of Stone", "Wall of Swords", "Cinder Wall", "Carrion Wall", "Sunweb"})
    @Rule({"508.1c", "702.3b"})
    void defenderCannotAttack(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, BEGINNING_OF_COMBAT);
        assertThat(game.permanent(card)).has("defender");

        game.assertIllegal("cannot attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking(card)));

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        assertThat(game.permanent(card)).isUntapped();
    }

    @CardTest({"Wall of Stone", "Carrion Wall", "Cinder Wall", "Sunweb"})
    @Rule("702.3b")
    void defenderCanBlock(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking(card, "Hill Giant"));
        assertThat(game.permanent(card)).isBlocking();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest(table = """
            Lightning Elemental  | {C}{C}{C}{R}
            Viashino Sandstalker | {C}{R}{R}
            """)
    @Rule({"302.6", "702.10b"})
    void hasteAttacksOnTheTurnItEnters(Scenario scenario, String card, String mana) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();
        assertThat(game.permanent(card)).has("haste");

        game.advanceTo(COMBAT_DAMAGE, attacking(card));
        assertThat(game.life(BOB)).isEqualTo(16);
    }

    @CardTest("Trained Armodon")
    @Rule("302.6")
    void creatureWithoutHasteCannotAttackOnTheTurnItEnters(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .hand("Trained Armodon")
                                .mana("{C}{G}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Trained Armodon");
        game.resolve();
        game.advanceTo(BEGINNING_OF_COMBAT);
        game.assertIllegal("cannot attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Trained Armodon")));

        game.advanceTo(BOB, UPKEEP);
        game.advanceTo(ALICE, COMBAT_DAMAGE, attacking("Trained Armodon"));
        assertThat(game.life(BOB)).isEqualTo(17);
    }

    @CardTest(table = """
            Plague Beetle  | swampwalk    | Swamp    | 1
            Rushwood Dryad | forestwalk   | Forest   | 2
            Canyon Wildcat | mountainwalk | Mountain | 2
            """)
    @Rule("702.14c")
    void landwalkCannotBeBlockedIfTheDefenderHasTheLand(
            Scenario scenario, String card, String keyword, String land, int damage) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Eager Cadet"))
                .player(BOB, p -> p.battlefield("Horned Turtle", land))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).has(keyword);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card, "Eager Cadet"));
        assertCannotBlock(game, "Horned Turtle", card);

        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(19 - damage);
    }

    @CardTest(table = """
            Plague Beetle  | Swamp
            Rushwood Dryad | Forest
            Canyon Wildcat | Mountain
            """)
    @Rule("702.14c")
    void landwalkCanBeBlockedIfOnlyTheAttackerHasTheLand(Scenario scenario, String card, String land) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, land))
                .player(BOB, p -> p.battlefield("Horned Turtle", "Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", card));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(20);
    }
}
