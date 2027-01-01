package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.dividing;
import static be.imgn.mtg.engine.testing.Answers.modes;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.to;
import static be.imgn.mtg.engine.testing.Answers.x;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.Answer;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;
import be.imgn.mtg.engine.testing.Step;
import be.imgn.mtg.engine.testing.TestGame;
import java.util.List;
import java.util.stream.Collectors;

/** Spells that deal or prevent damage. */
class SpellsDamageTest {
    private static TestGame buriedHammer(Scenario scenario, Step step) {
        return scenario.player(
                        ALICE,
                        p -> p.graveyard("Hammer of Bogardan").library("Forest").mana("{C}{C}{R}{R}{R}"))
                .player(BOB)
                .startAt(ALICE, step);
    }

    @CardTest("Hammer of Bogardan")
    @Rule({"113.6m", "602.2"})
    void hammerOfBogardanReturnsToTheHandDuringTheUpkeep(Scenario scenario) {
        var game = buriedHammer(scenario, UPKEEP);

        game.activate(ALICE, "Hammer of Bogardan");
        assertThat(game.graveyard(ALICE)).containsExactly("Hammer of Bogardan");
        game.resolve();

        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.hand(ALICE)).containsExactly("Hammer of Bogardan");
    }

    @CardTest("Hammer of Bogardan")
    @Rule("602.5")
    void hammerOfBogardanCannotReturnDuringTheMainPhase(Scenario scenario) {
        var game = buriedHammer(scenario, PRECOMBAT_MAIN);

        game.assertIllegal("time is not the right one", () -> game.activate(ALICE, "Hammer of Bogardan"));
        assertThat(game.graveyard(ALICE)).containsExactly("Hammer of Bogardan");
    }

    @CardTest(table = """
            Blaze            | {R}{R}{R}{R}{R}             | 4
            Shock            | {R}                         | 2
            Searing Wind     | {R}{R}{R}{R}{R}{R}{R}{R}{R} | 10
            Lightning Blast  | {R}{R}{R}{R}                | 4
            Volcanic Hammer  | {R}{R}                      | 3
            Hammer of Bogardan | {R}{R}{R}                 | 3
            Guerrilla Tactics | {R}{R}                     | 2
            """)
    @Rule({"115.4", "120.3"})
    void dealsDamageToAPlayer(Scenario scenario, String card, String mana, int damage) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(BOB, p -> p.battlefield("Spellbook", "Forest", "Treasure Trove", "Hill Giant"))
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        for (var illegal : List.of("Spellbook", "Forest", "Treasure Trove")) {
            game.assertIllegal("cannot choose " + illegal, () -> castFor(game, card, damage, targeting(illegal)));
        }
        castFor(game, card, damage, targeting(BOB));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(20 - damage);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(CAROL)).isEqualTo(20);
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        assertThat(game.graveyard(ALICE)).containsExactly(card);
        assertThat(game.events()).contains("%s deals %d damage to Bob".formatted(card, damage));
    }

    private static void castFor(TestGame game, String card, int value, Answer target) {
        if ("Blaze".equals(card)) {
            game.cast(ALICE, card, x(value), target);
        } else {
            game.cast(ALICE, card, target);
        }
    }

    @CardTest(table = """
            Blaze            | {R}{R}{R}{R}{R}             | 4
            Shock            | {R}                         | 2
            Searing Wind     | {R}{R}{R}{R}{R}{R}{R}{R}{R} | 10
            Lightning Blast  | {R}{R}{R}{R}                | 4
            Volcanic Hammer  | {R}{R}                      | 3
            Hammer of Bogardan | {R}{R}{R}                 | 3
            Guerrilla Tactics | {R}{R}                     | 2
            """)
    @Rule({"120.6", "704.5g"})
    void dealsDamageToACreature(Scenario scenario, String card, String mana, int damage) {
        // Wall of Stone is 0/8, so only ten damage destroys it.
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(BOB, p -> p.battlefield("Wall of Stone", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        castFor(game, card, damage, targeting("Wall of Stone"));
        game.resolve();

        if (damage >= 8) {
            assertThat(game.graveyard(BOB)).containsExactly("Wall of Stone");
        } else {
            assertThat(game.permanent("Wall of Stone")).hasDamage(damage);
        }
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Blaze")
    @Rule("107.3a")
    void blazeMayDealNoDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Blaze").mana("{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.cast(ALICE, "Blaze", x(1), targeting(BOB)));
        game.cast(ALICE, "Blaze", x(0), targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).containsExactly("Blaze");
    }

    @CardTest("Lava Axe")
    @Rule("120.3")
    void lavaAxeDealsDamageToAPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Lava Axe").mana("{R}{R}{R}{R}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Hill Giant", () -> game.cast(ALICE, "Lava Axe", targeting("Hill Giant")));
        game.cast(ALICE, "Lava Axe", targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Vicious Hunger")
    @Rule({"120.3", "119.3"})
    void viciousHungerDealsDamageAndGainsLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Vicious Hunger").mana("{B}{B}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose Bob", () -> game.cast(ALICE, "Vicious Hunger", targeting(BOB)));
        game.cast(ALICE, "Vicious Hunger", targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.life(ALICE)).isEqualTo(22);
    }

    @CardTest("Vicious Hunger")
    @Rule("608.2b")
    void viciousHungerGainsNothingWithoutItsTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Vicious Hunger").mana("{B}{B}"))
                .player(BOB, p -> p.hand("Unsummon").mana("{U}").battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Vicious Hunger", targeting("Hill Giant"));
        game.pass();
        game.cast(BOB, "Unsummon", targeting("Hill Giant"));
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Pyrotechnics")
    @Rule("601.2d")
    void pyrotechnicsDividesItsDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Pyrotechnics").mana("{R}{R}{R}{R}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Savannah Lions", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Spellbook", () -> game.cast(ALICE, "Pyrotechnics", targeting("Bob", "Spellbook")));
        game.assertIllegal(
                "cannot divide",
                () -> game.cast(
                        ALICE,
                        "Pyrotechnics",
                        targeting("Bob", "Hill Giant"),
                        dividing(to("Bob", 4), to("Hill Giant", 1))));
        game.assertIllegal(
                "cannot divide",
                () -> game.cast(
                        ALICE,
                        "Pyrotechnics",
                        targeting("Bob", "Hill Giant"),
                        dividing(to("Bob", 4), to("Hill Giant", 0))));
        game.cast(
                ALICE,
                "Pyrotechnics",
                targeting("Bob", "Hill Giant", "Savannah Lions"),
                dividing(to("Bob", 1), to("Hill Giant", 2), to("Savannah Lions", 1)));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.graveyard(BOB)).containsExactly("Savannah Lions");
    }

    @CardTest("Pyrotechnics")
    @Rule("608.2b")
    void pyrotechnicsKeepsItsDivision(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Pyrotechnics").mana("{R}{R}{R}{R}{R}"))
                .player(BOB, p -> p.hand("Unsummon").mana("{U}").battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Pyrotechnics", targeting("Bob", "Hill Giant"), dividing(to("Bob", 1), to("Hill Giant", 3)));
        game.pass();
        game.cast(BOB, "Unsummon", targeting("Hill Giant"));
        game.resolveStack();

        assertThat(game.life(BOB)).isEqualTo(19);
    }

    @CardTest("Sizzle")
    @Rule("120.3")
    void sizzleDealsDamageToEachOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sizzle").mana("{R}{R}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Sizzle");
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.life(CAROL)).isEqualTo(17);
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
    }

    @CardTest(table = """
            Pyroclasm | {R}{R}                | 2 | 2 | 0
            Tremor    | {R}                   | 1 | 0 | 0
            Inferno   | {R}{R}{R}{R}{R}{R}{R} | 6 | 6 | 6
            """)
    @Rule({"120.3", "120.6"})
    void dealsDamageToEach(Scenario scenario, String card, String mana, int ground, int flying, int players) {
        // Wall of Stone is 0/8, and Avatar of Hope is a 4/9 with flying.
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana).battlefield("Wall of Stone", "Eager Cadet"))
                .player(BOB, p -> p.battlefield("Wall of Stone", "Avatar of Hope", "Raging Goblin", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Wall of Stone");
        assertThat(game.battlefield(BOB)).containsExactly("Wall of Stone", "Avatar of Hope", "Spellbook");
        assertThat(game.events())
                .filteredOn(event -> event.equals("%s deals %d damage to Wall of Stone".formatted(card, ground)))
                .hasSize(2);
        assertThat(game.permanent("Avatar of Hope")).hasDamage(flying);
        assertThat(game.life(ALICE)).isEqualTo(20 - players);
        assertThat(game.life(BOB)).isEqualTo(20 - players);
    }

    @CardTest("Rain of Blades")
    @Rule("120.3")
    void rainOfBladesDamagesOnlyAttackers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Rain of Blades").battlefield("Plains", "Eager Cadet"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Savannah Lions", "Raging Goblin"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant", "Savannah Lions"));
        game.pass();
        game.cast(ALICE, "Rain of Blades", paying("Plains"));
        game.resolve();

        assertThat(game.permanent("Hill Giant")).hasDamage(1);
        assertThat(game.graveyard(BOB)).containsExactly("Savannah Lions");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant", "Raging Goblin");
        assertThat(game.battlefield(ALICE)).containsExactly("Plains", "Eager Cadet");
    }

    @CardTest("Sudden Impact")
    @Rule("608.2h")
    void suddenImpactCountsTheHandWhenItResolves(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Sudden Impact", "Forest").mana("{R}{R}{R}{R}"))
                .player(BOB, p -> p.hand("Unsummon", "3 Island").mana("{U}").battlefield("Grizzly Bears", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Hill Giant", () -> game.cast(ALICE, "Sudden Impact", targeting("Hill Giant")));
        game.cast(ALICE, "Sudden Impact", targeting(BOB));
        game.pass();
        game.cast(BOB, "Unsummon", targeting("Grizzly Bears"));
        game.resolveStack();

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Mana Clash")
    @Rule({"705.1", "705.2"})
    void manaClashFlipsUntilBothComeUpHeads(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("8 Mana Clash")
                                .mana("{R}{R}{R}{R}{R}{R}{R}{R}")
                                .life(100))
                .player(BOB, p -> p.life(100))
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.assertIllegal("cannot choose Alice", () -> game.cast(ALICE, "Mana Clash", targeting(ALICE)));

        for (var i = 0; i < 8; i++) {
            var seen = game.events().size();
            game.cast(ALICE, "Mana Clash", targeting(BOB));
            game.resolve();

            var flips = game.events().stream()
                    .skip(seen)
                    .filter(event -> event.contains(" flips "))
                    .toList();
            for (var flip = 0; flip < flips.size(); flip += 2) {
                var pair = flips.subList(flip, flip + 2);
                if (flip + 2 == flips.size()) {
                    assertThat(pair).containsExactlyInAnyOrder("Alice flips heads", "Bob flips heads");
                } else {
                    assertThat(pair)
                            .containsAnyOf("Alice flips tails", "Bob flips tails")
                            .anyMatch(event -> event.startsWith("Alice"))
                            .anyMatch(event -> event.startsWith("Bob"));
                }
            }
        }

        var tails = game.events().stream()
                .filter(event -> event.endsWith(" flips tails"))
                .collect(Collectors.groupingBy(event -> event, Collectors.counting()));
        assertThat(tails).containsOnlyKeys("Alice flips tails", "Bob flips tails");
        assertThat(100L - game.life(ALICE)).isEqualTo(tails.get("Alice flips tails"));
        assertThat(100L - game.life(BOB)).isEqualTo(tails.get("Bob flips tails"));
        assertThat(game.life(CAROL)).isEqualTo(20);
        assertThat(game.events())
                .filteredOn(event -> event.contains("damage to"))
                .containsOnly("Mana Clash deals 1 damage to Alice", "Mana Clash deals 1 damage to Bob");
    }

    @CardTest("Guerrilla Tactics")
    @Rule({"603.2", "603.3d", "701.9a"})
    void guerrillaTacticsTriggersWhenAnOpponentsSpellDiscardsIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Guerrilla Tactics", "Forest"))
                .player(BOB, p -> p.hand("Mind Rot").mana("{B}{B}{B}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Mind Rot", targeting(ALICE));
        game.resolve(ordering("1", "2"), targeting(BOB));
        assertThat(game.stack()).containsExactly("ability of Guerrilla Tactics");
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Guerrilla Tactics", "Forest");
    }

    @CardTest("Guerrilla Tactics")
    @Rule("603.2")
    void guerrillaTacticsTriggersForAnOpponentsAbility(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Guerrilla Tactics", "Forest"))
                .player(
                        BOB,
                        p -> p.battlefield("Disrupting Scepter", "Hill Giant").mana("{B}{B}{B}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.activate(BOB, "Disrupting Scepter", targeting(ALICE));
        game.resolve(discarding("Guerrilla Tactics"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.hand(ALICE)).containsExactly("Forest");
    }

    @CardTest("Guerrilla Tactics")
    @Rule({"603.2", "701.9b"})
    void guerrillaTacticsTriggersWhenTheOpponentChoosesIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Guerrilla Tactics", "Forest"))
                .player(BOB, p -> p.hand("Coercion").battlefield("Hill Giant").mana("{B}{B}{B}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Coercion", targeting(ALICE));
        game.resolve(by(BOB, choosing("Guerrilla Tactics")), targeting("Hill Giant"));
        assertThat(game.graveyard(ALICE)).containsExactly("Guerrilla Tactics");
        assertThat(game.stack()).containsExactly("ability of Guerrilla Tactics");
        game.resolve();

        assertThat(game.events()).contains("Guerrilla Tactics deals 4 damage to Hill Giant");
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Coercion", "Hill Giant");
        assertThat(game.hand(ALICE)).containsExactly("Forest");
    }

    @CardTest("Guerrilla Tactics")
    @Rule("603.2")
    void guerrillaTacticsDoesNotTriggerForYourOwnSpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Guerrilla Tactics", "Catalog").mana("{U}{U}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Catalog");
        game.resolve(discarding("Guerrilla Tactics"));

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Guerrilla Tactics", "Catalog");
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Holy Day")
    @Rule({"615.1", "615.6"})
    void holyDayPreventsOnlyCombatDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Holy Day", "Shock").battlefield("Plains", "Mountain", "Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Craw Wurm"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.cast(ALICE, "Holy Day", paying("Plains"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Craw Wurm"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Hill Giant", "Grizzly Bears"));
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);

        game.pass();
        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
    }

    /** The damage of a spell is not combat damage, before and after combat damage was prevented. */
    @CardTest("Holy Day")
    @Rule({"120.2a", "120.2b", "615.1"})
    void holyDayDoesNotPreventTheDamageOfALightningBolt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Holy Day", "2 Lightning Bolt")
                                .mana("{W}{R}")
                                .battlefield("Mountain", "Hill Giant"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Craw Wurm"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.cast(ALICE, "Holy Day");
        game.resolve();
        game.pass();
        game.cast(ALICE, "Lightning Bolt", targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(17);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Craw Wurm"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Hill Giant", "Grizzly Bears"));
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);

        game.pass();
        game.cast(ALICE, "Lightning Bolt", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Holy Day")
    @Rule("514.2")
    void holyDayLastsOneTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Holy Day").mana("{W}").battlefield("Hill Giant"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Holy Day");
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(BOB, DECLARE_ATTACKERS, attacking("Craw Wurm"));
        assertThat(game.life(BOB)).isEqualTo(20);
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(ALICE)).isEqualTo(14);
    }

    @CardTest("Redeem")
    @Rule({"615.1", "615.6", "514.2"})
    void redeemPreventsAllDamageToItsTargets(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Redeem")
                                .mana("{W}{W}")
                                .battlefield("Grizzly Bears", "Hill Giant", "Scathe Zombies"))
                .player(BOB, p -> p.hand("3 Pyroclasm").mana("{R}{R}{R}{R}").battlefield("2 Mountain"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.assertIllegal(
                "must choose",
                () -> game.cast(ALICE, "Redeem", targeting("Grizzly Bears", "Hill Giant", "Scathe Zombies")));
        game.assertIllegal("cannot choose Bob", () -> game.cast(ALICE, "Redeem", targeting(BOB)));
        game.cast(ALICE, "Redeem", targeting("Grizzly Bears", "Hill Giant"));
        game.resolve();
        game.cast(BOB, "Pyroclasm");
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Grizzly Bears", "Hill Giant");
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        game.cast(BOB, "Pyroclasm");
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Pyroclasm", paying("2 Mountain"));
        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Hill Giant");
    }

    @CardTest("Redeem")
    @Rule({"510.2", "615.6"})
    void redeemPreventsCombatDamageDealtToItsTargetOnly(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Redeem").battlefield("2 Plains", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.cast(ALICE, "Redeem", paying("2 Plains"), targeting("Grizzly Bears"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.advanceTo(COMBAT_DAMAGE, blocking("Grizzly Bears", "Craw Wurm"));

        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.permanent("Craw Wurm")).hasDamage(2);
    }

    @CardTest("Redeem")
    @Rule("115.6")
    void redeemMayHaveNoTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Redeem").mana("{W}{W}").battlefield("Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Redeem", targeting());
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Redeem");
    }

    @CardTest("Healing Salve")
    @Rule({"700.2a", "119.3"})
    void healingSalveGainsLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Healing Salve").mana("{W}").battlefield("Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Grizzly Bears",
                () -> game.cast(ALICE, "Healing Salve", modes(1), targeting("Grizzly Bears")));
        game.assertIllegal(
                "must choose", () -> game.cast(ALICE, "Healing Salve", modes(1, 2), targeting(BOB), targeting(BOB)));
        game.cast(ALICE, "Healing Salve", modes(1), targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(23);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Healing Salve")
    @Rule("615.7")
    void healingSalveShieldsAPlayerFromThreeDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Healing Salve").mana("{W}"))
                .player(BOB, p -> p.hand("Shock", "Lightning Blast").mana("{R}{R}{R}{R}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.cast(ALICE, "Healing Salve", modes(2), targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.cast(BOB, "Shock", targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.cast(BOB, "Lightning Blast", targeting(ALICE));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    @CardTest("Healing Salve")
    @Rule({"615.7", "514.2"})
    void healingSalveShieldsACreatureThisTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Healing Salve").mana("{W}").battlefield("Grizzly Bears"))
                .player(BOB, p -> p.hand("2 Shock").battlefield("2 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Healing Salve", modes(2), targeting("Grizzly Bears"));
        game.resolve();
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Healing Salve", "Grizzly Bears");
    }

    @CardTest("Inferno")
    @Rule({"704.5a", "104.4a"})
    void infernoCanEndTheGameInADraw(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Inferno").mana("{R}{R}{R}{R}{R}{R}{R}").life(6))
                .player(BOB, p -> p.life(5))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Inferno");
        game.resolve();

        assertThat(game.events()).contains("Alice loses 6 life", "Bob loses 6 life");
        assertThat(game.winner()).isEmpty();
    }
}
