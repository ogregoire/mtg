package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.producing;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.spending;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** The cards of Mirrodin with imprint: they exile a card, and another of their abilities refers to it. */
class MirrodinImprintTest {
    private static final String SIX = "{C}{C}{C}{C}{C}{C}";
    private static final String TWELVE = SIX + SIX;

    // Duplicant

    @CardTest("Duplicant")
    @Rule({"607.2a", "613.1d", "613.4b"})
    void duplicantTakesPowerToughnessAndTypesOfTheExiledCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Duplicant").mana(SIX))
                .player(BOB, p -> p.battlefield("Air Elemental"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Duplicant");
        game.resolve(targeting("Air Elemental"));
        assertThat(game.stack()).containsExactly("ability of Duplicant");
        assertThat(game.permanent("Duplicant"))
                .hasPowerToughness(2, 4)
                .hasExactTypes("artifact", "creature", "shapeshifter");
        assertThat(game.battlefield(BOB)).containsExactly("Air Elemental");

        game.resolve(accepting());

        assertThat(game.battlefield(BOB)).isEmpty();
        assertThat(game.exile(BOB)).containsExactly("Air Elemental");
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.permanent("Duplicant"))
                .hasPowerToughness(4, 4)
                .hasExactTypes("artifact", "creature", "elemental", "shapeshifter")
                .hasExactColors()
                .doesNotHave("flying")
                .isControlledBy(ALICE);
    }

