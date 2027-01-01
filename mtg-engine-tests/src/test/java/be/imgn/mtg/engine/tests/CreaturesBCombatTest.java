package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.to;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.BEGINNING_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.END;
import static be.imgn.mtg.engine.testing.Step.END_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;
import be.imgn.mtg.engine.testing.TestGame;

/** Creatures that attack, block or deal combat damage in a way of their own. */
class CreaturesBCombatTest {
    private static void assertCannotBlock(TestGame game, String blocker, String... attackers) {
        game.assertIllegal("cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking(blocker, attackers)));
    }

    @CardTest(table = """
            Hulking Cyclops | 5
            Spineless Thug  | 2
            """)
    @Rule("509.1b")
    void cannotBlockButCanAttack(Scenario scenario, String card, int power) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Eager Cadet"));
        assertCannotBlock(game, card, "Eager Cadet");
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(ALICE)).isEqualTo(19);

        game.advanceTo(ALICE, COMBAT_DAMAGE, attacking(card));
        assertThat(game.life(BOB)).isEqualTo(20 - power);
    }

    @CardTest("Tidal Kraken")
    @Rule("509.1b")
    void tidalKrakenCannotBeBlocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Tidal Kraken", "Eager Cadet"))
                .player(BOB, p -> p.battlefield("Wall of Air"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Tidal Kraken", "Eager Cadet"));
        assertCannotBlock(game, "Wall of Air", "Tidal Kraken");

        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(13);
    }

    @CardTest("Sneaky Homunculus")
    @Rule("509.1b")
    void sneakyHomunculusCannotBeBlockedByPowerTwo(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sneaky Homunculus"))
                .player(
                        BOB,
                        p -> p.battlefield("Grizzly Bears", "Eager Cadet#strong", "Fugitive Wizard")
                                .attached("Unholy Strength", "Eager Cadet#strong"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Sneaky Homunculus"));
        assertCannotBlock(game, "Grizzly Bears", "Sneaky Homunculus");
        assertCannotBlock(game, "Eager Cadet", "Sneaky Homunculus");

        game.advanceTo(DECLARE_BLOCKERS, blocking("Fugitive Wizard", "Sneaky Homunculus"));
        assertThat(game.permanent("Fugitive Wizard")).isBlocking();
    }

    @CardTest("Sneaky Homunculus")
    @Rule("509.1b")
    void sneakyHomunculusCannotBlockPowerTwo(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sneaky Homunculus"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Eager Cadet"));
        assertCannotBlock(game, "Sneaky Homunculus", "Grizzly Bears");

        game.advanceTo(DECLARE_BLOCKERS, blocking("Sneaky Homunculus", "Eager Cadet"));
        assertThat(game.permanent("Sneaky Homunculus")).isBlocking();
    }

    @CardTest("Sunweb")
    @Rule("509.1b")
    void sunwebCannotBlockPowerTwoOrLess(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sunweb"))
                .player(BOB, p -> p.battlefield("Wind Drake", "Eager Cadet", "Angel of Mercy"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Sunweb")).has("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Wind Drake", "Eager Cadet", "Angel of Mercy"));
        assertCannotBlock(game, "Sunweb", "Wind Drake");
        assertCannotBlock(game, "Sunweb", "Eager Cadet");

        game.advanceTo(DECLARE_BLOCKERS, blocking("Sunweb", "Angel of Mercy"));
        assertThat(game.permanent("Sunweb")).isBlocking();
    }

    @CardTest("Lone Wolf")
    @Rule("510.1c")
    void loneWolfDealsDamageAsThoughUnblocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Lone Wolf"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Lone Wolf"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Lone Wolf"));
        game.advanceTo(COMBAT_DAMAGE, accepting());

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.permanent("Horned Turtle")).hasDamage(0);
        assertThat(game.permanent("Lone Wolf")).hasDamage(1);
    }

    @CardTest("Lone Wolf")
    @Rule("510.1c")
    void loneWolfCanDamageItsBlockerInstead(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Lone Wolf"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Lone Wolf"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Lone Wolf"));
        game.advanceTo(COMBAT_DAMAGE, declining());

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Horned Turtle")).hasDamage(2);
    }

    @CardTest("Giant Badger")
    @Rule({"509.3a", "514.2"})
    void giantBadgerGrowsWhenItBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Giant Badger"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Giant Badger", "Hill Giant"));
        assertThat(game.permanent("Giant Badger")).hasPowerToughness(2, 2);
        game.resolve();
        assertThat(game.permanent("Giant Badger")).hasPowerToughness(4, 4);

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.permanent("Giant Badger")).hasDamage(3);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Giant Badger")).hasPowerToughness(2, 2).hasDamage(0);
    }

    @CardTest("Giant Badger")
    @Rule("509.3a")
    void giantBadgerDoesNotGrowWhenItIsBlocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Giant Badger"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Giant Badger"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Giant Badger"));

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Giant Badger")).hasPowerToughness(2, 2);
    }

    @CardTest("Cinder Wall")
    @Rule({"511.2", "603.7"})
    void cinderWallIsDestroyedAtEndOfCombatIfItBlocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Cinder Wall"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Eager Cadet"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Cinder Wall", "Eager Cadet"));
        game.resolve();
        assertThat(game.permanent("Cinder Wall")).isBlocking();

        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.permanent("Cinder Wall")).hasDamage(1);

        game.advanceTo(END_OF_COMBAT);
        assertThat(game.battlefield(ALICE)).containsExactly("Cinder Wall");
        game.resolve();
        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Cinder Wall");
        assertThat(game.events()).contains("Cinder Wall is destroyed");
    }

    @CardTest("Cinder Wall")
    @Rule({"603.7c", "400.7"})
    void cinderWallThatLeftAndReturnedIsNotDestroyed(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Cinder Wall", "Elvish Piper", "Island", "Forest")
                                .hand("Unsummon"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Eager Cadet"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Cinder Wall", "Eager Cadet"));
        game.resolve();
        game.pass();
        game.cast(ALICE, "Unsummon", paying("Island"), targeting("Cinder Wall"));
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Cinder Wall");
        game.pass();
        game.activate(ALICE, "Elvish Piper", paying("Forest"));
        game.resolve(accepting(), choosing("Cinder Wall"));
        assertThat(game.permanent("Cinder Wall")).isNotInCombat();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.battlefield(ALICE)).contains("Cinder Wall");
        assertThat(game.graveyard(ALICE)).containsExactly("Unsummon");
        assertThat(game.events()).doesNotContain("Cinder Wall is destroyed");
    }

    @CardTest("Cinder Wall")
    @Rule("511.2")
    void cinderWallStaysIfItDidNotBlock(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Cinder Wall"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(END_OF_COMBAT, attacking("Eager Cadet"));
        assertThat(game.stack()).isEmpty();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.battlefield(ALICE)).containsExactly("Cinder Wall");
        assertThat(game.life(ALICE)).isEqualTo(19);
    }

    @CardTest("Seasoned Marshal")
    @Rule({"508.3a", "603.5"})
    void seasonedMarshalTapsPossibleBlocker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Seasoned Marshal"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Seasoned Marshal"), targeting("Grizzly Bears"));
        assertThat(game.permanent("Grizzly Bears")).isUntapped();
        game.resolve(accepting());
        assertThat(game.permanent("Grizzly Bears")).isTapped();
        assertThat(game.permanent("Horned Turtle")).isUntapped();

        assertCannotBlock(game, "Grizzly Bears", "Seasoned Marshal");
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest("Seasoned Marshal")
    @Rule("603.5")
    void seasonedMarshalMayTapNothing(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Seasoned Marshal"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Seasoned Marshal"), targeting("Grizzly Bears"));
        game.resolve(declining());

        assertThat(game.permanent("Grizzly Bears")).isUntapped();
    }

    @CardTest("Seasoned Marshal")
    @Rule({"115.1d", "508.3a"})
    void seasonedMarshalCanTargetTappedCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Seasoned Marshal"))
                .player(BOB, p -> p.battlefield("Horned Turtle").tapped("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Seasoned Marshal"), targeting("Grizzly Bears"));

        assertThat(game.stack()).containsExactly("ability of Seasoned Marshal");
    }

    @CardTest("Seasoned Marshal")
    @Rule("508.3a")
    void seasonedMarshalDoesNothingWhenItBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Seasoned Marshal"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(DECLARE_BLOCKERS, blocking("Seasoned Marshal", "Grizzly Bears"));

        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Blinding Angel")
    @Rule({"500.11", "614.10"})
    void blindingAngelMakesOnlyTheDamagedPlayerSkipOneCombatPhase(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Blinding Angel"))
                .player(BOB)
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(COMBAT_DAMAGE, attacking(BOB, "Blinding Angel"));
        assertThat(game.life(BOB)).isEqualTo(18);
        game.resolve();

        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(CAROL);
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(BOB);
    }

    @CardTest("Blinding Angel")
    @Rule("614.10a")
    void twoBlindingAngelsSkipTwoCombatPhases(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Blinding Angel#first", "Blinding Angel#second"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(COMBAT_DAMAGE, attacking("#first", "#second"), ordering("#first", "#second"));
        assertThat(game.life(BOB)).isEqualTo(16);
        game.resolveStack();

        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(BOB);
    }

    @CardTest("Blinding Angel")
    @Rule("614.10")
    void blindingAngelDoesNothingWhenBlocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Blinding Angel"))
                .player(BOB, p -> p.battlefield("Wall of Air"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Blinding Angel"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Air", "Blinding Angel"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.activePlayer()).isEqualTo(BOB);
    }

    @CardTest("Abyssal Specter")
    @Rule("701.9b")
    void abyssalSpecterMakesTheDamagedPlayerDiscard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Abyssal Specter").hand("Forest"))
                .player(BOB, p -> p.hand("Shock", "Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(COMBAT_DAMAGE, attacking("Abyssal Specter"));
        assertThat(game.stack()).containsExactly("ability of Abyssal Specter");
        game.resolve(by(BOB, discarding("Shock")));

        assertThat(game.hand(BOB)).containsExactly("Mountain");
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
        assertThat(game.hand(ALICE)).containsExactly("Forest");
    }

    @CardTest("Abyssal Specter")
    @Rule("603.2")
    void abyssalSpecterIgnoresDamageToCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Abyssal Specter"))
                .player(BOB, p -> p.battlefield("Wall of Air").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Abyssal Specter"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Air", "Abyssal Specter"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.permanent("Wall of Air")).hasDamage(2);
        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(BOB)).containsExactly("Shock");
    }

    @CardTest("Phyrexian Colossus")
    @Rule("509.1b")
    void phyrexianColossusCannotBeBlockedByTwoCreatures(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Phyrexian Colossus"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#a", "Grizzly Bears#b", "Grizzly Bears#c"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Phyrexian Colossus"));
        game.assertIllegal(
                "a restriction forbids", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("#a", "Phyrexian Colossus")));
        game.assertIllegal(
                "a restriction forbids",
                () -> game.advanceTo(
                        DECLARE_BLOCKERS, blocking("#a", "Phyrexian Colossus"), blocking("#b", "Phyrexian Colossus")));

        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(12);
    }

    @CardTest("Phyrexian Colossus")
    @Rule({"509.1b", "510.1c"})
    void phyrexianColossusCanBeBlockedByThreeCreatures(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Phyrexian Colossus"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#a", "Grizzly Bears#b", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Phyrexian Colossus"));
        game.advanceTo(
                DECLARE_BLOCKERS,
                blocking("#a", "Phyrexian Colossus"),
                blocking("#b", "Phyrexian Colossus"),
                blocking("Hill Giant", "Phyrexian Colossus"));
        game.advanceTo(
                COMBAT_DAMAGE,
                assigning("Phyrexian Colossus", to("#a", 2), to("#b", 2), to("Hill Giant", 4)),
                by(BOB, ordering("1", "2", "3")));

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.permanent("Phyrexian Colossus")).hasDamage(7);
    }

    @CardTest("Phyrexian Colossus")
    @Rule("502.3")
    void phyrexianColossusDoesNotUntapDuringUntapStep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.tapped("Phyrexian Colossus", "Grizzly Bears"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);

        assertThat(game.permanent("Grizzly Bears")).isUntapped();
        assertThat(game.permanent("Phyrexian Colossus")).isTapped();
    }

    @CardTest("Phyrexian Colossus")
    @Rule("119.4")
    void phyrexianColossusUntapsForEightLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.tapped("Phyrexian Colossus").life(15))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Phyrexian Colossus");
        assertThat(game.life(ALICE)).isEqualTo(7);
        assertThat(game.permanent("Phyrexian Colossus")).isTapped();
        game.resolve();
        assertThat(game.permanent("Phyrexian Colossus")).isUntapped();

        game.assertIllegal("cannot pay 8 life", () -> game.activate(ALICE, "Phyrexian Colossus"));
        assertThat(game.life(ALICE)).isEqualTo(7);
    }

    @CardTest("Avatar of Hope")
    @Rule("510.1d")
    void avatarOfHopeBlocksAnyNumberOfCreatures(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Avatar of Hope"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#a", "Grizzly Bears#b", "Hill Giant", "Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("#a", "#b", "Hill Giant", "Eager Cadet"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Avatar of Hope", "#a", "#b", "Hill Giant", "Eager Cadet"));
        game.advanceTo(
                COMBAT_DAMAGE, assigning("Avatar of Hope", to("#a", 2), to("#b", 2)), by(BOB, ordering("1", "2")));

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.permanent("Avatar of Hope")).hasDamage(8);
        assertThat(game.graveyard(BOB)).containsExactlyInAnyOrder("Grizzly Bears#a", "Grizzly Bears#b");
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
    }

    @CardTest("Avatar of Hope")
    @Rule("509.1a")
    void avatarOfHopeNeedNotBlockALargeArmy(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Avatar of Hope"))
                .player(BOB, p -> p.battlefield("40 Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("40 Eager Cadet"));
        game.advanceTo(DECLARE_BLOCKERS);

        assertThat(game.permanent("Avatar of Hope")).isNotInCombat();
    }

    @CardTest("Horned Turtle")
    @Rule("509.1a")
    void otherCreaturesBlockOnlyOneCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Horned Turtle"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));

        game.assertIllegal(
                "cannot",
                () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Grizzly Bears", "Hill Giant")));
    }

    @CardTest("Elite Archers")
    @Rule("602.2b")
    void eliteArchersShootAttackingCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Elite Archers"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.pass();
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Elite Archers", targeting("Grizzly Bears")));
        game.activate(ALICE, "Elite Archers", targeting("Hill Giant"));
        assertThat(game.permanent("Elite Archers")).isTapped();
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
    }

    @CardTest("Elite Archers")
    @Rule("602.2b")
    void eliteArchersShootBlockingCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Elite Archers", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.assertIllegal("no legal targets", () -> game.activate(ALICE, "Elite Archers", targeting("Hill Giant")));

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Grizzly Bears"));
        game.activate(ALICE, "Elite Archers", targeting("Hill Giant"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
    }

    @CardTest("Viashino Sandstalker")
    @Rule("513.1a")
    void viashinoSandstalkerReturnsAtTheEndStep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Viashino Sandstalker"))
                .player(BOB)
                .startAt(ALICE, POSTCOMBAT_MAIN);

        game.advanceTo(END);
        assertThat(game.battlefield(ALICE)).containsExactly("Viashino Sandstalker");
        game.resolve();

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.hand(ALICE)).containsExactly("Viashino Sandstalker");
    }

    @CardTest("Viashino Sandstalker")
    @Rule({"400.3", "513.1a"})
    void viashinoSandstalkerReturnsToItsOwnerOnAnyTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Viashino Sandstalker"))
                .player(BOB, p -> p.attached("Confiscate", "Viashino Sandstalker"))
                .startAt(ALICE, POSTCOMBAT_MAIN);
        assertThat(game.permanent("Viashino Sandstalker")).isControlledBy(BOB);

        game.advanceTo(END);
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Viashino Sandstalker");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Confiscate");
    }
}
