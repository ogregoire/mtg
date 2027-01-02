package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.modes;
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
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/**
 * Cards of Mirrodin about costs that depend on the game (to attack, to block, to cast, to keep a spell) and about
 * events that are counted (damage that was dealt, permanents that became untapped, mana for each artifact).
 */
class MirrodinCostsAndEventsTest {
    private static final String CHARGE = "charge";
    private static final String PLUS_ONE = "+1/+1";
    private static final String DROPLET_ABILITY = "ability of Sun Droplet";
    private static final String ELEMENTAL_ABILITY = "ability of War Elemental";
    private static final String URN_ABILITY = "ability of Blinkmoth Urn";
    private static final String ORB_ABILITY = "ability of Mesmeric Orb";
    private static final String GROFFSKITHUR_ABILITY = "ability of Groffskithur";

    // ---------------------------------------------------------------- Sun Droplet

    @CardTest("Sun Droplet")
    @Rule({"120.3a", "122.1"})
    void sunDropletGetsACounterForEachDamageDealtToYou(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sun Droplet"))
                .player(BOB, p -> p.hand("Lightning Bolt").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Lightning Bolt", targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.stack()).containsExactly(DROPLET_ABILITY);
        assertThat(game.permanent("Sun Droplet")).hasCounters(0, CHARGE);
        game.resolve();

        assertThat(game.permanent("Sun Droplet")).hasCounters(3, CHARGE);
        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Sun Droplet")
    @Rule("120.3a")
    void sunDropletIgnoresDamageDealtToAnOpponentOrToYourCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Sun Droplet", "Hill Giant")
                                .hand("Shock")
                                .mana("{R}"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.stack()).isEmpty();

        game.pass();
        game.cast(BOB, "Shock", targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Sun Droplet")).hasCounters(0, CHARGE);
    }

    @CardTest("Sun Droplet")
    @Rule({"120.3a", "603.2"})
    void sunDropletOfAnotherPlayerIgnoresDamageDealtToYou(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sun Droplet#hit"))
                .player(
                        BOB,
                        p -> p.battlefield("Sun Droplet#other").hand("Shock").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", targeting(ALICE));
        game.resolve();
        assertThat(game.stack()).hasSize(1);
        game.resolve();

        assertThat(game.permanent("#hit")).hasCounters(2, CHARGE);
        assertThat(game.permanent("#other")).hasCounters(0, CHARGE);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Sun Droplet")
    @Rule({"510.2", "120.1", "603.2c"})
    void sunDropletCountsTheCombatDamageOfEveryAttacker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sun Droplet"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(ALICE)).isEqualTo(15);
        assertThat(game.stack()).isNotEmpty().containsOnly(DROPLET_ABILITY);
        game.resolveStack();

        assertThat(game.permanent("Sun Droplet")).hasCounters(5, CHARGE);
        assertThat(game.life(ALICE)).isEqualTo(15);
    }

    @CardTest("Sun Droplet")
    @Rule({"603.2g", "615.1"})
    void sunDropletDoesNotCountDamageThatWasPrevented(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sun Droplet", "Urza's Armor"))
                .player(BOB, p -> p.hand("Lightning Bolt").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Lightning Bolt", targeting(ALICE));
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.permanent("Sun Droplet")).hasCounters(2, CHARGE);
    }

    @CardTest("Sun Droplet")
    @Rule({"503.1a", "118.12", "119.3"})
    void sunDropletTradesACounterForOneLifeAtEachUpkeep(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Sun Droplet")
                                .counters("Sun Droplet", 3, CHARGE)
                                .life(10))
                .player(BOB)
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).containsExactly(DROPLET_ABILITY);
        assertThat(game.life(ALICE)).isEqualTo(10);
        game.resolve(accepting());
        assertThat(game.life(ALICE)).isEqualTo(11);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Sun Droplet")).hasCounters(2, CHARGE);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly(DROPLET_ABILITY);
        game.resolve(accepting());
        assertThat(game.life(ALICE)).isEqualTo(12);
        assertThat(game.permanent("Sun Droplet")).hasCounters(1, CHARGE);

        game.advanceTo(ALICE, END);
        assertThat(game.life(ALICE)).isEqualTo(12);
        assertThat(game.permanent("Sun Droplet")).hasCounters(1, CHARGE);
    }

    @CardTest("Sun Droplet")
    @Rule("118.12")
    void sunDropletKeepsItsCountersIfYouDecline(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Sun Droplet")
                                .counters("Sun Droplet", 2, CHARGE)
                                .life(10))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve(declining());

        assertThat(game.life(ALICE)).isEqualTo(10);
        assertThat(game.permanent("Sun Droplet")).hasCounters(2, CHARGE);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Sun Droplet")
    @Rule({"118.3", "118.12"})
    void sunDropletGivesNoLifeWithoutACounterToRemove(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sun Droplet").life(10))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(10);
        assertThat(game.permanent("Sun Droplet")).hasCounters(0, CHARGE);
    }

    // ---------------------------------------------------------------- War Elemental

    @CardTest("War Elemental")
    @Rule({"603.6a", "701.21a"})
    void warElementalIsSacrificedIfNoOpponentWasDealtDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("War Elemental").mana("{R}{R}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "War Elemental");
        game.resolve();
        assertThat(game.permanent("War Elemental")).hasPowerToughness(1, 1);
        assertThat(game.stack()).containsExactly(ELEMENTAL_ABILITY);
        game.resolve();

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("War Elemental");
    }

    @CardTest("War Elemental")
    @Rule({"603.6a", "118.12a"})
    void warElementalStaysIfAnOpponentWasDealtDamageEarlierInTheTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Shock", "War Elemental").mana("{R}{R}{R}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting(BOB));
        game.resolve();
        game.cast(ALICE, "War Elemental");
        game.resolve();
        assertThat(game.stack()).containsExactly(ELEMENTAL_ABILITY);
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("War Elemental");
        assertThat(game.permanent("War Elemental")).hasPowerToughness(1, 1).hasCounters(0, PLUS_ONE);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("War Elemental")
    @Rule("603.6a")
    void warElementalIsSacrificedIfOnlyYouAndACreatureWereDealtDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("2 Shock", "War Elemental").mana("{R}{R}{R}{R}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting(ALICE));
        game.resolve();
        game.cast(ALICE, "Shock", targeting("Hill Giant"));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        game.cast(ALICE, "War Elemental");
        game.resolve();
        game.resolve();

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).contains("War Elemental");
    }

    @CardTest("War Elemental")
    @Rule("603.6a")
    void warElementalIsSacrificedIfTheDamageWasDealtInAnEarlierTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Shock", "War Elemental").battlefield("4 Mountain"))
                .player(BOB)
                .startAt(BOB, END);

        game.pass();
        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, "War Elemental", paying("3 Mountain"));
        game.resolve();
        game.resolve();

        assertThat(game.battlefield(ALICE)).doesNotContain("War Elemental");
        assertThat(game.graveyard(ALICE)).contains("War Elemental");
    }

    @CardTest("War Elemental")
    @Rule({"608.2h", "603.6a"})
    void warElementalStaysIfAnOpponentIsDealtDamageBeforeItsAbilityResolves(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Shock", "War Elemental").mana("{R}{R}{R}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "War Elemental");
        game.resolve();
        assertThat(game.stack()).containsExactly(ELEMENTAL_ABILITY);
        game.cast(ALICE, "Shock", targeting(BOB));
        game.resolve();
        assertThat(game.stack()).containsExactly(ELEMENTAL_ABILITY, ELEMENTAL_ABILITY);
        game.resolveStack();

        assertThat(game.battlefield(ALICE)).containsExactly("War Elemental");
        assertThat(game.permanent("War Elemental")).hasCounters(2, PLUS_ONE).hasPowerToughness(3, 3);
    }

    @CardTest("War Elemental")
    @Rule({"120.3a", "122.1a"})
    void warElementalGetsACounterForEachDamageDealtToAnOpponentOnly(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("War Elemental")
                                .hand("Lightning Bolt", "2 Shock")
                                .mana("{R}{R}{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Lightning Bolt", targeting(BOB));
        game.resolve();
        assertThat(game.stack()).containsExactly(ELEMENTAL_ABILITY);
        assertThat(game.permanent("War Elemental")).hasCounters(0, PLUS_ONE);
        game.resolve();
        assertThat(game.permanent("War Elemental")).hasCounters(3, PLUS_ONE).hasPowerToughness(4, 4);

        game.cast(ALICE, "Shock", targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Shock", targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("War Elemental")).hasCounters(3, PLUS_ONE).hasPowerToughness(4, 4);
    }

    @CardTest("War Elemental")
    @Rule({"510.2", "120.1", "603.2c"})
    void warElementalCountsTheCombatDamageOfEveryAttacker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("War Elemental", "Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("War Elemental", "Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.stack()).isNotEmpty().containsOnly(ELEMENTAL_ABILITY);
        game.resolveStack();

        assertThat(game.permanent("War Elemental")).hasCounters(4, PLUS_ONE).hasPowerToughness(5, 5);
    }

    @CardTest("War Elemental")
    @Rule({"120.1", "603.2c", "102.2"})
    void warElementalCountsTheDamageDealtToEachOpponentByAnySource(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("War Elemental").hand("Sizzle").mana("{R}{R}{R}"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Sizzle");
        game.resolve(ordering("War Elemental: 1", "War Elemental: 2"));
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.life(CAROL)).isEqualTo(17);
        assertThat(game.stack()).isNotEmpty().containsOnly(ELEMENTAL_ABILITY);
        game.resolveStack();
        assertThat(game.permanent("War Elemental")).hasCounters(6, PLUS_ONE).hasPowerToughness(7, 7);

        game.pass();
        game.cast(BOB, "Shock", targeting(CAROL));
        game.resolve();
        assertThat(game.life(CAROL)).isEqualTo(15);
        assertThat(game.stack()).containsExactly(ELEMENTAL_ABILITY);
        game.resolve();
        assertThat(game.permanent("War Elemental")).hasCounters(8, PLUS_ONE).hasPowerToughness(9, 9);
    }

    @CardTest("War Elemental")
    @Rule({"603.6a", "102.2"})
    void warElementalStaysIfAnOpponentDealtTheDamageToAnotherOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("War Elemental").mana("{R}{R}{R}"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Shock", targeting(CAROL));
        game.resolve();
        assertThat(game.life(CAROL)).isEqualTo(18);
        game.cast(ALICE, "War Elemental");
        game.resolve();
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("War Elemental");
        assertThat(game.permanent("War Elemental")).hasPowerToughness(1, 1);
    }

    // ---------------------------------------------------------------- Blinkmoth Urn

    @CardTest("Blinkmoth Urn")
    @Rule({"505.1", "106.4", "500.5", "505.1a"})
    void blinkmothUrnGivesEachPlayerManaForTheirArtifactsInTheirFirstMainPhase(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Blinkmoth Urn", "Spellbook", "Ornithopter", "Grizzly Bears", "Forest")
                                .hand("Alpha Myr"))
                .player(BOB, p -> p.battlefield("Spellbook", "Omega Myr", "Hill Giant", "Mountain"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(PRECOMBAT_MAIN);
        assertThat(game.stack()).containsExactly(URN_ABILITY);
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}{C}");
        assertThat(game.mana(BOB)).isEmpty();
        assertThat(game.permanent("Blinkmoth Urn")).isUntapped();

        game.cast(ALICE, "Alpha Myr");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        game.resolve();
        assertThat(game.battlefield(ALICE)).contains("Alpha Myr");

        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.mana(ALICE)).isEmpty();
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEmpty();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.stack()).containsExactly(URN_ABILITY);
        game.resolve();
        assertThat(game.mana(BOB)).isEqualTo("{C}{C}");
        assertThat(game.mana(ALICE)).isEmpty();
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.mana(BOB)).isEmpty();
    }

    @CardTest("Blinkmoth Urn")
    @Rule({"505.1", "106.4"})
    void blinkmothUrnGivesNothingToAPlayerWithoutArtifacts(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Spellbook", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Blinkmoth Urn"))
                .player(CAROL, p -> p.battlefield("Hill Giant", "Forest"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(PRECOMBAT_MAIN);
        assertThat(game.stack()).containsExactly(URN_ABILITY);
        game.resolve();
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        assertThat(game.mana(BOB)).isEmpty();
        assertThat(game.mana(CAROL)).isEmpty();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.resolveStack();
        assertThat(game.mana(BOB)).isEqualTo("{C}");
        assertThat(game.mana(ALICE)).isEmpty();

        game.advanceTo(CAROL, PRECOMBAT_MAIN);
        game.resolveStack();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.mana(BOB)).isEmpty();
        assertThat(game.mana(CAROL)).isEmpty();
    }

    @CardTest("Blinkmoth Urn")
    @Rule({"603.4", "502.3"})
    void blinkmothUrnDoesNotTriggerWhileItIsTapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.tapped("Blinkmoth Urn").battlefield("Spellbook"))
                .player(BOB, p -> p.battlefield("Spellbook"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(PRECOMBAT_MAIN);
        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEmpty();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Blinkmoth Urn")).isTapped();
        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(BOB)).isEmpty();

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Blinkmoth Urn")).isUntapped();
        assertThat(game.stack()).containsExactly(URN_ABILITY);
        game.resolve();
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}");
    }

    @CardTest("Blinkmoth Urn")
    @Rule("603.4")
    void blinkmothUrnGivesNothingIfItIsTappedBeforeItsAbilityResolves(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Blinkmoth Urn", "Spellbook"))
                .player(BOB, p -> p.battlefield("Icy Manipulator", "Island"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(PRECOMBAT_MAIN);
        assertThat(game.stack()).containsExactly(URN_ABILITY);
        game.pass();
        game.activate(BOB, "Icy Manipulator", paying("Island"), targeting("Blinkmoth Urn"));
        game.resolve();
        assertThat(game.permanent("Blinkmoth Urn")).isTapped();
        assertThat(game.stack()).containsExactly(URN_ABILITY);
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.mana(ALICE)).isEmpty();
    }

    // ---------------------------------------------------------------- Myr Prototype

    @CardTest("Myr Prototype")
    @Rule({"503.1a", "122.1a"})
    void myrPrototypeGetsACounterAtYourUpkeepOnly(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Myr Prototype"))
                .player(BOB)
                .startAt(BOB, END);

        assertThat(game.permanent("Myr Prototype")).hasPowerToughness(2, 2);
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Myr Prototype");
        game.resolve();
        assertThat(game.permanent("Myr Prototype")).hasCounters(1, PLUS_ONE).hasPowerToughness(3, 3);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).isEmpty();
        game.advanceTo(BOB, END);
        assertThat(game.permanent("Myr Prototype")).hasCounters(1, PLUS_ONE).hasPowerToughness(3, 3);
    }

    @CardTest("Myr Prototype")
    @Rule("508.1h")
    void myrPrototypeWithoutCountersAttacksForFree(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Prototype", "Grizzly Bears").counters("Grizzly Bears", 2, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Myr Prototype"));
        assertThat(game.permanent("Myr Prototype")).isAttacking();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest("Myr Prototype")
    @Rule({"508.1h", "508.1i", "508.1j"})
    void myrPrototypeAttacksIfYouPayOneForEachCounter(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Prototype", "2 Forest", "Mountain")
                                .counters("Myr Prototype", 2, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Myr Prototype"), paying("2 Forest"));
        assertThat(game.permanent("Myr Prototype")).isAttacking().isTapped();
        assertThat(game.permanent("Forest")).isTapped();
        assertThat(game.permanent("Mountain")).isUntapped();
        assertThat(game.mana(ALICE)).isEmpty();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(16);
    }

    @CardTest("Myr Prototype")
    @Rule({"508.1", "508.1j", "118.3"})
    void myrPrototypeCannotAttackIfYouPayLess(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Myr Prototype", "Forest").counters("Myr Prototype", 2, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Myr Prototype")));
        game.assertIllegal(
                "cannot pay", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Myr Prototype"), paying("Forest")));
        game.advanceTo(DECLARE_ATTACKERS);

        assertThat(game.permanent("Myr Prototype")).isNotInCombat().isUntapped();
        assertThat(game.permanent("Forest")).isUntapped();
    }

    @CardTest("Myr Prototype")
    @Rule({"509.1d", "509.1e", "509.1f"})
    void myrPrototypeBlocksIfYouPayOneForEachCounter(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Prototype", "Forest", "Mountain")
                                .counters("Myr Prototype", 1, PLUS_ONE))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Myr Prototype", "Grizzly Bears"), paying("Forest"));
        assertThat(game.permanent("Myr Prototype")).isBlocking();
        assertThat(game.permanent("Forest")).isTapped();
        assertThat(game.permanent("Mountain")).isUntapped();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Myr Prototype")
    @Rule({"509.1", "509.1f", "118.3"})
    void myrPrototypeCannotBlockIfYouDoNotPay(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Myr Prototype", "Forest").counters("Myr Prototype", 2, PLUS_ONE))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.assertIllegal(
                "cannot pay", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Myr Prototype", "Grizzly Bears")));
        game.assertIllegal(
                "cannot pay",
                () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Myr Prototype", "Grizzly Bears"), paying("Forest")));
        game.advanceTo(DECLARE_BLOCKERS);
        assertThat(game.permanent("Myr Prototype")).isNotInCombat();
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Myr Prototype")
    @Rule("509.1d")
    void myrPrototypeWithoutCountersBlocksForFree(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Myr Prototype"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Myr Prototype", "Grizzly Bears"));

        assertThat(game.permanent("Myr Prototype")).isBlocking();
    }

    @CardTest("Myr Prototype")
    @Rule("508.1d")
    void myrPrototypeIsNotForcedToAttackWhenAttackingHasACost(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Prototype", "Grizzly Bears", "Forest")
                                .counters("Myr Prototype", 1, PLUS_ONE))
                .player(BOB, p -> p.hand("Incite War").battlefield("3 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Incite War", modes(1), paying("3 Mountain"), targeting(ALICE));
        game.resolve();

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS));
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        assertThat(game.permanent("Grizzly Bears")).isAttacking();
        assertThat(game.permanent("Myr Prototype")).isNotInCombat();
        assertThat(game.permanent("Forest")).isUntapped();
    }

    @CardTest("Myr Prototype")
    @Rule({"508.1d", "508.1j"})
    void myrPrototypeMayStillAttackUnderARequirementIfYouPay(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Myr Prototype", "Grizzly Bears", "Forest")
                                .counters("Myr Prototype", 1, PLUS_ONE))
                .player(BOB, p -> p.hand("Incite War").battlefield("3 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Incite War", modes(1), paying("3 Mountain"), targeting(ALICE));
        game.resolve();

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Myr Prototype"), paying("Forest"));
        assertThat(game.permanent("Grizzly Bears")).isAttacking();
        assertThat(game.permanent("Myr Prototype")).isAttacking();
        assertThat(game.permanent("Forest")).isTapped();
    }

    // ---------------------------------------------------------------- Override

    @CardTest("Override")
    @Rule({"118.12a", "608.2g", "118.3"})
    void overrideLetsTheControllerPayOneForEachArtifactYouControl(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Override").mana("{U}{U}{U}").battlefield("Spellbook", "Ornithopter", "Hill Giant"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("2 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.cast(ALICE, "Override", targeting("Grizzly Bears"));
        game.assertIllegal("cannot pay", () -> game.resolve(by(BOB, accepting()), by(BOB, paying("Forest"))));
        assertThat(game.stack()).containsExactly("Override", "Grizzly Bears");
        game.resolve(by(BOB, accepting()), by(BOB, paying("2 Forest")));
        assertThat(game.stack()).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Forest")).isTapped();
        assertThat(game.graveyard(ALICE)).containsExactly("Override");
        game.resolve();

        assertThat(game.battlefield(BOB)).contains("Grizzly Bears");
    }

    @CardTest("Override")
    @Rule({"118.12a", "701.6a"})
    void overrideCountersIfTheControllerDoesNotPay(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Override").mana("{U}{U}{U}").battlefield("Spellbook", "Ornithopter"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("2 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.cast(ALICE, "Override", targeting("Grizzly Bears"));
        game.resolve(by(BOB, declining()));

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Forest")).isUntapped();
    }

    @CardTest("Override")
    @Rule({"118.12a", "109.5"})
    void overrideCountsYourArtifactsAndNotThoseOfTheControllerOfTheSpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Override").mana("{U}{U}{U}").battlefield("Spellbook", "Grizzly Bears"))
                .player(
                        BOB,
                        p -> p.hand("Hill Giant")
                                .mana("{R}{R}{R}{R}")
                                .battlefield("Forest", "Ornithopter", "Omega Myr", "Steel Wall"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Hill Giant");
        game.pass();
        game.cast(ALICE, "Override", targeting("Hill Giant"));
        game.resolve(by(BOB, accepting()), by(BOB, paying("Forest")));
        assertThat(game.stack()).containsExactly("Hill Giant");
        game.resolve();

        assertThat(game.battlefield(BOB)).contains("Hill Giant");
    }

    @CardTest("Override")
    @Rule({"118.12a", "118.5"})
    void overrideWithoutArtifactsAsksForNoMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Override").mana("{U}{U}{U}").battlefield("Grizzly Bears"))
                .player(BOB, p -> p.hand("Hill Giant").mana("{R}{R}{R}{R}").battlefield("Ornithopter"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Hill Giant");
        game.pass();
        game.cast(ALICE, "Override", targeting("Hill Giant"));
        game.resolve(by(BOB, accepting()));
        assertThat(game.stack()).containsExactly("Hill Giant");
        game.resolve();

        assertThat(game.battlefield(BOB)).contains("Hill Giant");
    }

    @CardTest("Override")
    @Rule({"118.12a", "118.5"})
    void overrideWithoutArtifactsStillCountersIfTheControllerDeclines(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Override").mana("{U}{U}{U}"))
                .player(BOB, p -> p.hand("Hill Giant").mana("{R}{R}{R}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Hill Giant");
        game.pass();
        game.cast(ALICE, "Override", targeting("Hill Giant"));
        game.resolve(by(BOB, declining()));

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
    }

    @CardTest("Override")
    @Rule("608.2h")
    void overrideCountsTheArtifactsWhenItResolves(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Override").mana("{U}{U}{U}").battlefield("Spellbook", "Bottle Gnomes"))
                .player(BOB, p -> p.hand("Grizzly Bears").mana("{G}{G}").battlefield("Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears");
        game.pass();
        game.cast(ALICE, "Override", targeting("Grizzly Bears"));
        game.activate(ALICE, "Bottle Gnomes");
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(23);
        assertThat(game.stack()).containsExactly("Override", "Grizzly Bears");
        game.resolve(by(BOB, accepting()), by(BOB, paying("Forest")));
        assertThat(game.stack()).containsExactly("Grizzly Bears");
        game.resolve();

        assertThat(game.battlefield(BOB)).contains("Grizzly Bears");
    }

    @CardTest("Override")
    @Rule({"118.12a", "112.1"})
    void overrideCountersAnInstantToo(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Override").mana("{U}{U}{U}").battlefield("Spellbook"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", targeting(ALICE));
        game.pass();
        game.cast(ALICE, "Override", targeting("Shock"));
        game.resolve(by(BOB, declining()));

        assertThat(game.stack()).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
    }

    // ---------------------------------------------------------------- Viridian Joiner

    @CardTest(table = """
            Viridian Joiner | 0 | {G}
            Viridian Joiner | 2 | {G}{G}{G}
            Viridian Joiner | 5 | {G}{G}{G}{G}{G}{G}
            """)
    @Rule({"605.1a", "605.3b", "106.4"})
    void viridianJoinerAddsAsMuchGreenManaAsItsPower(Scenario scenario, String card, int counters, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).counters(card, counters, PLUS_ONE))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card);

        assertThat(game.mana(ALICE)).isEqualTo(mana);
        assertThat(game.permanent(card)).isTapped();
        assertThat(game.stack()).isEmpty();
        game.assertIllegal("already tapped", () -> game.activate(ALICE, card));
    }

    @CardTest("Viridian Joiner")
    @Rule({"608.2h", "613.4c"})
    void viridianJoinerCountsThePowerItHasWhenItIsTapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Viridian Joiner")
                                .attached("Bonesplitter", "Viridian Joiner")
                                .hand("Giant Growth")
                                .mana("{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Giant Growth", targeting("Viridian Joiner"));
        game.resolve();
        assertThat(game.permanent("Viridian Joiner")).hasPowerToughness(6, 5);
        assertThat(game.mana(ALICE)).isEmpty();
        game.activate(ALICE, "Viridian Joiner");

        assertThat(game.mana(ALICE)).isEqualTo("{G}{G}{G}{G}{G}{G}");
        game.advanceTo(BEGINNING_OF_COMBAT);
        assertThat(game.mana(ALICE)).isEmpty();
    }

    @CardTest("Viridian Joiner")
    @Rule({"107.1b", "605.3b"})
    void viridianJoinerWithNoPowerAddsNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Viridian Joiner", "Nim Replica").mana("{C}{C}{B}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nim Replica", targeting("Viridian Joiner"));
        game.resolve();
        assertThat(game.permanent("Viridian Joiner")).hasPowerToughness(0, 1);
        game.activate(ALICE, "Viridian Joiner");

        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent("Viridian Joiner")).isTapped();
    }

    @CardTest("Viridian Joiner")
    @Rule({"302.6", "602.5a"})
    void viridianJoinerCannotBeTappedTheTurnItComes(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Viridian Joiner").mana("{G}{G}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Viridian Joiner");
        game.resolve();

        game.assertIllegal("is new under the control", () -> game.activate(ALICE, "Viridian Joiner"));
        assertThat(game.permanent("Viridian Joiner")).isUntapped();
    }

    @CardTest("Viridian Joiner")
    @Rule({"605.3a", "601.2g"})
    void viridianJoinerPaysForASpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Viridian Joiner", "Grizzly Bears")
                                .counters("Viridian Joiner", 1, PLUS_ONE)
                                .hand("Giant Growth"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Giant Growth", paying("Viridian Joiner"), targeting("Grizzly Bears"));
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(5, 5);
        assertThat(game.permanent("Viridian Joiner")).isTapped();
    }

    // ---------------------------------------------------------------- Hum of the Radix

    @CardTest("Hum of the Radix")
    @Rule("601.2f")
    void humOfTheRadixMakesAnArtifactSpellCostOneMoreForEachArtifactOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hum of the Radix", "Spellbook", "Ornithopter", "Grizzly Bears", "Forest")
                                .hand("Alpha Myr")
                                .mana("{C}{C}{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Omega Myr", "Steel Wall"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Alpha Myr");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        game.resolve();

        assertThat(game.battlefield(ALICE)).contains("Alpha Myr");
    }

    @CardTest("Hum of the Radix")
    @Rule({"601.2f", "601.2h", "118.3"})
    void humOfTheRadixMakesAnArtifactSpellImpossibleToCastForItsPrintedCost(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hum of the Radix", "Spellbook", "Ornithopter")
                                .hand("Alpha Myr")
                                .mana("{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.cast(ALICE, "Alpha Myr"));

        assertThat(game.hand(ALICE)).containsExactly("Alpha Myr");
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}{C}");
    }

    @CardTest("Hum of the Radix")
    @Rule("601.2f")
    void humOfTheRadixLeavesOtherSpellsAlone(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hum of the Radix", "Spellbook", "Ornithopter")
                                .hand("Grizzly Bears")
                                .mana("{G}{G}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears");
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
        game.resolve();

        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears");
    }

    @CardTest("Hum of the Radix")
    @Rule({"601.2f", "109.5"})
    void humOfTheRadixCountsTheArtifactsOfTheControllerOfEachSpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hum of the Radix", "Spellbook")
                                .hand("Galvanic Key")
                                .mana("{C}{C}{C}{C}"))
                .player(
                        BOB,
                        p -> p.battlefield("Spellbook", "Ornithopter", "Omega Myr", "Hill Giant")
                                .hand("Galvanic Key")
                                .mana("{C}{C}{C}{C}{C}{C}"))
                .player(
                        CAROL,
                        p -> p.battlefield("Grizzly Bears").hand("Galvanic Key").mana("{C}{C}{C}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Galvanic Key");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        game.pass();
        game.cast(BOB, "Galvanic Key");
        assertThat(game.mana(BOB)).isEqualTo("{C}");
        game.pass();
        game.cast(CAROL, "Galvanic Key");
        assertThat(game.mana(CAROL)).isEqualTo("{C}");

        assertThat(game.stack()).containsExactly("Galvanic Key", "Galvanic Key", "Galvanic Key");
    }

    @CardTest("Hum of the Radix")
    @Rule({"601.2f", "109.5"})
    void humOfTheRadixCostsThePlayerWithMoreArtifactsMoreThanTheyHave(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Hum of the Radix"))
                .player(
                        BOB,
                        p -> p.battlefield("Spellbook", "Ornithopter", "Omega Myr")
                                .hand("Galvanic Key")
                                .mana("{C}{C}{C}{C}"))
                .player(CAROL)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.assertIllegal("cannot pay", () -> game.cast(BOB, "Galvanic Key"));

        assertThat(game.hand(BOB)).containsExactly("Galvanic Key");
    }

    @CardTest("Hum of the Radix")
    @Rule("601.2f")
    void humOfTheRadixCountsTheArtifactsWhenEachSpellIsCast(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hum of the Radix")
                                .hand("2 Galvanic Key")
                                .mana("{C}{C}{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Galvanic Key");
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}{C}{C}");
        game.resolve();
        assertThat(game.battlefield(ALICE)).contains("Galvanic Key");
        game.cast(ALICE, "Galvanic Key");

        assertThat(game.mana(ALICE)).isEqualTo("{C}");
    }

    @CardTest("Hum of the Radix")
    @Rule({"601.2f", "702.41a"})
    void humOfTheRadixCancelsAffinityForArtifacts(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hum of the Radix", "Spellbook", "Ornithopter")
                                .hand("Frogmite")
                                .mana("{C}{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Frogmite");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        game.resolve();

        assertThat(game.battlefield(ALICE)).contains("Frogmite");
    }

    // ---------------------------------------------------------------- Mesmeric Orb

    @CardTest("Mesmeric Orb")
    @Rule({"701.26b", "701.17a"})
    void mesmericOrbMillsTheControllerOfThePermanentThatBecomesUntapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Mesmeric Orb").hand("Dream's Grip").mana("{U}"))
                .player(BOB, p -> p.tapped("Hill Giant").library("Shock", "Lightning Bolt"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Dream's Grip", modes(2), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).isUntapped();
        assertThat(game.stack()).containsExactly(ORB_ABILITY);
        assertThat(game.graveyard(BOB)).isEmpty();
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Shock");
        assertThat(game.library(BOB)).containsExactly("Lightning Bolt");
        assertThat(game.graveyard(ALICE)).containsExactly("Dream's Grip");
        assertThat(game.library(ALICE)).hasSize(20);
    }

    @CardTest("Mesmeric Orb")
    @Rule({"701.26b", "701.26a", "305.1"})
    void mesmericOrbIgnoresAPermanentThatWasAlreadyUntapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Mesmeric Orb", "Island").hand("Dream's Grip", "Forest"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.play(ALICE, "Forest");
        assertThat(game.stack()).isEmpty();
        game.cast(ALICE, "Dream's Grip", modes(2), paying("Island"), targeting("Hill Giant"));
        assertThat(game.permanent("Island")).isTapped();
        assertThat(game.stack()).containsExactly("Dream's Grip");
        game.resolve();

        assertThat(game.permanent("Hill Giant")).isUntapped();
        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Dream's Grip");
    }

    @CardTest("Mesmeric Orb")
    @Rule({"701.26a", "603.2"})
    void mesmericOrbIgnoresAPermanentThatBecomesTapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Mesmeric Orb").hand("Dream's Grip").mana("{U}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Dream's Grip", modes(1), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Hill Giant")).isTapped();
        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).isEmpty();
    }

    @CardTest("Mesmeric Orb")
    @Rule({"502.3", "502.4", "503.1a", "603.2c"})
    void mesmericOrbTriggersForEachPermanentThatUntapsInTheUntapStep(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.tapped("Mesmeric Orb", "Forest", "Hill Giant")
                                .battlefield("Grizzly Bears", "Mountain")
                                .library("Shock", "Lightning Bolt", "Giant Growth", "Plains", "Island"))
                .player(BOB, p -> p.tapped("Craw Wurm"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP, ordering("Mesmeric Orb: 1", "Mesmeric Orb: 2", "Mesmeric Orb: 3"));
        assertThat(game.permanent("Mesmeric Orb")).isUntapped();
        assertThat(game.permanent("Forest")).isUntapped();
        assertThat(game.permanent("Hill Giant")).isUntapped();
        assertThat(game.permanent("Craw Wurm")).isTapped();
        assertThat(game.stack()).containsExactly(ORB_ABILITY, ORB_ABILITY, ORB_ABILITY);
        assertThat(game.graveyard(ALICE)).isEmpty();
        game.resolveStack();

        assertThat(game.graveyard(ALICE)).containsExactly("Shock", "Lightning Bolt", "Giant Growth");
        assertThat(game.library(ALICE)).containsExactly("Plains", "Island");
        assertThat(game.graveyard(BOB)).isEmpty();
    }

    @CardTest("Mesmeric Orb")
    @Rule({"502.3", "109.5"})
    void mesmericOrbOfAnotherPlayerMillsWhoeverUntaps(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.tapped("2 Forest").battlefield("Mountain"))
                .player(BOB, p -> p.battlefield("Mesmeric Orb"))
                .player(CAROL, p -> p.tapped("Island"))
                .startAt(CAROL, END);

        game.advanceTo(ALICE, UPKEEP, ordering("Mesmeric Orb: 1", "Mesmeric Orb: 2"));
        assertThat(game.stack()).containsExactly(ORB_ABILITY, ORB_ABILITY);
        game.resolveStack();

        assertThat(game.graveyard(ALICE)).hasSize(2);
        assertThat(game.library(ALICE)).hasSize(18);
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.graveyard(CAROL)).isEmpty();
        assertThat(game.permanent("Island")).isTapped();
    }

    // ---------------------------------------------------------------- Groffskithur

    @CardTest("Groffskithur")
    @Rule({"509.3c", "603.3d", "608.2d"})
    void groffskithurReturnsACardWithItsNameWhenItBecomesBlocked(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Groffskithur").graveyard("Groffskithur#dead", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Groffskithur"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Groffskithur"), targeting("#dead"));
        assertThat(game.stack()).containsExactly(GROFFSKITHUR_ABILITY);
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve(accepting());

        assertThat(game.hand(ALICE)).containsExactly("Groffskithur#dead");
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Groffskithur");
    }

    @CardTest("Groffskithur")
    @Rule("608.2d")
    void groffskithurLeavesTheCardIfYouDecline(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Groffskithur").graveyard("Groffskithur#dead"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Groffskithur"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Groffskithur"), targeting("#dead"));
        game.resolve(declining());

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Groffskithur#dead");
    }

    @CardTest("Groffskithur")
    @Rule("509.3c")
    void groffskithurDoesNotTriggerWhenItIsNotBlocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Groffskithur").graveyard("Groffskithur#dead"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Groffskithur"));
        game.advanceTo(DECLARE_BLOCKERS);
        assertThat(game.stack()).isEmpty();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.graveyard(ALICE)).containsExactly("Groffskithur#dead");
    }

    @CardTest("Groffskithur")
    @Rule({"603.3d", "115.1"})
    void groffskithurNeedsACardWithItsNameInYourOwnGraveyard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Groffskithur").graveyard("Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Horned Turtle").graveyard("Groffskithur#theirs"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Groffskithur"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Horned Turtle", "Groffskithur"));

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.graveyard(BOB)).containsExactly("Groffskithur#theirs");
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Groffskithur")
    @Rule("509.3c")
    void groffskithurTriggersOnceWhenTwoCreaturesBlockIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Groffskithur").graveyard("Groffskithur#one", "Groffskithur#two"))
                .player(BOB, p -> p.battlefield("Horned Turtle", "Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Groffskithur"));
        game.advanceTo(
                DECLARE_BLOCKERS,
                blocking("Horned Turtle", "Groffskithur"),
                blocking("Eager Cadet", "Groffskithur"),
                targeting("#one"));
        assertThat(game.stack()).containsExactly(GROFFSKITHUR_ABILITY);
        game.resolve(accepting());

        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).containsExactly("Groffskithur#one");
        assertThat(game.graveyard(ALICE)).containsExactly("Groffskithur#two");
    }

    @CardTest("Groffskithur")
    @Rule("509.3c")
    void groffskithurDoesNotTriggerWhenItBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Groffskithur").graveyard("Groffskithur#dead"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Groffskithur", "Grizzly Bears"));

        assertThat(game.permanent("Groffskithur")).isBlocking();
        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Groffskithur#dead");
    }

    // ---------------------------------------------------------------- Banshee's Blade

    @CardTest("Banshee's Blade")
    @Rule({"702.19b", "510.2", "603.2c"})
    void bansheesBladeGetsOneCounterWhenATramplerDamagesABlockerAndAPlayerAtOnce(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hill Giant")
                                .attached("Banshee's Blade", "Hill Giant")
                                .attached("Vorrac Battlehorns", "Hill Giant"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Hill Giant")).has("trample").hasPowerToughness(3, 3);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", "Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE, assigning("Hill Giant", to("Eager Cadet", 1), to("Bob", 2)));
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.stack()).containsExactly("ability of Banshee's Blade");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Banshee's Blade")).hasCounters(1, CHARGE);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(4, 4);
    }
}