    @CardTest("Duplicant")
    @Rule("603.5")
    void duplicantMayLeaveTheTargetAlone(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Duplicant").mana(SIX))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Duplicant");
        game.resolve(targeting("Hill Giant"));
        game.resolve(declining());

        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant");
        assertThat(game.exile(BOB)).isEmpty();
        assertThat(game.permanent("Duplicant"))
                .hasPowerToughness(2, 4)
                .hasExactTypes("artifact", "creature", "shapeshifter");
    }

    @CardTest("Duplicant")
    @Rule({"111.1", "115.1"})
    void duplicantCannotTargetATokenButCanTargetItself(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Duplicant").mana(SIX))
                .player(BOB, p -> p.hand("Raise the Alarm").battlefield("2 Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Raise the Alarm", paying("2 Plains"));
        game.resolve();
        game.cast(ALICE, "Duplicant");

        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Soldier Token")));
        game.resolve(targeting("Duplicant"));
        game.resolve(accepting());

        assertThat(game.battlefield(ALICE)).isEmpty();
        assertThat(game.exile(ALICE)).containsExactly("Duplicant");
        assertThat(game.battlefield(BOB))
                .containsExactlyInAnyOrder("Plains", "Plains", "Soldier Token", "Soldier Token");
    }

    @CardTest("Duplicant")
    @Rule({"613.4b", "613.4c", "613.1f"})
    void duplicantIsAffectedLikeACreatureOfItsNewTypes(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Duplicant").mana(SIX))
                .player(BOB, p -> p.battlefield("Goblin King", "Goblin Raider"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Duplicant");
        game.resolve(targeting("Goblin Raider"));
        assertThat(game.permanent("Duplicant")).hasPowerToughness(2, 4).doesNotHave("mountainwalk");
        game.resolve(accepting());

        assertThat(game.permanent("Duplicant"))
                .hasPowerToughness(3, 3)
                .hasExactTypes("artifact", "creature", "goblin", "warrior", "shapeshifter")
                .has("mountainwalk");
        assertThat(game.permanent("Goblin King")).hasPowerToughness(2, 2);
    }

    @CardTest("Duplicant")
    @Rule({"604.3", "109.5", "613.4a"})
    void duplicantFollowsACharacteristicDefiningAbilityOfTheExiledCard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Duplicant", "Forest").mana(SIX))
                .player(BOB, p -> p.battlefield("Maro").hand("3 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Maro")).hasPowerToughness(3, 3);
        game.cast(ALICE, "Duplicant");
        game.resolve(targeting("Maro"));
        game.resolve(accepting());

        assertThat(game.exile(BOB)).containsExactly("Maro");
        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.permanent("Duplicant"))
                .hasPowerToughness(3, 3)
                .hasExactTypes("artifact", "creature", "elemental", "shapeshifter");

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.hand(BOB)).hasSize(4);
        assertThat(game.permanent("Duplicant")).hasPowerToughness(4, 4);
    }

    @CardTest("Duplicant")
    @Rule({"607.2a", "400.7"})
    void duplicantIgnoresAnExiledCardThatIsNotACreatureCard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Duplicant").battlefield("6 Plains"))
                .player(BOB, p -> p.battlefield("Stalking Stones").mana(SIX))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.activate(BOB, "Stalking Stones: 2");
        game.resolve();
        assertThat(game.permanent("Stalking Stones"))
                .hasPowerToughness(3, 3)
                .hasExactTypes("land", "artifact", "creature", "elemental");

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, "Duplicant", paying("6 Plains"));
        game.resolve(targeting("Stalking Stones"));
        game.resolve(accepting());

        assertThat(game.exile(BOB)).containsExactly("Stalking Stones");
        assertThat(game.permanent("Duplicant"))
                .hasPowerToughness(2, 4)
                .hasExactTypes("artifact", "creature", "shapeshifter");
    }

    @CardTest("Duplicant")
    @Rule("607.2a")
    void duplicantUsesOnlyTheCardItExiledItself(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Duplicant#first", "Duplicant#second").mana(TWELVE))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Duplicant#first");
        game.resolve(targeting("Hill Giant"));
        game.resolve(accepting());
        game.cast(ALICE, "Duplicant#second");
        game.resolve(targeting("Grizzly Bears"));
        game.resolve(accepting());

        assertThat(game.exile(BOB)).containsExactlyInAnyOrder("Hill Giant", "Grizzly Bears");
        assertThat(game.permanent("Duplicant#first"))
                .hasPowerToughness(3, 3)
                .hasExactTypes("artifact", "creature", "giant", "shapeshifter");
        assertThat(game.permanent("Duplicant#second"))
                .hasPowerToughness(2, 2)
                .hasExactTypes("artifact", "creature", "bear", "shapeshifter");
    }

    @CardTest("Duplicant")
    @Rule({"400.7", "607.2a"})
    void duplicantForgetsTheExiledCardWhenItComesBack(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Duplicant").mana(TWELVE))
                .player(
                        BOB,
                        p -> p.battlefield("Hill Giant", "Grizzly Bears", "Island")
                                .hand("Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Duplicant");
        game.resolve(targeting("Hill Giant"));
        game.resolve(accepting());
        assertThat(game.permanent("Duplicant")).hasPowerToughness(3, 3);

        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Duplicant"));
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Duplicant");
        assertThat(game.exile(BOB)).containsExactly("Hill Giant");

        game.cast(ALICE, "Duplicant");
        game.resolve(targeting("Grizzly Bears"));
        game.resolve(declining());

        assertThat(game.exile(BOB)).containsExactly("Hill Giant");
        assertThat(game.permanent("Duplicant"))
                .hasPowerToughness(2, 4)
                .hasExactTypes("artifact", "creature", "shapeshifter");
    }

    // Isochron Scepter

    @CardTest("Isochron Scepter")
    @Rule({"707.12", "608.2g", "704.5e", "607.2a"})
    void scepterCastsACopyOfTheExiledCardForFreeEachTime(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Isochron Scepter", "Shock").mana("{C}{C}").battlefield("2 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Isochron Scepter");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Isochron Scepter");
        game.resolve(accepting(), choosing("Shock"));
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.exile(ALICE)).containsExactly("Shock");

        game.activate(ALICE, "Isochron Scepter", paying("2 Plains"));
        assertThat(game.permanent("Isochron Scepter")).isTapped();
        game.resolve(accepting(), accepting(), targeting(BOB));

        assertThat(game.stack()).containsExactly("Shock");
        assertThat(game.exile(ALICE)).containsExactly("Shock");
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.exile(ALICE)).containsExactly("Shock");
        game.assertIllegal("already tapped", () -> game.activate(ALICE, "Isochron Scepter", paying("2 Plains")));

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, "Isochron Scepter", paying("2 Plains"));
        game.resolve(accepting(), accepting(), targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.exile(ALICE)).containsExactly("Shock");
    }

    @CardTest("Isochron Scepter")
    @Rule({"202.3", "300.1"})
    void scepterExilesOnlyAnInstantOfManaValueTwoOrLessFromYourHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Isochron Scepter", "Volcanic Hammer", "Regress", "Grizzly Bears", "Mana Leak")
                                .mana("{C}{C}"))
                .player(BOB, p -> p.hand("Giant Growth"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Isochron Scepter");
        game.resolve();

        game.assertIllegal("cannot choose", () -> game.resolve(accepting(), choosing("Volcanic Hammer")));
        game.assertIllegal("cannot choose", () -> game.resolve(accepting(), choosing("Regress")));
        game.assertIllegal("cannot choose", () -> game.resolve(accepting(), choosing("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.resolve(accepting(), choosing("Giant Growth")));
        game.resolve(accepting(), choosing("Mana Leak"));

        assertThat(game.exile(ALICE)).containsExactly("Mana Leak");
        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Volcanic Hammer", "Regress", "Grizzly Bears");
        assertThat(game.hand(BOB)).containsExactly("Giant Growth");
    }

    @CardTest("Isochron Scepter")
    @Rule("607.2a")
    void scepterWithoutACardCopiesNothingEvenIfAnotherScepterHasOne(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Isochron Scepter#first", "Isochron Scepter#second", "Shock")
                                .mana("{C}{C}{C}{C}")
                                .battlefield("2 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Isochron Scepter#first");
        game.resolve();
        game.resolve(accepting(), choosing("Shock"));
        game.cast(ALICE, "Isochron Scepter#second");
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Isochron Scepter");
        game.resolve(declining());
        assertThat(game.stack()).isEmpty();

        game.activate(ALICE, "Isochron Scepter#second", paying("2 Plains"));
        game.resolve(accepting());

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Isochron Scepter#second")).isTapped();
        assertThat(game.permanent("Isochron Scepter#first")).isUntapped();
        assertThat(game.exile(ALICE)).containsExactly("Shock");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Isochron Scepter")
    @Rule({"107.3b", "202.3e"})
    void scepterCastsACopyWithXEqualToZero(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Isochron Scepter", "Enrage")
                                .mana("{C}{C}")
                                .battlefield("5 Mountain", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Isochron Scepter");
        game.resolve();
        game.resolve(accepting(), choosing("Enrage"));
        assertThat(game.exile(ALICE)).containsExactly("Enrage");

        game.activate(ALICE, "Isochron Scepter", paying("2 Mountain"));
        game.resolve(accepting(), accepting(), targeting("Grizzly Bears"));
        assertThat(game.stack()).containsExactly("Enrage");
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.battlefield(ALICE).stream().filter("Mountain"::equals)).hasSize(5);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    @CardTest("Isochron Scepter")
    @Rule({"118.8", "601.2f"})
    void scepterStillMakesYouPayTheAdditionalCostOfTheCopy(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Isochron Scepter", "Shrapnel Blast")
                                .mana("{C}{C}")
                                .battlefield("2 Plains", "Ornithopter"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Isochron Scepter");
        game.resolve();
        game.resolve(accepting(), choosing("Shrapnel Blast"));

        game.activate(ALICE, "Isochron Scepter", paying("2 Plains"));
        game.resolve(accepting(), accepting(), sacrificing("Ornithopter"), targeting(BOB));
        assertThat(game.stack()).containsExactly("Shrapnel Blast");
        assertThat(game.graveyard(ALICE)).containsExactly("Ornithopter");
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(15);
        assertThat(game.graveyard(ALICE)).containsExactly("Ornithopter");
        assertThat(game.exile(ALICE)).containsExactly("Shrapnel Blast");
        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder("Isochron Scepter", "Plains", "Plains");
    }

    @CardTest("Isochron Scepter")
    @Rule("704.5e")
    void scepterLetsYouNotCopyOrNotCast(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Isochron Scepter#first", "Isochron Scepter#second", "2 Shock")
                                .mana("{C}{C}{C}{C}")
                                .battlefield("4 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Isochron Scepter#first");
        game.resolve();
        game.resolve(accepting(), choosing("Shock"));
        game.cast(ALICE, "Isochron Scepter#second");
        game.resolve();
        game.resolve(accepting(), choosing("Shock"));
        assertThat(game.exile(ALICE)).containsExactly("Shock", "Shock");

        game.activate(ALICE, "Isochron Scepter#first", paying("2 Plains"));
        game.resolve(declining());
        assertThat(game.stack()).isEmpty();
        assertThat(game.exile(ALICE)).containsExactly("Shock", "Shock");

        game.activate(ALICE, "Isochron Scepter#second", paying("2 Plains"));
        game.resolve(accepting(), declining());
        assertThat(game.stack()).isEmpty();
        assertThat(game.exile(ALICE)).containsExactly("Shock", "Shock");
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Isochron Scepter")
    @Rule({"113.7a", "607.2a"})
    void scepterStillCopiesAfterItLeftTheBattlefieldInResponse(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Isochron Scepter", "Shock").mana("{C}{C}").battlefield("2 Plains"))
                .player(BOB, p -> p.hand("Shatter").battlefield("2 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Isochron Scepter");
        game.resolve();
        game.resolve(accepting(), choosing("Shock"));
        game.activate(ALICE, "Isochron Scepter", paying("2 Plains"));
        game.pass();
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Isochron Scepter"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Isochron Scepter");
        assertThat(game.stack()).containsExactly("ability of Isochron Scepter");

        game.resolve(accepting(), accepting(), targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.exile(ALICE)).containsExactly("Shock");
        assertThat(game.graveyard(ALICE)).containsExactly("Isochron Scepter");
    }

    // Soul Foundry

    @CardTest(table = """
            Soul Foundry | Ornithopter   | 0
            Soul Foundry | Grizzly Bears | 2
            Soul Foundry | Hill Giant    | 4
            """)
    @Rule({"107.3c", "202.3", "607.2a"})
    void foundryCostsTheManaValueOfTheExiledCard(Scenario scenario, String card, String creature, int manaValue) {
        var game = scenario.player(
                        ALICE, p -> p.hand(card, creature).mana("{C}{C}{C}{C}" + "{C}".repeat(manaValue + 1)))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card, spending("{C}{C}{C}{C}"));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of " + card);
        game.resolve(accepting(), choosing(creature));
        assertThat(game.exile(ALICE)).containsExactly(creature);
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactly(card);

        game.activate(ALICE, card);
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
        assertThat(game.permanent(card)).isTapped();
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder(card, creature);
        assertThat(game.permanent(creature)).isControlledBy(ALICE).isUntapped();
        assertThat(game.exile(ALICE)).containsExactly(creature);
        assertThat(game.battlefield(BOB)).isEmpty();
    }

    @CardTest("Soul Foundry")
    @Rule({"107.3c", "118.3"})
    void foundryCannotBeActivatedForLessThanTheManaValue(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Soul Foundry", "Hill Giant")
                                .mana("{C}{C}{C}{C}")
                                .battlefield("4 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Soul Foundry");
        game.resolve();
        game.resolve(accepting(), choosing("Hill Giant"));

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Soul Foundry", paying("3 Plains")));
        game.activate(ALICE, "Soul Foundry", paying("4 Plains"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
    }

    @CardTest("Soul Foundry")
    @Rule({"707.2", "111.3", "704.5d"})
    void foundryTokenIsACopyOfTheCardAndCeasesToExistOutsideTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Soul Foundry", "Grizzly Bears").mana(SIX))
                .player(BOB, p -> p.hand("Unsummon").battlefield("Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Soul Foundry");
        game.resolve();
        game.resolve(accepting(), choosing("Grizzly Bears"));
        game.activate(ALICE, "Soul Foundry");
        game.resolve();

        assertThat(game.permanent("Grizzly Bears"))
                .hasPowerToughness(2, 2)
                .hasExactColors("green")
                .hasExactTypes("creature", "bear")
                .hasNoAbilities()
                .isControlledBy(ALICE);

        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Soul Foundry");
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).isEmpty();
        assertThat(game.exile(ALICE)).containsExactly("Grizzly Bears");
    }

    @CardTest("Soul Foundry")
    @Rule({"707.2", "603.6a"})
    void foundryTokenHasTheAbilitiesOfTheCard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Soul Foundry", "Merchant of Secrets")
                                .mana("{C}{C}{C}{C}{C}{C}{C}")
                                .library("Forest", "Swamp"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Soul Foundry");
        game.resolve();
        game.resolve(accepting(), choosing("Merchant of Secrets"));
        game.activate(ALICE, "Soul Foundry");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.stack()).containsExactly("ability of Merchant of Secrets");
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.permanent("Merchant of Secrets"))
                .hasPowerToughness(1, 1)
                .hasExactColors("blue")
                .hasExactTypes("creature", "human", "wizard");
    }

    @CardTest("Soul Foundry")
    @Rule({"607.2a", "111.3"})
    void foundryMakesAnotherTokenEachTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Soul Foundry", "Grizzly Bears").mana(SIX).battlefield("2 Plains"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Soul Foundry");
        game.resolve();
        game.resolve(accepting(), choosing("Grizzly Bears"));
        game.activate(ALICE, "Soul Foundry");
        game.resolve();
        game.assertIllegal("already tapped", () -> game.activate(ALICE, "Soul Foundry", paying("2 Plains")));

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.activate(ALICE, "Soul Foundry", paying("2 Plains"));
        game.resolve();

        assertThat(game.battlefield(ALICE))
                .containsExactlyInAnyOrder("Soul Foundry", "Plains", "Plains", "Grizzly Bears", "Grizzly Bears");
        assertThat(game.exile(ALICE)).containsExactly("Grizzly Bears");
    }

    @CardTest("Soul Foundry")
    @Rule("603.5")
    void foundryExilesOnlyACreatureCardFromYourHandAndOnlyIfYouWant(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Soul Foundry", "Shock", "Forest", "Grizzly Bears")
                                .mana("{C}{C}{C}{C}"))
                .player(BOB, p -> p.hand("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Soul Foundry");
        game.resolve();

        game.assertIllegal("cannot choose", () -> game.resolve(accepting(), choosing("Shock")));
        game.assertIllegal("cannot choose", () -> game.resolve(accepting(), choosing("Forest")));
        game.assertIllegal("cannot choose", () -> game.resolve(accepting(), choosing("Hill Giant")));
        game.resolve(declining());

        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Shock", "Forest", "Grizzly Bears");
        assertThat(game.battlefield(ALICE)).containsExactly("Soul Foundry");
    }

    // Mirror Golem

    @CardTest("Mirror Golem")
    @Rule({"702.16b", "702.16f", "607.2a"})
    void golemHasProtectionFromCreaturesAfterExilingACreatureCard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mirror Golem").mana(SIX).battlefield("Eager Cadet"))
                .player(
                        BOB,
                        p -> p.graveyard("Hill Giant")
                                .battlefield("Grizzly Bears", "Anaba Shaman", "2 Mountain")
                                .hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mirror Golem");
        game.resolve(targeting("Hill Giant"));
        game.resolve(accepting());

        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.exile(BOB)).containsExactly("Hill Giant");
        assertThat(game.permanent("Mirror Golem"))
                .hasPowerToughness(3, 4)
                .hasExactTypes("artifact", "creature", "golem");

        game.pass();
        game.assertIllegal(
                "cannot choose",
                () -> game.activate(BOB, "Anaba Shaman", paying("Mountain"), targeting("Mirror Golem")));
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Mirror Golem"));
        game.resolve();
        assertThat(game.permanent("Mirror Golem")).hasDamage(2);

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Mirror Golem", "Eager Cadet"));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Mirror Golem")));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(16);
    }

    @CardTest("Mirror Golem")
    @Rule("702.16e")
    void golemTakesNoDamageFromCreaturesAfterExilingACreatureCard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mirror Golem").mana(SIX).graveyard("Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mirror Golem");
        game.resolve(targeting("Grizzly Bears"));
        game.resolve(accepting());
        assertThat(game.exile(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.graveyard(ALICE)).isEmpty();

        game.advanceTo(BOB, DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Mirror Golem", "Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.permanent("Mirror Golem")).hasDamage(0);
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Mirror Golem")
    @Rule({"702.16b", "702.16a"})
    void golemHasProtectionFromInstantsOnlyAfterExilingAnInstantCard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mirror Golem").mana(SIX))
                .player(
                        BOB,
                        p -> p.graveyard("Shock")
                                .battlefield("3 Mountain", "Grizzly Bears")
                                .hand("Lightning Bolt", "Volcanic Hammer"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mirror Golem");
        game.resolve(targeting("Shock"));
        game.resolve(accepting());
        assertThat(game.exile(BOB)).containsExactly("Shock");

        game.pass();
        game.assertIllegal(
                "cannot choose", () -> game.cast(BOB, "Lightning Bolt", paying("Mountain"), targeting("Mirror Golem")));

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Volcanic Hammer", paying("2 Mountain"), targeting("Mirror Golem"));
        game.resolve();
        assertThat(game.permanent("Mirror Golem")).hasDamage(3);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Mirror Golem", "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.graveyard(BOB)).contains("Grizzly Bears");
        assertThat(game.graveyard(ALICE)).containsExactly("Mirror Golem");
    }

    @CardTest("Mirror Golem")
    @Rule({"702.16b", "702.16d", "702.16g"})
    void golemHasProtectionFromEachTypeOfAnArtifactCreatureCard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mirror Golem").mana(SIX).battlefield("Bonesplitter", "Plains"))
                .player(
                        BOB,
                        p -> p.graveyard("Ornithopter")
                                .battlefield("Rod of Ruin", "Anaba Shaman", "5 Mountain")
                                .hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mirror Golem");
        game.resolve(targeting("Ornithopter"));
        game.resolve(accepting());
        assertThat(game.exile(BOB)).containsExactly("Ornithopter");

        game.assertIllegal(
                "no legal targets",
                () -> game.activate(ALICE, "Bonesplitter", paying("Plains"), targeting("Mirror Golem")));
        game.pass();
        game.assertIllegal(
                "cannot choose",
                () -> game.activate(BOB, "Rod of Ruin", paying("3 Mountain"), targeting("Mirror Golem")));
        game.assertIllegal(
                "cannot choose",
                () -> game.activate(BOB, "Anaba Shaman", paying("Mountain"), targeting("Mirror Golem")));
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Mirror Golem"));
        game.resolve();
        assertThat(game.permanent("Mirror Golem")).hasDamage(2);
    }

    @CardTest("Mirror Golem")
    @Rule("603.5")
    void golemWithoutAnExiledCardHasNoProtection(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Mirror Golem").mana(SIX).graveyard("Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Anaba Shaman", "4 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mirror Golem");
        game.resolve(targeting("Grizzly Bears"));
        game.resolve(declining());
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.exile(ALICE)).isEmpty();

        game.pass();
        game.activate(BOB, "Anaba Shaman", paying("Mountain"), targeting("Mirror Golem"));
        game.resolve();
        game.pass();
        game.activate(BOB, "Rod of Ruin", paying("3 Mountain"), targeting("Mirror Golem"));
        game.resolve();
        assertThat(game.permanent("Mirror Golem")).hasDamage(2);
    }

    @CardTest("Mirror Golem")
    @Rule("607.2a")
    void golemUsesOnlyTheCardItExiledItself(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Mirror Golem#first", "Mirror Golem#second").mana(TWELVE))
                .player(
                        BOB,
                        p -> p.graveyard("Shock", "Hill Giant")
                                .battlefield("Mountain")
                                .hand("Lightning Bolt"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mirror Golem#first");
        game.resolve(targeting("Shock"));
        game.resolve(accepting());
        game.cast(ALICE, "Mirror Golem#second");
        game.resolve(targeting("Hill Giant"));
        game.resolve(accepting());

        game.pass();
        game.assertIllegal(
                "cannot choose",
                () -> game.cast(BOB, "Lightning Bolt", paying("Mountain"), targeting("Mirror Golem#first")));
        game.cast(BOB, "Lightning Bolt", paying("Mountain"), targeting("Mirror Golem#second"));
        game.resolve();
        assertThat(game.permanent("Mirror Golem#second")).hasDamage(3);
        assertThat(game.permanent("Mirror Golem#first")).hasDamage(0);
    }

    // Mourner's Shield

    @CardTest("Mourner's Shield")
    @Rule({"615.1a", "609.7a", "514.2", "607.2a"})
    void shieldPreventsAllDamageOfTheChosenSourceUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Mourner's Shield").mana("{C}{C}{C}{C}").battlefield("4 Plains"))
                .player(BOB, p -> p.graveyard("Shock").battlefield("Orcish Artillery"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mourner's Shield");
        game.resolve(targeting("Shock"));
        assertThat(game.stack()).containsExactly("ability of Mourner's Shield");
        game.resolve(accepting());
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.exile(BOB)).containsExactly("Shock");

        game.activate(ALICE, "Mourner's Shield", paying("2 Plains"));
        assertThat(game.permanent("Mourner's Shield")).isTapped();
        game.resolve(choosing("Orcish Artillery"));
        game.pass();
        game.activate(BOB, "Orcish Artillery", targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.activate(BOB, "Orcish Artillery", targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(17);
    }

    @CardTest("Mourner's Shield")
    @Rule({"609.7a", "105.2"})
    void shieldChoosesOnlyASourceThatSharesAColorAndLeavesTheOthers(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Mourner's Shield").mana("{C}{C}{C}{C}").battlefield("2 Plains"))
                .player(BOB, p -> p.graveyard("Shock").battlefield("Hill Giant", "Trained Armodon", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mourner's Shield");
        game.resolve(targeting("Shock"));
        game.resolve(accepting());

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.pass();
        game.activate(ALICE, "Mourner's Shield", paying("2 Plains"));
        game.assertIllegal("cannot choose", () -> game.resolve(choosing("Trained Armodon")));
        game.assertIllegal("cannot choose", () -> game.resolve(choosing("Rod of Ruin")));
        game.assertIllegal("cannot choose", () -> game.resolve(choosing("Plains")));
        game.resolve(choosing("Hill Giant"));

        game.advanceTo(COMBAT_DAMAGE, attacking("Hill Giant", "Trained Armodon"));
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    @CardTest("Mourner's Shield")
    @Rule("609.7b")
    void shieldFailsIfTheSourceNoLongerSharesAColor(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Mourner's Shield").mana("{C}{C}{C}{C}").battlefield("2 Plains"))
                .player(BOB, p -> p.graveyard("Shock").battlefield("Hill Giant", "Distorting Lens"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mourner's Shield");
        game.resolve(targeting("Shock"));
        game.resolve(accepting());

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.pass();
        game.activate(ALICE, "Mourner's Shield", paying("2 Plains"));
        game.resolve(choosing("Hill Giant"));
        game.activate(BOB, "Distorting Lens", targeting("Hill Giant"));
        game.resolve(choosing("blue"));

        game.advanceTo(COMBAT_DAMAGE, attacking("Hill Giant"));
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    @CardTest("Mourner's Shield")
    @Rule({"609.7a", "615.6"})
    void shieldCanChooseASpellAndDoesNotStopAnotherSource(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Mourner's Shield")
                                .mana("{C}{C}{C}{C}")
                                .battlefield("2 Plains")
                                .graveyard("Goblin Raider"))
                .player(BOB, p -> p.hand("Lava Axe", "Shock").battlefield("6 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mourner's Shield");
        game.resolve(targeting("Goblin Raider"));
        game.resolve(accepting());
        assertThat(game.exile(ALICE)).containsExactly("Goblin Raider");

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Lava Axe", paying("5 Mountain"), targeting(ALICE));
        game.pass();
        game.activate(ALICE, "Mourner's Shield", paying("2 Plains"));
        game.resolve(choosing("Lava Axe"));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactly("Lava Axe");

        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Mourner's Shield")
    @Rule({"105.2c", "609.7a"})
    void shieldWithAColorlessCardPreventsNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Mourner's Shield").mana("{C}{C}{C}{C}").battlefield("2 Plains"))
                .player(BOB, p -> p.graveyard("Ornithopter").battlefield("Hill Giant", "Phyrexian Hulk"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mourner's Shield");
        game.resolve(targeting("Ornithopter"));
        game.resolve(accepting());
        assertThat(game.exile(BOB)).containsExactly("Ornithopter");

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.pass();
        game.activate(ALICE, "Mourner's Shield", paying("2 Plains"));
        game.resolve();

        game.advanceTo(COMBAT_DAMAGE, attacking("Hill Giant", "Phyrexian Hulk"));
        assertThat(game.life(ALICE)).isEqualTo(12);
    }

    @CardTest("Mourner's Shield")
    @Rule({"603.5", "607.2a"})
    void shieldWithoutAnExiledCardPreventsNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Mourner's Shield").mana("{C}{C}{C}{C}").battlefield("2 Plains"))
                .player(BOB, p -> p.graveyard("Shock").battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Mourner's Shield");
        game.resolve(targeting("Shock"));
        game.resolve(declining());
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
        assertThat(game.exile(BOB)).isEmpty();

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.pass();
        game.activate(ALICE, "Mourner's Shield", paying("2 Plains"));
        game.resolve();

        game.advanceTo(COMBAT_DAMAGE, attacking("Hill Giant"));
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    // Extraplanar Lens

    @CardTest("Extraplanar Lens")
    @Rule({"106.12a", "605.1b", "605.4a", "607.2a"})
    void lensAddsOneManaWhenALandWithTheSameNameIsTappedForMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Extraplanar Lens").mana("{C}{C}{C}").battlefield("2 Forest", "Plains"))
                .player(BOB, p -> p.battlefield("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Extraplanar Lens");
        game.assertIllegal("cannot choose", () -> game.resolve(targeting("Mountain")));
        game.resolve(targeting("Forest"));
        assertThat(game.stack()).containsExactly("ability of Extraplanar Lens");
        game.resolve(accepting());
        assertThat(game.exile(ALICE)).containsExactly("Forest");
        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder("Extraplanar Lens", "Forest", "Plains");
        assertThat(game.mana(ALICE)).isEmpty();

        game.activate(ALICE, "Plains");
        assertThat(game.mana(ALICE)).isEqualTo("{W}");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.mana(ALICE)).isEmpty();
        game.activate(ALICE, "Forest");
        assertThat(game.mana(ALICE)).isEqualTo("{G}{G}");
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Forest")).isTapped();
        assertThat(game.permanent("Extraplanar Lens")).isUntapped();
    }

    @CardTest("Extraplanar Lens")
    @Rule("106.12a")
    void lensGivesTheManaToTheControllerOfTheLandWhoeverThatIs(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Extraplanar Lens").mana("{C}{C}{C}").battlefield("Forest"))
                .player(BOB, p -> p.battlefield("Forest#bob"))
                .player(CAROL, p -> p.battlefield("Forest#carol"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Extraplanar Lens");
        game.resolve(targeting("Forest"));
        game.resolve(accepting());
        assertThat(game.battlefield(ALICE)).containsExactly("Extraplanar Lens");

        game.pass();
        game.activate(BOB, "Forest#bob");
        assertThat(game.mana(BOB)).isEqualTo("{G}{G}");
        game.pass();
        game.activate(CAROL, "Forest#carol");
        assertThat(game.mana(CAROL)).isEqualTo("{G}{G}");
        assertThat(game.mana(ALICE)).isEmpty();
    }

    @CardTest("Extraplanar Lens")
    @Rule({"106.1b", "106.12a"})
    void lensAddsColorlessManaForALandThatProducedColorlessMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Extraplanar Lens")
                                .mana("{U}{U}{U}")
                                .battlefield("Urza's Mine", "Urza's Power Plant", "2 Urza's Tower"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Extraplanar Lens");
        game.resolve(targeting("Urza's Tower"));
        game.resolve(accepting());
        assertThat(game.exile(ALICE)).containsExactly("Urza's Tower");

        game.activate(ALICE, "Urza's Tower");
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}{C}{C}");
        game.activate(ALICE, "Urza's Mine");
        assertThat(game.mana(ALICE)).isEqualTo("{C}{C}{C}{C}{C}{C}");
    }

    @CardTest("Extraplanar Lens")
    @Rule({"106.12a", "106.1b"})
    void lensAddsManaOfTheTypeThatTheLandProduced(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Extraplanar Lens").mana("{C}{C}{C}").battlefield("2 City of Brass"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Extraplanar Lens");
        game.resolve(targeting("City of Brass"));
        game.resolve(accepting());

        game.activate(ALICE, "City of Brass", producing("red"));
        assertThat(game.mana(ALICE)).isEqualTo("{R}{R}");
        assertThat(game.stack()).containsExactly("ability of City of Brass");
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(19);
    }

    @CardTest("Extraplanar Lens")
    @Rule({"601.2g", "605.4a"})
    void lensManaPaysForASpell(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Extraplanar Lens", "Grizzly Bears")
                                .mana("{C}{C}{C}")
                                .battlefield("2 Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Extraplanar Lens");
        game.resolve(targeting("Forest"));
        game.resolve(accepting());

        game.cast(ALICE, "Grizzly Bears", paying("Forest"));

        assertThat(game.stack()).containsExactly("Grizzly Bears");
        assertThat(game.mana(ALICE)).isEmpty();
    }

    @CardTest("Extraplanar Lens")
    @Rule("607.2a")
    void lensUsesOnlyTheCardItExiledItself(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Extraplanar Lens#first", "Extraplanar Lens#second")
                                .mana(SIX)
                                .battlefield("2 Forest", "2 Island"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Extraplanar Lens#first");
        game.resolve(targeting("Forest"));
        game.resolve(accepting());
        game.cast(ALICE, "Extraplanar Lens#second");
        game.resolve(targeting("Island"));
        game.resolve(accepting());
        assertThat(game.exile(ALICE)).containsExactlyInAnyOrder("Forest", "Island");

        game.activate(ALICE, "Forest");
        assertThat(game.mana(ALICE)).isEqualTo("{G}{G}");
        game.advanceTo(POSTCOMBAT_MAIN);
        game.activate(ALICE, "Island");
        assertThat(game.mana(ALICE)).isEqualTo("{U}{U}");
    }

    @CardTest("Extraplanar Lens")
    @Rule({"113.6", "400.7"})
    void lensStopsWhenItLeavesTheBattlefieldAndTheLandStaysExiled(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Extraplanar Lens").mana("{C}{C}{C}").battlefield("2 Forest"))
                .player(BOB, p -> p.hand("Shatter").battlefield("2 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Extraplanar Lens");
        game.resolve(targeting("Forest"));
        game.resolve(accepting());
        game.pass();
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Extraplanar Lens"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Extraplanar Lens");
        assertThat(game.exile(ALICE)).containsExactly("Forest");

        game.activate(ALICE, "Forest");
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
    }

    @CardTest("Extraplanar Lens")
    @Rule("603.5")
    void lensWithoutAnExiledLandAddsNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Extraplanar Lens").mana("{C}{C}{C}").battlefield("2 Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Extraplanar Lens");
        game.resolve(targeting("Forest"));
        game.resolve(declining());
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder("Extraplanar Lens", "Forest", "Forest");

        game.activate(ALICE, "Forest");
        assertThat(game.mana(ALICE)).isEqualTo("{G}");
    }

    // Thought Prison

    @CardTest("Thought Prison")
    @Rule({"701.20a", "607.2a"})
    void prisonExilesANonlandCardFromTheRevealedHand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Thought Prison", "Shock").mana("{C}{C}{C}{C}{C}"))
                .player(BOB, p -> p.hand("Hill Giant", "Mountain", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thought Prison");
        game.resolve(targeting(BOB));
        assertThat(game.stack()).containsExactly("ability of Thought Prison");

        game.assertIllegal("cannot choose", () -> game.resolve(accepting(), choosing("Mountain")));
        game.assertIllegal("cannot choose", () -> game.resolve(accepting(), choosing("Shock")));
        game.resolve(accepting(), choosing("Hill Giant"));

        assertThat(game.exile(BOB)).containsExactly("Hill Giant");
        assertThat(game.hand(BOB)).containsExactlyInAnyOrder("Mountain", "Grizzly Bears");
        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest(table = """
            Thought Prison | Goblin Raider | 2 Mountain       | 2
            Thought Prison | Jayemdae Tome | 4 Mountain       | 2
            Thought Prison | Hill Giant    | 4 Mountain       | 2
            Thought Prison | Grizzly Bears | Mountain, Forest | 0
            """)
    @Rule({"603.2", "105.2", "202.3"})
    void prisonDealsTwoDamageForASpellThatSharesAColorOrAManaValue(
            Scenario scenario, String card, String spell, String lands, int damage) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana("{C}{C}{C}{C}{C}"))
                .player(BOB, p -> p.hand("Hill Giant", spell).battlefield("4 Mountain", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve(targeting(BOB));
        game.resolve(accepting(), choosing("Hill Giant"));
        assertThat(game.exile(BOB)).containsExactly("Hill Giant");

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, spell, paying(lands.split(", ")));

        if (damage > 0) {
            assertThat(game.stack()).containsExactly("ability of " + card, spell);
            assertThat(game.life(BOB)).isEqualTo(20);
            game.resolve();
        }
        assertThat(game.stack()).containsExactly(spell);
        assertThat(game.life(BOB)).isEqualTo(20 - damage);
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20 - damage);
    }

    @CardTest("Thought Prison")
    @Rule("603.2")
    void prisonAlsoDamagesItsControllerAndTheOwnerOfTheCardIsNotConcerned(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Thought Prison", "Goblin Raider").mana("{C}{C}{C}{C}{C}{R}{R}"))
                .player(BOB, p -> p.hand("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thought Prison", spending("{C}{C}{C}{C}{C}"));
        game.resolve(targeting(BOB));
        game.resolve(accepting(), choosing("Hill Giant"));

        game.cast(ALICE, "Goblin Raider");
        assertThat(game.stack()).containsExactly("ability of Thought Prison", "Goblin Raider");
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Thought Prison")
    @Rule({"105.2c", "202.3", "305.1"})
    void prisonWithAColorlessCardSeesOnlyTheManaValue(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Thought Prison").mana("{C}{C}{C}{C}{C}"))
                .player(
                        BOB,
                        p -> p.hand("Ornithopter", "Spellbook", "Phyrexian Hulk", "Mountain")
                                .battlefield("6 Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thought Prison");
        game.resolve(targeting(BOB));
        game.resolve(accepting(), choosing("Ornithopter"));
        assertThat(game.exile(BOB)).containsExactly("Ornithopter");

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.play(BOB, "Mountain");
        assertThat(game.stack()).isEmpty();
        game.cast(BOB, "Phyrexian Hulk", paying("6 Swamp"));
        assertThat(game.stack()).containsExactly("Phyrexian Hulk");
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(20);

        game.cast(BOB, "Spellbook");
        assertThat(game.stack()).containsExactly("ability of Thought Prison", "Spellbook");
        game.resolveStack();
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Thought Prison")
    @Rule({"603.5", "607.2a"})
    void prisonWithoutAnExiledCardDamagesNobody(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Thought Prison").mana("{C}{C}{C}{C}{C}"))
                .player(BOB, p -> p.hand("Hill Giant", "Spellbook").battlefield("4 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thought Prison");
        game.resolve(targeting(BOB));
        game.resolve(declining());
        assertThat(game.exile(BOB)).isEmpty();
        assertThat(game.hand(BOB)).containsExactlyInAnyOrder("Hill Giant", "Spellbook");

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Spellbook");
        assertThat(game.stack()).containsExactly("Spellbook");
        game.resolve();
        game.cast(BOB, "Hill Giant", paying("4 Mountain"));
        assertThat(game.stack()).containsExactly("Hill Giant");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Thought Prison")
    @Rule({"707.12", "603.2"})
    void prisonSeesTheCopyThatIsochronScepterCasts(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Thought Prison", "Isochron Scepter", "Shock")
                                .mana("{C}{C}{C}{C}{C}{C}{C}")
                                .battlefield("2 Plains"))
                .player(BOB, p -> p.hand("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Thought Prison");
        game.resolve(targeting(BOB));
        game.resolve(accepting(), choosing("Hill Giant"));
        game.cast(ALICE, "Isochron Scepter");
        assertThat(game.stack()).containsExactly("Isochron Scepter");
        game.resolve();
        game.resolve(accepting(), choosing("Shock"));
        assertThat(game.life(ALICE)).isEqualTo(20);

        game.activate(ALICE, "Isochron Scepter", paying("2 Plains"));
        game.resolve(accepting(), accepting(), targeting(BOB));
        assertThat(game.stack()).containsExactly("ability of Thought Prison", "Shock");
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(18);
    }
}
