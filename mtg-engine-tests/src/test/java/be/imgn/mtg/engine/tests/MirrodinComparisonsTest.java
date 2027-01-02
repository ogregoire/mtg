package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.dividing;
import static be.imgn.mtg.engine.testing.Answers.finding;
import static be.imgn.mtg.engine.testing.Answers.keeping;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.producing;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.to;
import static be.imgn.mtg.engine.testing.Answers.x;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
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
import be.imgn.mtg.engine.testing.Step;
import be.imgn.mtg.engine.testing.TestGame;
import java.util.ArrayList;
import java.util.List;

/**
 * Cards of Mirrodin that compare values or look at what happened: the lowest mana value or life total, the amount of
 * unspent mana, the damage that a creature dealt, the spells that were cast, the hand at the beginning of the turn.
 */
class MirrodinComparisonsTest {
    private static final String CANNOT_CHOOSE = "cannot choose";
    private static final String NO_LEGAL_TARGETS = "no legal targets";
    private static final String CANNOT_PAY = "cannot pay";
    private static final String CANNOT_DIVIDE = "cannot divide";
    private static final String SICK = "is new under the control";
    private static final String NOT_NOW = "time is not the right one";

    private static final String SCYTHE = "Scythe of the Wretched";
    private static final String SCYTHE_ABILITY = "ability of Scythe of the Wretched";
    private static final String GLISSA = "Glissa Sunseeker";
    private static final String SCALES = "Culling Scales";
    private static final String CROWN = "Mindstorm Crown";
    private static final String CROWN_ABILITY = "ability of Mindstorm Crown";
    private static final String LOYALTY = "Fractured Loyalty";
    private static final String LOYALTY_ABILITY = "ability of Fractured Loyalty";
    private static final String PEACEKEEPER = "Loxodon Peacekeeper";
    private static final String PEACEKEEPER_ABILITY = "ability of Loxodon Peacekeeper";
    private static final String MARCH = "March of the Machines";
    private static final String OUPHE = "Brown Ouphe";
    private static final String FORGER = "Wurmskin Forger";
    private static final String FORGER_ABILITY = "ability of Wurmskin Forger";
    private static final String REMINDER = "Grim Reminder";
    private static final String TOKEN = "Soldier Token";

    /** Names a number of lands, as in "3 Swamp", or nothing for none. */
    private static List<String> lands(int count, String land) {
        return switch (count) {
            case 0 -> List.of();
            case 1 -> List.of(land);
            default -> List.of(count + " " + land);
        };
    }

    private static String[] lands(int swamps, int mountains) {
        var all = new ArrayList<>(lands(swamps, "Swamp"));
        all.addAll(lands(mountains, "Mountain"));
        return all.toArray(String[]::new);
    }

    // ---------------------------------------------------------------- Scythe of the Wretched

    @CardTest(SCYTHE)
    @Rule({"301.5", "702.6a", "613.4c"})
    void scytheGivesTwoAndTwoAndEquipsForFour(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Hill Giant", "4 Mountain")
                                .attached(SCYTHE, "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 4);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(2, 2);

        game.assertIllegal(
                CANNOT_PAY, () -> game.activate(ALICE, SCYTHE, paying("3 Mountain"), targeting("Hill Giant")));
        game.activate(ALICE, SCYTHE, paying("4 Mountain"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.permanent(SCYTHE)).isAttachedTo("Hill Giant");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(5, 5);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest(SCYTHE)
    @Rule({"700.4", "603.6c", "110.2", "301.5"})
    void scytheReturnsACreatureThatTheEquippedCreatureKilledInCombat(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Grizzly Bears").attached(SCYTHE, "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.stack()).containsExactly(SCYTHE_ABILITY);
        assertThat(game.permanent(SCYTHE)).isAttachedTo("Grizzly Bears");

        game.resolve();
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.permanent("Eager Cadet"))
                .isControlledBy(ALICE)
                .hasPowerToughness(3, 3)
                .hasDamage(0)
                .isUntapped()
                .isNotInCombat();
        assertThat(game.permanent(SCYTHE)).isAttachedTo("Eager Cadet").isControlledBy(ALICE);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2).hasDamage(1);

        // Nothing says that it goes back.
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Eager Cadet")).isControlledBy(ALICE);
        assertThat(game.battlefield(BOB)).isEmpty();
    }

    /** The damage only marks the creature: whatever puts it into the graveyard later in the turn is enough. */
    @CardTest(SCYTHE)
    @Rule({"700.4", "608.2i"})
    void scytheReturnsADamagedCreatureThatSomethingElseKills(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Anaba Shaman", "Mountain", "2 Swamp")
                                .attached(SCYTHE, "Anaba Shaman")
                                .hand("Terror"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Anaba Shaman", paying("Mountain"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasDamage(1).isControlledBy(BOB);
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Terror", paying("2 Swamp"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.stack()).containsExactly(SCYTHE_ABILITY);

        game.resolve();
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.permanent("Hill Giant"))
                .isControlledBy(ALICE)
                .hasPowerToughness(5, 5)
                .hasDamage(0);
        assertThat(game.permanent(SCYTHE)).isAttachedTo("Hill Giant");
        assertThat(game.permanent("Anaba Shaman")).hasPowerToughness(2, 2);
    }

    /** Neither a creature that nothing damaged, nor one that another creature of the same player damaged. */
    @CardTest(SCYTHE)
    @Rule({"603.2", "700.4"})
    void scytheIgnoresACreatureThatTheEquippedCreatureDidNotDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears", "Anaba Shaman", "Mountain", "2 Swamp")
                                .attached(SCYTHE, "Grizzly Bears")
                                .hand("Terror"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Anaba Shaman", paying("Mountain"), targeting("Eager Cadet"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.stack()).isEmpty();

        game.cast(ALICE, "Terror", paying("2 Swamp"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet", "Hill Giant");
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(SCYTHE)).isAttachedTo("Grizzly Bears");
    }

    @CardTest(SCYTHE)
    @Rule({"603.2", "700.4"})
    void scytheForgetsTheDamageOfAnEarlierTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Anaba Shaman", "Mountain", "2 Swamp")
                                .attached(SCYTHE, "Anaba Shaman")
                                .hand("Terror"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Anaba Shaman", paying("Mountain"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasDamage(1);

        game.advanceTo(BOB, UPKEEP);
        game.pass();
        game.cast(ALICE, "Terror", paying("2 Swamp"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.permanent(SCYTHE)).isAttachedTo("Anaba Shaman");
    }

    /** The creature is one that the equipped creature dealt damage to, even if the Scythe was attached afterwards. */
    @CardTest(SCYTHE)
    @Rule({"700.4", "608.2i"})
    void scytheCountsTheDamageDealtBeforeItWasAttached(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(SCYTHE, "Anaba Shaman", "5 Mountain", "2 Swamp")
                                .hand("Terror"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Anaba Shaman", paying("Mountain"), targeting("Hill Giant"));
        game.resolve();
        game.activate(ALICE, SCYTHE, paying("4 Mountain"), targeting("Anaba Shaman"));
        game.resolve();
        assertThat(game.permanent(SCYTHE)).isAttachedTo("Anaba Shaman");

        game.cast(ALICE, "Terror", paying("2 Swamp"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.stack()).containsExactly(SCYTHE_ABILITY);
        game.resolve();

        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
        assertThat(game.permanent(SCYTHE)).isAttachedTo("Hill Giant");
    }

    /** The ability looks back in time, so it sees the equipped creature that died at the same time. */
    @CardTest(SCYTHE)
    @Rule({"603.10a", "510.2", "700.4"})
    void scytheReturnsACreatureThatDiesTogetherWithTheEquippedCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Grizzly Bears").attached(SCYTHE, "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Craw Wurm", "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.stack()).containsExactly(SCYTHE_ABILITY);

        game.resolve();
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Craw Wurm")).isControlledBy(ALICE).hasPowerToughness(8, 6);
        assertThat(game.permanent(SCYTHE)).isAttachedTo("Craw Wurm").isControlledBy(ALICE);
    }

    /** The ability triggers, but a token that left the battlefield cannot come back. */
    @CardTest(SCYTHE)
    @Rule({"111.7", "111.8"})
    void scytheDoesNotReturnAToken(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Anaba Shaman", "Mountain").attached(SCYTHE, "Anaba Shaman"))
                .player(BOB, p -> p.battlefield("2 Plains").hand("Raise the Alarm"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.pass();
        game.cast(BOB, "Raise the Alarm", paying("2 Plains"));
        game.resolve();
        assertThat(game.battlefield(BOB)).containsExactly("Plains", "Plains", TOKEN, TOKEN);

        game.activate(ALICE, "Anaba Shaman", paying("Mountain"), targeting(TOKEN));
        game.resolve();
        assertThat(game.battlefield(BOB)).containsExactly("Plains", "Plains", TOKEN);
        assertThat(game.stack()).containsExactly(SCYTHE_ABILITY);

        game.resolve();
        assertThat(game.battlefield(ALICE)).containsExactly("Anaba Shaman", "Mountain", SCYTHE);
        assertThat(game.battlefield(BOB)).containsExactly("Plains", "Plains", TOKEN);
        assertThat(game.graveyard(BOB)).containsExactly("Raise the Alarm");
        assertThat(game.permanent(SCYTHE)).isAttachedTo("Anaba Shaman");
    }

    /** "Under your control" is the controller of the Scythe, not of the equipped creature, nor the owner. */
    @CardTest({SCYTHE, LOYALTY})
    @Rule({"301.5d", "603.3a", "110.2"})
    void scytheReturnsTheCreatureUnderTheControlOfItsOwnController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grizzly Bears")
                                .attached(SCYTHE, "Grizzly Bears")
                                .attached(LOYALTY, "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Forest").hand("Giant Growth"))
                .player(CAROL, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.pass();
        game.cast(BOB, "Giant Growth", paying("Forest"), targeting("Grizzly Bears"));
        game.resolveStack();
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB);
        assertThat(game.permanent(SCYTHE)).isAttachedTo("Grizzly Bears").isControlledBy(ALICE);

        game.advanceTo(BOB, DECLARE_ATTACKERS, attacking(CAROL, "Grizzly Bears"));
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 4);
        game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", "Grizzly Bears"));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.graveyard(CAROL)).containsExactly("Eager Cadet");
        assertThat(game.stack()).containsExactly(SCYTHE_ABILITY);

        game.resolve();
        assertThat(game.graveyard(CAROL)).isEmpty();
        assertThat(game.permanent("Eager Cadet")).isControlledBy(ALICE).hasPowerToughness(3, 3);
        assertThat(game.permanent(SCYTHE)).isAttachedTo("Eager Cadet").isControlledBy(ALICE);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB).hasPowerToughness(2, 2);
    }

    // ---------------------------------------------------------------- Glissa Sunseeker

    @CardTest(GLISSA)
    @Rule({"702.7b", "510.4"})
    void glissaIsALegendaryThreeTwoThatStrikesFirst(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(GLISSA))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(GLISSA))
                .hasPowerToughness(3, 2)
                .hasExactColors("green")
                .hasExactTypes("legendary", "creature", "elf", "warrior")
                .has("first strike");

        game.advanceTo(DECLARE_ATTACKERS, attacking(GLISSA));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", GLISSA));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.permanent(GLISSA)).hasDamage(0);
    }

    @CardTest(GLISSA)
    @Rule("704.5j")
    void glissaFollowsTheLegendRule(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(GLISSA + "#old")
                                .hand(GLISSA + "#new")
                                .mana("{G}{G}{G}{G}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#new");
        game.resolve(keeping("#new"));

        assertThat(game.battlefield(ALICE)).containsExactly(GLISSA + "#new");
        assertThat(game.graveyard(ALICE)).containsExactly(GLISSA + "#old");
    }

    /** The mana only has to be there: its colors do not matter, and the ability does not spend it. */
    @CardTest(table = """
            Glissa Sunseeker | {G}{G}{G}{G}    | Rod of Ruin | destroyed
            Glissa Sunseeker | {R}{R}{B}{W}    | Rod of Ruin | destroyed
            Glissa Sunseeker | {C}{C}{C}{C}    | Rod of Ruin | destroyed
            Glissa Sunseeker | {G}{G}{G}       | Rod of Ruin | kept
            Glissa Sunseeker | {G}{G}{G}{G}{G} | Rod of Ruin | kept
            Glissa Sunseeker | {G}             | Ornithopter | kept
            Glissa Sunseeker | {G}{G}          | Gold Myr    | destroyed
            """)
    @Rule({"106.4", "202.3", "608.2h", "701.8a"})
    void glissaDestroysAnArtifactWhoseManaValueIsTheAmountOfUnspentMana(
            Scenario scenario, String card, String mana, String artifact, String outcome) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana(mana))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Ornithopter", "Gold Myr"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        var pool = game.mana(ALICE);

        game.activate(ALICE, card, targeting(artifact));
        assertThat(game.permanent(card)).isTapped();
        assertThat(game.stack()).containsExactly("ability of " + card);
        game.resolve();

        if ("destroyed".equals(outcome)) {
            assertThat(game.graveyard(BOB)).containsExactly(artifact);
        } else {
            assertThat(game.graveyard(BOB)).isEmpty();
            assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin", "Ornithopter", "Gold Myr");
        }
        assertThat(game.mana(ALICE)).isEqualTo(pool);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest(GLISSA)
    @Rule({"106.4", "202.3"})
    void glissaWithAnEmptyPoolDoesNotDestroyAnArtifactThatHasACost(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(GLISSA))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.mana(ALICE)).isEmpty();

        game.activate(ALICE, GLISSA, targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.permanent("Rod of Ruin")).isControlledBy(BOB);
    }

    @CardTest(GLISSA)
    @Rule({"106.4", "202.3"})
    void glissaWithAnEmptyPoolDestroysAnArtifactThatCostsNothing(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(GLISSA, "Spellbook"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, GLISSA, targeting("Ornithopter"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Ornithopter");
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.permanent("Spellbook")).isControlledBy(ALICE);
    }

    /** The comparison is made when the ability resolves: mana that was spent meanwhile no longer counts. */
    @CardTest(GLISSA)
    @Rule({"608.2h", "106.4"})
    void glissaCountsTheManaThatIsLeftWhenTheAbilityResolves(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(GLISSA).hand("Giant Growth").mana("{G}{G}{G}{G}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, GLISSA, targeting("Rod of Ruin"));
        game.cast(ALICE, "Giant Growth", targeting(GLISSA));
        game.resolve();
        assertThat(game.mana(ALICE)).isEqualTo("{G}{G}{G}");
        game.resolve();

        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.permanent("Rod of Ruin")).isControlledBy(BOB);
    }

    /** Mana that is added after the ability was activated counts as well. */
    @CardTest(GLISSA)
    @Rule({"608.2h", "106.4", "605.3b"})
    void glissaCountsTheManaThatWasAddedBeforeTheAbilityResolves(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(GLISSA, "Forest#a", "Forest#b", "Forest#c", "Forest#d"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, GLISSA, targeting("Rod of Ruin"));
        for (var forest : new String[] {"#a", "#b", "#c", "#d"}) {
            game.activate(ALICE, forest);
        }
        assertThat(game.mana(ALICE)).isEqualTo("{G}{G}{G}{G}");
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Rod of Ruin");
    }

    /** "You" is the controller of the ability: the mana of another player is not counted. */
    @CardTest(GLISSA)
    @Rule("106.4")
    void glissaCountsOnlyTheManaOfHerController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(GLISSA))
                .player(BOB, p -> p.battlefield("Rod of Ruin").mana("{R}{R}{R}{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, GLISSA, targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.permanent("Rod of Ruin")).isControlledBy(BOB);
    }

    @CardTest(GLISSA)
    @Rule({"115.1", "302.6"})
    void glissaTargetsOnlyAnArtifactAndNeedsToBeReady(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(GLISSA + "#old", "Spellbook", "Forest", "Grizzly Bears")
                                .attached("Holy Strength", "Grizzly Bears"))
                .player(
                        BOB,
                        p -> p.battlefield("Hill Giant").hand(GLISSA + "#new").mana("{G}{G}{G}{G}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "#new");
        game.resolve();
        game.assertIllegal(SICK, () -> game.activate(BOB, "#new", targeting("Spellbook")));

        game.pass();
        for (var target : new String[] {"Grizzly Bears", "Hill Giant", "Forest", "Holy Strength", "#old"}) {
            game.assertIllegal(CANNOT_CHOOSE, () -> game.activate(ALICE, "#old", targeting(target)));
        }
        game.assertIllegal(CANNOT_CHOOSE, () -> game.activate(ALICE, "#old", targeting(BOB)));

        // Her own artifact is as good a target as any.
        game.activate(ALICE, "#old", targeting("Spellbook"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook");
    }

    // ---------------------------------------------------------------- Culling Scales

    /** Lands have no mana cost, but they are not counted. Every player's permanents are compared. */
    @CardTest(SCALES)
    @Rule({"603.2", "202.3", "701.8a"})
    void scalesDestroyTheNonlandPermanentWithTheLowestManaValue(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(SCALES, "Forest", "Hill Giant#alice"))
                .player(BOB, p -> p.battlefield("Hill Giant#bob", "Mountain"))
                .player(CAROL, p -> p.battlefield("Grizzly Bears", "Forest"))
                .startAt(CAROL, END);

        game.advanceTo(ALICE, UPKEEP, targeting("Grizzly Bears"));
        assertThat(game.stack()).containsExactly("ability of " + SCALES);
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(CAROL);

        game.resolve();
        assertThat(game.graveyard(CAROL)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(CAROL)).containsExactly("Forest");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant#bob", "Mountain");
        assertThat(game.battlefield(ALICE)).containsExactly(SCALES, "Forest", "Hill Giant#alice");

        // Only during the upkeep of its controller.
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).isEmpty();
        game.advanceTo(CAROL, UPKEEP);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest(table = """
            Culling Scales | Hill Giant
            Culling Scales | Culling Scales
            Culling Scales | Forest
            Culling Scales | Mountain
            """)
    @Rule({"115.1", "202.3", "202.3a"})
    void scalesCannotTargetALandOrAMoreExpensivePermanent(Scenario scenario, String card, String target) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Forest"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant", "Mountain"))
                .startAt(BOB, END);

        game.assertIllegal(CANNOT_CHOOSE, () -> game.advanceTo(ALICE, UPKEEP, targeting(target)));
    }

    /** Its controller chooses among the permanents that are tied, including their own. */
    @CardTest(table = """
            Culling Scales | Grizzly Bears
            Culling Scales | Glory Seeker
            Culling Scales | Leaden Myr
            """)
    @Rule({"115.1", "202.3"})
    void scalesTargetAnyOfThePermanentsThatAreTied(Scenario scenario, String card, String target) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Glory Seeker", "Leaden Myr"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP, targeting(target));
        game.resolve();

        var graveyards = new ArrayList<>(game.graveyard(ALICE));
        graveyards.addAll(game.graveyard(BOB));
        assertThat(graveyards).containsExactly(target);
        assertThat(game.permanent(card)).isControlledBy(ALICE);
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB);
    }

    @CardTest(SCALES)
    @Rule({"115.1", "202.3"})
    void scalesCanDestroyThemselvesWhenTheLowestManaValueIsThree(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(SCALES, "Forest"))
                .player(BOB, p -> p.battlefield("Trained Armodon", "Hill Giant"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP, targeting(SCALES));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly(SCALES);
        assertThat(game.battlefield(BOB)).containsExactly("Trained Armodon", "Hill Giant");
    }

    /** The ability is not optional: alone with lands, the Scales are the only target. */
    @CardTest(SCALES)
    @Rule({"603.3d", "115.1"})
    void scalesDestroyThemselvesWhenTheyAreAlone(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(SCALES, "Forest"))
                .player(BOB, p -> p.battlefield("Mountain"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP, targeting(SCALES));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly(SCALES);
        assertThat(game.battlefield(ALICE)).containsExactly("Forest");
    }

    /** A cheaper permanent that arrives in response makes the target illegal, and nothing else is destroyed. */
    @CardTest(SCALES)
    @Rule({"608.2b", "111.4", "202.3a"})
    void scalesDestroyNothingIfTheTargetIsNoLongerTheLowest(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(SCALES))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "2 Plains").hand("Raise the Alarm"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP, targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Raise the Alarm", paying("2 Plains"));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of " + SCALES);
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Raise the Alarm");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Plains", "Plains", TOKEN, TOKEN);
        assertThat(game.battlefield(ALICE)).containsExactly(SCALES);
    }

    /** A token has no mana cost, so its mana value is 0, below any card with a cost. */
    @CardTest(SCALES)
    @Rule({"202.3a", "111.4", "111.7"})
    void scalesDestroyATokenBeforeAnythingThatHasACost(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(SCALES))
                .player(BOB, p -> p.battlefield("Eager Cadet", "2 Plains").hand("Raise the Alarm"))
                .startAt(BOB, END);
        game.cast(BOB, "Raise the Alarm", paying("2 Plains"));
        game.resolve();

        game.advanceTo(ALICE, UPKEEP, targeting(TOKEN));
        game.resolve();

        assertThat(game.battlefield(BOB)).containsExactly("Eager Cadet", "Plains", "Plains", TOKEN);
        assertThat(game.graveyard(BOB)).containsExactly("Raise the Alarm");
    }

    @CardTest(SCALES)
    @Rule({"202.3a", "111.4"})
    void scalesCannotTargetACardWhileATokenIsThere(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(SCALES))
                .player(BOB, p -> p.battlefield("Eager Cadet", "2 Plains").hand("Raise the Alarm"))
                .startAt(BOB, END);
        game.cast(BOB, "Raise the Alarm", paying("2 Plains"));
        game.resolve();

        game.assertIllegal(CANNOT_CHOOSE, () -> game.advanceTo(ALICE, UPKEEP, targeting("Eager Cadet")));
    }

    // ---------------------------------------------------------------- Mindstorm Crown

    @CardTest(CROWN)
    @Rule({"603.2", "608.2i"})
    void crownDrawsACardForAPlayerWhoseHandWasEmpty(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(CROWN)).player(BOB).startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly(CROWN_ABILITY);
        assertThat(game.hand(ALICE)).isEmpty();

        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Plains");
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.library(ALICE)).hasSize(19);

        // Not during the upkeep of another player.
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).hasSize(2);
        assertThat(game.life(BOB)).isEqualTo(20);

        // The next turn began with two cards in hand.
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly(CROWN_ABILITY);
        game.resolve();
        assertThat(game.hand(ALICE)).hasSize(2);
        assertThat(game.life(ALICE)).isEqualTo(19);
    }

    @CardTest(CROWN)
    @Rule({"603.2", "120.3a"})
    void crownDealsOneDamageToAPlayerWhoHadACardInHand(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(CROWN).hand("Shock"))
                .player(BOB, p -> p.hand("Shock"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly(CROWN_ABILITY);
        assertThat(game.life(ALICE)).isEqualTo(20);

        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.library(ALICE)).hasSize(20);
        assertThat(game.events()).contains("Mindstorm Crown deals 1 damage to Alice");
    }

    /** What counts is the hand when the turn began, not when the ability resolves. */
    @CardTest(CROWN)
    @Rule("608.2i")
    void crownRemembersACardThatLeftTheHandSinceTheTurnBegan(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(CROWN, "Mountain").hand("Shock"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.resolve();
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.library(ALICE)).hasSize(20);
    }

    @CardTest(CROWN)
    @Rule("608.2i")
    void crownRemembersAnEmptyHandThatWasFilledSinceTheTurnBegan(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(CROWN))
                .player(BOB, p -> p.battlefield("4 Island").hand("Inspiration"))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.pass();
        game.cast(BOB, "Inspiration", paying("4 Island"), targeting(ALICE));
        game.resolve();
        assertThat(game.hand(ALICE)).hasSize(2);
        game.resolve();

        assertThat(game.hand(ALICE)).hasSize(3);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest(CROWN)
    @Rule({"603.3b", "608.2i"})
    void twoCrownsEachDrawACard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("2 Mindstorm Crown"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP, ordering(CROWN, CROWN));
        assertThat(game.stack()).containsExactly(CROWN_ABILITY, CROWN_ABILITY);
        game.resolveStack();

        assertThat(game.hand(ALICE)).hasSize(2);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** It is damage, not a loss of life, so it can be prevented. */
    @CardTest(CROWN)
    @Rule({"120.3a", "615.7"})
    void crownDealsDamageThatCanBePrevented(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(CROWN, "Samite Healer").hand("Shock"))
                .player(BOB)
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.activate(ALICE, "Samite Healer", targeting(ALICE));
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.hand(ALICE)).containsExactly("Shock");
    }

    // ---------------------------------------------------------------- Fractured Loyalty

    @CardTest(LOYALTY)
    @Rule({"603.2e", "115.1", "611.2a"})
    void loyaltyGivesTheCreatureToThePlayerWhoseSpellTargetsIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hill Giant", "Forest")
                                .attached(LOYALTY, "Hill Giant")
                                .hand("Giant Growth"))
                .player(BOB, p -> p.battlefield("Forest#bob").hand("Giant Growth"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.pass();

        game.cast(BOB, "Giant Growth", paying("#bob"), targeting("Hill Giant"));
        assertThat(game.stack()).containsExactly(LOYALTY_ABILITY, "Giant Growth");
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);

        game.resolve();
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB).hasPowerToughness(3, 3);
        assertThat(game.permanent(LOYALTY)).isAttachedTo("Hill Giant").isControlledBy(ALICE);
        game.resolve();
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB).hasPowerToughness(6, 6);

        // The next player who targets it takes it.
        game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Hill Giant"));
        assertThat(game.stack()).containsExactly(LOYALTY_ABILITY, "Giant Growth");
        game.resolveStack();
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE).hasPowerToughness(9, 9);
    }

    @CardTest(LOYALTY)
    @Rule({"603.2e", "115.1"})
    void loyaltyGivesTheCreatureToThePlayerWhoseAbilityTargetsIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Hill Giant").attached(LOYALTY, "Hill Giant"))
                .player(BOB, p -> p.battlefield("Anaba Shaman", "Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.pass();

        game.activate(BOB, "Anaba Shaman", paying("Mountain"), targeting("Hill Giant"));
        assertThat(game.stack()).containsExactly(LOYALTY_ABILITY, "ability of Anaba Shaman");
        game.resolve();
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB).hasDamage(0);
        game.resolve();

        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB).hasDamage(1);
        assertThat(game.battlefield(ALICE)).containsExactly(LOYALTY);
    }

    @CardTest(LOYALTY)
    @Rule({"603.2e", "115.1"})
    void loyaltyTriggersWhenTheControllerOfTheCreatureTargetsIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hill Giant", "Forest")
                                .attached(LOYALTY, "Hill Giant")
                                .hand("Giant Growth"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Hill Giant"));
        assertThat(game.stack()).containsExactly(LOYALTY_ABILITY, "Giant Growth");
        game.resolveStack();

        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE).hasPowerToughness(6, 6);
    }

    /** Neither the controller of the creature nor the controller of the Aura: the player who targets it. */
    @CardTest(LOYALTY)
    @Rule({"603.2e", "603.3a", "115.1"})
    void loyaltyGivesTheCreatureToAThirdPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Hill Giant"))
                .player(BOB, p -> p.attached(LOYALTY, "Hill Giant"))
                .player(CAROL, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.pass();
        game.pass();

        game.cast(CAROL, "Shock", paying("Mountain"), targeting("Hill Giant"));
        assertThat(game.stack()).containsExactly(LOYALTY_ABILITY, "Shock");
        game.resolveStack();

        assertThat(game.permanent("Hill Giant")).isControlledBy(CAROL).hasDamage(2);
        assertThat(game.permanent(LOYALTY)).isAttachedTo("Hill Giant").isControlledBy(BOB);
    }

    /** The effect has no duration, so it outlives the Aura and the turn. */
    @CardTest(LOYALTY)
    @Rule({"611.2a", "704.5m"})
    void loyaltyLastsAfterTheAuraIsGone(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Hill Giant", "2 Forest")
                                .attached(LOYALTY, "Hill Giant")
                                .hand("Naturalize"))
                .player(BOB, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Hill Giant"));
        game.resolveStack();
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB);

        // Targeting the Aura is not targeting the creature.
        game.cast(ALICE, "Naturalize", paying("2 Forest"), targeting(LOYALTY));
        assertThat(game.stack()).containsExactly("Naturalize");
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains(LOYALTY);
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB);
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB);
    }

    /** Damage to each creature has no target, and neither has a spell that targets another creature. */
    @CardTest(LOYALTY)
    @Rule({"115.10", "603.2"})
    void loyaltyIgnoresWhatDoesNotTargetTheCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Hill Giant", "Grizzly Bears").attached(LOYALTY, "Hill Giant"))
                .player(BOB, p -> p.battlefield("2 Mountain").hand("Tremor", "Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Tremor", paying("Mountain"));
        assertThat(game.stack()).containsExactly("Tremor");
        game.resolve();
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE).hasDamage(1);

        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        assertThat(game.stack()).containsExactly("Shock");
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);
    }

    /** While it is a spell, the Aura targets the creature, but no creature is enchanted yet. */
    @CardTest(LOYALTY)
    @Rule({"303.4a", "603.2", "702.5a"})
    void loyaltyDoesNotTriggerWhenItIsCast(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Hill Giant", "Forest"))
                .player(BOB, p -> p.battlefield("3 Mountain").hand(LOYALTY, "Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_CHOOSE, () -> game.cast(BOB, LOYALTY, paying("2 Mountain"), targeting("Forest")));
        game.cast(BOB, LOYALTY, paying("2 Mountain"), targeting("Hill Giant"));
        assertThat(game.stack()).containsExactly(LOYALTY);
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(LOYALTY)).isAttachedTo("Hill Giant").isControlledBy(BOB);
        assertThat(game.permanent("Hill Giant")).isControlledBy(ALICE);

        game.cast(BOB, "Shock", paying("Mountain"), targeting("Hill Giant"));
        game.resolveStack();
        assertThat(game.permanent("Hill Giant")).isControlledBy(BOB);
    }

    // ---------------------------------------------------------------- Awe Strike

    /** Nothing is gained when the spell resolves, only when the damage is prevented. Other creatures deal theirs. */
    @CardTest("Awe Strike")
    @Rule({"615.8", "615.5", "615.6"})
    void aweStrikePreventsTheCombatDamageAndGainsThatMuchLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Plains").hand("Awe Strike"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant", "Grizzly Bears"));
        game.pass();
        game.assertIllegal(CANNOT_CHOOSE, () -> game.cast(ALICE, "Awe Strike", paying("Plains"), targeting(BOB)));
        game.cast(ALICE, "Awe Strike", paying("Plains"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).containsExactly("Awe Strike");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(21);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.events()).doesNotContain("Hill Giant deals 3 damage to Alice");
    }

    /**
     * Combat damage is dealt simultaneously, so the damage to the blocker and to the player is one time that the
     * creature would deal damage: all of it is prevented, whatever the amount, and all of it is gained.
     */
    @CardTest("Awe Strike")
    @Rule({"615.8", "510.2", "702.19b"})
    void aweStrikePreventsTheDamageOfATramplerToTheBlockerAndToThePlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Plains", "Eager Cadet").hand("Awe Strike"))
                .player(BOB, p -> p.battlefield("Fangren Hunter"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Fangren Hunter"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", "Fangren Hunter"));
        game.pass();
        game.cast(ALICE, "Awe Strike", paying("Plains"), targeting("Fangren Hunter"));
        game.resolve();
        game.advanceTo(POSTCOMBAT_MAIN, assigning("Fangren Hunter", to("Eager Cadet", 1), to("Alice", 3)));

        assertThat(game.life(ALICE)).isEqualTo(24);
        assertThat(game.permanent("Eager Cadet")).hasDamage(0);
        assertThat(game.permanent("Fangren Hunter")).hasDamage(1);
    }

    @CardTest("Awe Strike")
    @Rule({"615.8", "510.2", "510.1c"})
    void aweStrikePreventsTheDamageToTwoBlockers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Craw Wurm"))
                .player(
                        BOB,
                        p -> p.battlefield("Plains", "Grizzly Bears", "Glory Seeker")
                                .hand("Awe Strike"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Craw Wurm"), blocking("Glory Seeker", "Craw Wurm"));
        game.pass();
        game.cast(BOB, "Awe Strike", paying("Plains"), targeting("Craw Wurm"));
        game.resolve();
        game.advanceTo(POSTCOMBAT_MAIN, assigning("Craw Wurm", to("Grizzly Bears", 3), to("Glory Seeker", 3)));

        assertThat(game.life(BOB)).isEqualTo(26);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.permanent("Glory Seeker")).hasDamage(0);
        assertThat(game.graveyard(ALICE)).containsExactly("Craw Wurm");
    }

    /** Only the next time: the regular damage of a creature with double strike is dealt. */
    @CardTest("Awe Strike")
    @Rule({"615.8", "702.4b"})
    void aweStrikeDoesNotPreventTheDamageThatComesLater(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Plains").hand("Awe Strike"))
                .player(BOB, p -> p.battlefield("Hill Giant").attached("Fireshrieker", "Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.pass();
        game.cast(ALICE, "Awe Strike", paying("Plains"), targeting("Hill Giant"));
        game.resolve();

        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(ALICE)).isEqualTo(23);
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** Any damage, not only combat damage, and to a creature as well as to a player. */
    @CardTest("Awe Strike")
    @Rule({"615.8", "615.5"})
    void aweStrikePreventsTheDamageOfAnAbility(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Plains", "Eager Cadet").hand("Awe Strike"))
                .player(BOB, p -> p.battlefield("Anaba Shaman", "2 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Awe Strike", paying("Plains"), targeting("Anaba Shaman"));
        game.resolve();
        game.pass();
        game.activate(BOB, "Anaba Shaman", paying("Mountain"), targeting("Eager Cadet"));
        game.resolve();

        assertThat(game.permanent("Eager Cadet")).hasDamage(0);
        assertThat(game.life(ALICE)).isEqualTo(21);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** "This turn": a shield that was not used is gone on the next turn, and nothing was gained. */
    @CardTest("Awe Strike")
    @Rule({"615.8", "514.2"})
    void aweStrikeEndsWithTheTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Plains", "Grizzly Bears").hand("Awe Strike"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, POSTCOMBAT_MAIN);
        game.pass();
        game.cast(ALICE, "Awe Strike", paying("Plains"), targeting("Hill Giant"));
        game.resolve();

        game.advanceTo(ALICE, DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Grizzly Bears"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Awe Strike", "Grizzly Bears");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** "You" is the player who cast Awe Strike, not the player who would have been dealt the damage. */
    @CardTest("Awe Strike")
    @Rule({"615.8", "615.5"})
    void aweStrikeGivesTheLifeToThePlayerWhoCastIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Plains").hand("Awe Strike"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .player(CAROL)
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(CAROL, "Hill Giant"));
        game.pass();
        game.pass();
        game.cast(ALICE, "Awe Strike", paying("Plains"), targeting("Hill Giant"));
        game.resolve();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(ALICE)).isEqualTo(23);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.life(CAROL)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Loxodon Peacekeeper

    @CardTest(PEACEKEEPER)
    @Rule({"603.2", "608.2h"})
    void peacekeeperStaysWithItsControllerWhoHasTheLowestLifeTotal(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(PEACEKEEPER).life(10))
                .player(BOB)
                .startAt(BOB, END);
        assertThat(game.permanent(PEACEKEEPER))
                .hasPowerToughness(4, 4)
                .hasExactTypes("creature", "elephant", "soldier");

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly(PEACEKEEPER_ABILITY);
        game.resolve();

        assertThat(game.permanent(PEACEKEEPER)).isControlledBy(ALICE);
        assertThat(game.stack()).isEmpty();
    }

    /** "Your upkeep" is then the upkeep of its new controller. */
    @CardTest(PEACEKEEPER)
    @Rule({"603.2", "611.2a", "110.2"})
    void peacekeeperGoesToTheOpponentWhoHasTheLowestLifeTotal(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(PEACEKEEPER))
                .player(BOB, p -> p.life(5))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent(PEACEKEEPER)).isControlledBy(ALICE);
        game.resolve();
        assertThat(game.permanent(PEACEKEEPER)).isControlledBy(BOB);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).containsExactly(PEACEKEEPER_ABILITY);
        game.resolve();
        assertThat(game.permanent(PEACEKEEPER)).isControlledBy(BOB);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(PEACEKEEPER)).isControlledBy(BOB);
    }

    @CardTest(PEACEKEEPER)
    @Rule({"603.2", "611.2a", "302.6"})
    void peacekeeperComesBackWhenItsFirstControllerHasTheLowestLifeTotalAgain(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(PEACEKEEPER))
                .player(BOB, p -> p.life(19))
                .startAt(BOB, END);
        game.advanceTo(ALICE, UPKEEP);
        game.resolve();
        assertThat(game.permanent(PEACEKEEPER)).isControlledBy(BOB);

        game.advanceTo(BOB, DECLARE_ATTACKERS, attacking(PEACEKEEPER));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.permanent(PEACEKEEPER)).isControlledBy(BOB);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).containsExactly(PEACEKEEPER_ABILITY);
        game.resolve();
        assertThat(game.permanent(PEACEKEEPER)).isControlledBy(ALICE);
    }

    @CardTest(table = """
            Loxodon Peacekeeper | Alice
            Loxodon Peacekeeper | Bob
            """)
    @Rule({"608.2d", "608.2h"})
    void peacekeeperGoesToThePlayerThatItsControllerChoosesAmongThoseWhoAreTied(
            Scenario scenario, String card, String chosen) {
        var game = scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of " + card);
        game.resolve(choosing(chosen));

        assertThat(game.permanent(card)).isControlledBy("Alice".equals(chosen) ? ALICE : BOB);
    }

    @CardTest(PEACEKEEPER)
    @Rule({"603.2", "608.2h"})
    void peacekeeperGoesToTheOneOfThreePlayersWhoHasTheLowestLifeTotal(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(PEACEKEEPER))
                .player(BOB, p -> p.life(15))
                .player(CAROL, p -> p.life(9))
                .startAt(CAROL, END);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve();

        assertThat(game.permanent(PEACEKEEPER)).isControlledBy(CAROL);
    }

    /** Only the players who are tied for the lowest life total can be chosen. */
    @CardTest(PEACEKEEPER)
    @Rule({"608.2d", "608.2h"})
    void peacekeeperIsNotGivenToAPlayerWhoHasMoreLifeThanThoseWhoAreTied(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(PEACEKEEPER))
                .player(BOB, p -> p.life(10))
                .player(CAROL, p -> p.life(10))
                .startAt(CAROL, END);

        game.advanceTo(ALICE, UPKEEP);
        game.assertIllegal(CANNOT_CHOOSE, () -> game.resolve(choosing("Alice")));
        game.resolve(choosing("Carol"));

        assertThat(game.permanent(PEACEKEEPER)).isControlledBy(CAROL);
    }

    /** The life totals are compared when the ability resolves. */
    @CardTest(PEACEKEEPER)
    @Rule("608.2h")
    void peacekeeperComparesTheLifeTotalsWhenTheAbilityResolves(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(PEACEKEEPER, "Mountain")
                                .hand("Shock")
                                .life(18))
                .player(BOB, p -> p.life(19))
                .startAt(BOB, END);

        game.advanceTo(ALICE, UPKEEP);
        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.resolveStack();

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.permanent(PEACEKEEPER)).isControlledBy(BOB);
    }

    // ---------------------------------------------------------------- March of the Machines

    /** Every player's noncreature artifacts, which keep their other types. Nothing else changes. */
    @CardTest(MARCH)
    @Rule({"205.1b", "613.1d", "613.4b", "202.3"})
    void marchMakesEachNoncreatureArtifactACreatureAsBigAsItsManaValue(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(MARCH, "Rod of Ruin", "Ornithopter", "Grizzly Bears", "Island"))
                .player(BOB, p -> p.battlefield("Jayemdae Tome", "Yotian Soldier", "Gilded Lotus", "Bonesplitter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Rod of Ruin"))
                .hasExactTypes("artifact", "creature")
                .hasPowerToughness(4, 4);
        assertThat(game.permanent("Jayemdae Tome"))
                .hasExactTypes("artifact", "creature", "book")
                .hasPowerToughness(4, 4);
        assertThat(game.permanent("Gilded Lotus"))
                .hasExactTypes("artifact", "creature")
                .hasPowerToughness(5, 5);
        assertThat(game.permanent("Bonesplitter"))
                .hasExactTypes("artifact", "creature", "equipment")
                .hasPowerToughness(1, 1);

        assertThat(game.permanent("Ornithopter"))
                .hasExactTypes("artifact", "creature", "thopter")
                .hasPowerToughness(0, 2);
        assertThat(game.permanent("Yotian Soldier"))
                .hasExactTypes("artifact", "creature", "soldier")
                .hasPowerToughness(1, 4);
        assertThat(game.permanent("Grizzly Bears"))
                .hasExactTypes("creature", "bear")
                .hasPowerToughness(2, 2);
        assertThat(game.permanent(MARCH)).hasExactTypes("enchantment");
        assertThat(game.permanent("Island")).hasExactTypes("basic", "land", "island");
    }

    /** An artifact with mana value 0 is a 0/0 creature, now and when it enters later. */
    @CardTest(MARCH)
    @Rule({"704.5f", "202.3"})
    void marchPutsTheArtifactsThatCostNothingIntoTheGraveyard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(MARCH, "Welding Jar")
                                .battlefield("4 Island", "Spellbook", "Ornithopter", "Rod of Ruin"))
                .player(BOB, p -> p.battlefield("Spellbook#bob", "Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, MARCH, paying("4 Island"));
        assertThat(game.permanent("Rod of Ruin")).hasExactTypes("artifact");
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook");
        assertThat(game.graveyard(BOB)).containsExactly("Spellbook#bob");
        assertThat(game.battlefield(BOB)).containsExactly("Mountain");
        assertThat(game.permanent("Ornithopter")).hasPowerToughness(0, 2);
        assertThat(game.permanent("Rod of Ruin")).hasPowerToughness(4, 4);

        game.cast(ALICE, "Welding Jar");
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook", "Welding Jar");
    }

    /** While it is on the battlefield, the X of a mana cost is 0. */
    @CardTest(MARCH)
    @Rule({"202.3e", "704.5f"})
    void marchCountsTheXOfAManaCostAsZero(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(MARCH)
                                .battlefield("4 Island", "Chalice of the Void")
                                .counters("Chalice of the Void", 2, "charge"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, MARCH, paying("4 Island"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Chalice of the Void");
    }

    /** The equip ability can still be activated, but it does nothing. */
    @CardTest(MARCH)
    @Rule({"301.5c", "704.5n"})
    void marchUnattachesAnEquipmentWhichCanNoLongerEquip(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(MARCH)
                                .battlefield("5 Island", "Grizzly Bears")
                                .attached("Bonesplitter", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 2);

        game.cast(ALICE, MARCH, paying("4 Island"));
        game.resolve();
        assertThat(game.permanent("Bonesplitter"))
                .isNotAttached()
                .isControlledBy(ALICE)
                .hasExactTypes("artifact", "creature", "equipment")
                .hasPowerToughness(1, 1);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);

        game.activate(ALICE, "Bonesplitter", paying("Island"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Bonesplitter")).isNotAttached().hasPowerToughness(1, 1);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    /** An artifact that became a creature is subject to the rule of creatures that just arrived. */
    @CardTest(MARCH)
    @Rule({"302.6", "605.1a"})
    void marchMakesANewManaArtifactWaitForATurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Gilded Lotus#new")
                                .battlefield(MARCH, "Gilded Lotus#old", "5 Island", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#new", paying("5 Island"));
        game.resolve();
        assertThat(game.permanent("#new")).hasPowerToughness(5, 5);

        game.assertIllegal(SICK, () -> game.activate(ALICE, "#new", producing("blue")));
        game.activate(ALICE, "#old", producing("blue"));
        assertThat(game.mana(ALICE)).isEqualTo("{U}{U}{U}");

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("#new")));
    }

    @CardTest(MARCH)
    @Rule({"302.6", "510.1a", "120.3a"})
    void marchLetsAnArtifactAttack(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(MARCH, "Rod of Ruin"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Rod of Ruin"));
        assertThat(game.permanent("Rod of Ruin")).isAttacking().isTapped();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(16);
    }

    /** Layer 7b sets the power and toughness, and layer 7c adds to them. */
    @CardTest(MARCH)
    @Rule({"613.4b", "613.4c", "514.2"})
    void marchSetsTheSizeBeforeOtherEffectsChangeIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(MARCH, "Rod of Ruin", "Forest").hand("Giant Growth"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Rod of Ruin"));
        game.resolve();
        assertThat(game.permanent("Rod of Ruin")).hasPowerToughness(7, 7);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Rod of Ruin")).hasPowerToughness(4, 4);
    }

    /** What happens to creatures happens to them: lethal damage destroys a Talisman. */
    @CardTest(MARCH)
    @Rule({"704.5g", "205.1b"})
    void marchMakesAnArtifactDieOfDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(MARCH, "Talisman of Progress", "Rod of Ruin", "2 Mountain")
                                .hand("2 Shock"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Talisman of Progress")).hasPowerToughness(2, 2);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Talisman of Progress"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Shock", "Talisman of Progress");

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Rod of Ruin"));
        game.resolve();
        assertThat(game.permanent("Rod of Ruin")).hasDamage(2).hasPowerToughness(4, 4);
    }

    @CardTest(MARCH)
    @Rule({"611.3a", "205.1b"})
    void marchNoLongerAppliesOnceItIsGone(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(MARCH, "Rod of Ruin", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("2 Forest").hand("Naturalize"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Rod of Ruin")).hasExactTypes("artifact", "creature");
        game.pass();

        game.cast(BOB, "Naturalize", paying("2 Forest"), targeting(MARCH));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly(MARCH);
        assertThat(game.permanent("Rod of Ruin")).hasExactTypes("artifact");
        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Rod of Ruin")));
    }

    // ---------------------------------------------------------------- Consume Spirit

    @CardTest("Consume Spirit")
    @Rule({"107.3a", "120.3a", "119.1"})
    void consumeSpiritDealsXDamageAndGainsXLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Consume Spirit").battlefield("5 Swamp"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Consume Spirit", x(3), paying("5 Swamp"), targeting(BOB));
        assertThat(game.life(BOB)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.life(ALICE)).isEqualTo(23);
        assertThat(game.graveyard(ALICE)).containsExactly("Consume Spirit");
    }

    @CardTest("Consume Spirit")
    @Rule({"107.3a", "704.5g"})
    void consumeSpiritKillsACreatureAndStillGainsLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Consume Spirit").battlefield("5 Swamp"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Consume Spirit", x(3), paying("5 Swamp"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.life(ALICE)).isEqualTo(23);
    }

    /** The {1}{B} of the cost takes any mana for {1}; only the X must be black. The columns are the lands paid. */
    @CardTest(table = """
            Consume Spirit | 3 | 1 | 2
            Consume Spirit | 2 | 1 | 1
            Consume Spirit | 1 | 1 | 0
            Consume Spirit | 2 | 0 | 0
            Consume Spirit | 6 | 0 | 4
            """)
    @Rule({"601.2h", "107.3a", "601.2f"})
    void consumeSpiritTakesAnyManaForTheGenericPartOfItsCost(
            Scenario scenario, String card, int swamps, int mountains, int x) {
        var game = scenario.player(ALICE, p -> p.hand(card).battlefield("6 Swamp", "6 Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card, x(x), paying(lands(swamps, mountains)), targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(20 - x);
        assertThat(game.life(ALICE)).isEqualTo(20 + x);
    }

    /** Enough mana, but not enough black mana for X and for {B}. The columns are the lands that are there. */
    @CardTest(table = """
            Consume Spirit | 1 | 3 | 2
            Consume Spirit | 2 | 5 | 2
            Consume Spirit | 1 | 6 | 1
            Consume Spirit | 0 | 6 | 0
            """)
    @Rule({"601.2h", "107.3a"})
    void consumeSpiritTakesOnlyBlackManaForX(Scenario scenario, String card, int swamps, int mountains, int x) {
        var game = scenario.player(ALICE, p -> p.hand(card).battlefield(lands(swamps, mountains)))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        var paid = lands(swamps, x + 2 - swamps);

        game.assertIllegal(CANNOT_PAY, () -> game.cast(ALICE, card, x(x), paying(paid), targeting(BOB)));
        assertThat(game.hand(ALICE)).containsExactly(card);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** Colorless mana is not black either. */
    @CardTest("Consume Spirit")
    @Rule({"601.2h", "107.3a"})
    void consumeSpiritDoesNotTakeColorlessManaForX(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Consume Spirit").mana("{B}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_PAY, () -> game.cast(ALICE, "Consume Spirit", x(2), targeting(BOB)));
        game.assertIllegal(CANNOT_PAY, () -> game.cast(ALICE, "Consume Spirit", x(1), targeting(BOB)));
        game.cast(ALICE, "Consume Spirit", x(0), targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** The life is X, not the damage that was dealt. */
    @CardTest("Consume Spirit")
    @Rule({"615.7", "608.2c"})
    void consumeSpiritGainsXLifeEvenIfDamageIsPrevented(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Consume Spirit").battlefield("5 Swamp"))
                .player(BOB, p -> p.battlefield("Samite Healer"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Consume Spirit", x(3), paying("5 Swamp"), targeting(BOB));
        game.pass();
        game.activate(BOB, "Samite Healer", targeting(BOB));
        game.resolveStack();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(23);
    }

    @CardTest("Consume Spirit")
    @Rule("608.2b")
    void consumeSpiritGainsNothingIfItsTargetIsGone(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Consume Spirit").battlefield("4 Swamp"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Island").hand("Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Consume Spirit", x(2), paying("4 Swamp"), targeting("Grizzly Bears"));
        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Grizzly Bears"));
        game.resolveStack();

        assertThat(game.hand(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.graveyard(ALICE)).containsExactly("Consume Spirit");
    }

    // ---------------------------------------------------------------- Brown Ouphe

    @CardTest(OUPHE)
    @Rule({"113.3b", "701.6a", "602.2b"})
    void oupheCountersAnActivatedAbilityOfAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(OUPHE, "2 Forest"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "3 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(OUPHE)).hasPowerToughness(1, 1).hasExactTypes("creature", "ouphe");
        game.assertIllegal(NO_LEGAL_TARGETS, () -> game.activate(ALICE, OUPHE, paying("2 Forest")));
        game.pass();

        game.activate(BOB, "Rod of Ruin", paying("3 Mountain"), targeting(ALICE));
        game.pass();
        game.assertIllegal(
                CANNOT_PAY, () -> game.activate(ALICE, OUPHE, paying("Forest"), targeting("ability of Rod of Ruin")));
        game.activate(ALICE, OUPHE, paying("2 Forest"), targeting("ability of Rod of Ruin"));
        assertThat(game.stack()).containsExactly("ability of Brown Ouphe", "ability of Rod of Ruin");
        assertThat(game.permanent(OUPHE)).isTapped();
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);
        // The cost of the ability that was countered stays paid.
        assertThat(game.permanent("Rod of Ruin")).isTapped();
    }

    @CardTest(OUPHE)
    @Rule({"113.3b", "701.6a"})
    void oupheCountersAnActivatedAbilityOfAnArtifactCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(OUPHE, "2 Forest"))
                .player(BOB, p -> p.battlefield("Hematite Golem", "2 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.pass();

        game.activate(BOB, "Hematite Golem", paying("2 Mountain"));
        game.pass();
        game.activate(ALICE, OUPHE, paying("2 Forest"), targeting("ability of Hematite Golem"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Hematite Golem")).hasPowerToughness(1, 4);
    }

    /** Equip is an activated ability of the Equipment. */
    @CardTest(OUPHE)
    @Rule({"702.6a", "701.6a"})
    void oupheCountersAnEquipAbility(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(OUPHE, "2 Forest"))
                .player(BOB, p -> p.battlefield("Bonesplitter", "Grizzly Bears", "Mountain"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.activate(BOB, "Bonesplitter", paying("Mountain"), targeting("Grizzly Bears"));
        game.pass();
        game.activate(ALICE, OUPHE, paying("2 Forest"), targeting("ability of Bonesplitter"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Bonesplitter")).isNotAttached();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Mountain")).isTapped();
    }

    @CardTest(OUPHE)
    @Rule({"113.3b", "115.1"})
    void oupheCannotCounterAnAbilityOfASourceThatIsNotAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(OUPHE, "2 Forest"))
                .player(BOB, p -> p.battlefield("Anaba Shaman", "Mountain", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.pass();

        game.activate(BOB, "Anaba Shaman", paying("Mountain"), targeting(ALICE));
        game.pass();
        game.assertIllegal(
                NO_LEGAL_TARGETS,
                () -> game.activate(ALICE, OUPHE, paying("2 Forest"), targeting("ability of Anaba Shaman")));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.permanent(OUPHE)).isUntapped();
    }

    /** The Longbow gives the ability to the creature, which is then its source: it is not an artifact. */
    @CardTest(OUPHE)
    @Rule({"113.3b", "301.5d", "115.1"})
    void oupheCannotCounterAnAbilityThatAnEquipmentGivesToACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(OUPHE, "2 Forest"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").attached("Viridian Longbow", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.pass();

        game.activate(BOB, "Grizzly Bears", targeting(ALICE));
        assertThat(game.stack()).containsExactly("ability of Grizzly Bears");
        game.pass();
        game.assertIllegal(
                NO_LEGAL_TARGETS,
                () -> game.activate(ALICE, OUPHE, paying("2 Forest"), targeting("ability of Grizzly Bears")));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(19);
    }

    @CardTest(OUPHE)
    @Rule({"113.3b", "113.3c", "115.1"})
    void oupheCannotCounterATriggeredAbilityOfAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(OUPHE, "2 Forest"))
                .player(BOB, p -> p.battlefield(CROWN).hand("Shock"))
                .startAt(ALICE, END);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).containsExactly(CROWN_ABILITY);
        game.pass();
        game.assertIllegal(
                NO_LEGAL_TARGETS, () -> game.activate(ALICE, OUPHE, paying("2 Forest"), targeting(CROWN_ABILITY)));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
    }

    @CardTest(OUPHE)
    @Rule({"113.3b", "115.1", "701.6a"})
    void oupheCannotCounterAnArtifactSpell(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(OUPHE, "2 Forest"))
                .player(BOB, p -> p.battlefield("4 Mountain").hand("Rod of Ruin"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Rod of Ruin", paying("4 Mountain"));
        game.pass();
        game.assertIllegal(
                NO_LEGAL_TARGETS, () -> game.activate(ALICE, OUPHE, paying("2 Forest"), targeting("Rod of Ruin")));
        game.resolve();

        assertThat(game.battlefield(BOB)).contains("Rod of Ruin");
    }

    /** With a legal target on the stack as well, the other abilities still cannot be chosen. */
    @CardTest(OUPHE)
    @Rule({"113.3b", "115.1"})
    void oupheChoosesOnlyTheAbilityOfTheArtifactAmongSeveral(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield(OUPHE, "2 Forest"))
                .player(BOB, p -> p.battlefield("Anaba Shaman", "4 Mountain", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.pass();

        game.activate(BOB, "Rod of Ruin", paying("3 Mountain"), targeting(ALICE));
        game.activate(BOB, "Anaba Shaman", paying("Mountain"), targeting(ALICE));
        game.pass();
        game.assertIllegal(
                CANNOT_CHOOSE,
                () -> game.activate(ALICE, OUPHE, paying("2 Forest"), targeting("ability of Anaba Shaman")));
        game.activate(ALICE, OUPHE, paying("2 Forest"), targeting("ability of Rod of Ruin"));
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(19);
        assertThat(game.events()).doesNotContain("Rod of Ruin deals 1 damage to Alice");
    }

    // ---------------------------------------------------------------- Wurmskin Forger

    private static TestGame forger(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand(FORGER).mana("{G}{G}{G}{G}{G}{G}{G}").battlefield("Grizzly Bears", "Forest"))
                .player(
                        BOB,
                        p -> p.battlefield("Hill Giant", "Eager Cadet", "Island")
                                .hand("Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, FORGER);
        return game;
    }

    @CardTest(FORGER)
    @Rule({"601.2c", "601.2d", "122.1"})
    void forgerPutsThreeCountersOnOneCreature(Scenario scenario) {
        var game = forger(scenario);

        game.resolve(targeting("Grizzly Bears"));
        assertThat(game.stack()).containsExactly(FORGER_ABILITY);
        assertThat(game.permanent("Grizzly Bears")).hasCounters(0, "+1/+1");
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasCounters(3, "+1/+1").hasPowerToughness(5, 5);
        assertThat(game.permanent(FORGER)).hasCounters(0, "+1/+1").hasPowerToughness(2, 2);
        assertThat(game.permanent("Hill Giant")).hasCounters(0, "+1/+1");
    }

    @CardTest(FORGER)
    @Rule({"601.2c", "601.2d", "122.1"})
    void forgerCanPutTheCountersOnItself(Scenario scenario) {
        var game = forger(scenario);

        game.resolve(targeting(FORGER));
        game.resolve();

        assertThat(game.permanent(FORGER)).hasCounters(3, "+1/+1").hasPowerToughness(5, 5);
    }

    /** Any creatures, whoever controls them. */
    @CardTest(FORGER)
    @Rule({"601.2c", "601.2d", "122.1"})
    void forgerDistributesTheCountersAmongTwoCreatures(Scenario scenario) {
        var game = forger(scenario);

        game.resolve(targeting("Grizzly Bears", "Hill Giant"), dividing(to("Grizzly Bears", 2), to("Hill Giant", 1)));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).hasCounters(2, "+1/+1").hasPowerToughness(4, 4);
        assertThat(game.permanent("Hill Giant")).hasCounters(1, "+1/+1").hasPowerToughness(4, 4);
        assertThat(game.permanent(FORGER)).hasCounters(0, "+1/+1");
    }

    @CardTest(FORGER)
    @Rule({"601.2c", "601.2d", "122.1"})
    void forgerDistributesTheCountersAmongThreeCreatures(Scenario scenario) {
        var game = forger(scenario);

        game.resolve(
                targeting(FORGER, "Grizzly Bears", "Hill Giant"),
                dividing(to(FORGER, 1), to("Grizzly Bears", 1), to("Hill Giant", 1)));
        game.resolve();

        assertThat(game.permanent(FORGER)).hasCounters(1, "+1/+1").hasPowerToughness(3, 3);
        assertThat(game.permanent("Grizzly Bears")).hasCounters(1, "+1/+1").hasPowerToughness(3, 3);
        assertThat(game.permanent("Hill Giant")).hasCounters(1, "+1/+1").hasPowerToughness(4, 4);
        assertThat(game.permanent("Eager Cadet")).hasCounters(0, "+1/+1");
    }

    @CardTest(FORGER)
    @Rule({"601.2d", "115.1"})
    void forgerGivesEachTargetAtLeastOneCounterAndExactlyThreeInAll(Scenario scenario) {
        var game = forger(scenario);

        game.assertIllegal(
                CANNOT_DIVIDE,
                () -> game.resolve(
                        targeting("Grizzly Bears", "Hill Giant"),
                        dividing(to("Grizzly Bears", 3), to("Hill Giant", 0))));
        assertThat(game.stack()).containsExactly(FORGER);
    }

    @CardTest(FORGER)
    @Rule({"601.2d", "115.1"})
    void forgerDistributesNeitherFewerNorMoreThanThreeCounters(Scenario scenario) {
        var game = forger(scenario);

        game.assertIllegal(
                CANNOT_DIVIDE,
                () -> game.resolve(
                        targeting("Grizzly Bears", "Hill Giant"),
                        dividing(to("Grizzly Bears", 1), to("Hill Giant", 1))));
        assertThat(game.stack()).containsExactly(FORGER);
    }

    @CardTest(table = """
            Wurmskin Forger | Forest
            Wurmskin Forger | Alice
            """)
    @Rule({"601.2c", "115.1"})
    void forgerTargetsOnlyCreatures(Scenario scenario, String card, String target) {
        var game = forger(scenario);

        game.assertIllegal(
                CANNOT_CHOOSE,
                () -> game.resolve(
                        targeting("Grizzly Bears", target), dividing(to("Grizzly Bears", 2), to(target, 1))));
    }

    @CardTest(FORGER)
    @Rule({"601.2c", "115.1"})
    void forgerTargetsAtMostThreeCreatures(Scenario scenario) {
        var game = forger(scenario);

        game.assertIllegal(
                "choose",
                () -> game.resolve(
                        targeting(FORGER, "Grizzly Bears", "Hill Giant", "Eager Cadet"),
                        dividing(to(FORGER, 1), to("Grizzly Bears", 1), to("Hill Giant", 1))));
    }

    /** The division was announced with the targets: the counters of a target that is gone go nowhere. */
    @CardTest(FORGER)
    @Rule({"608.2b", "601.2d"})
    void forgerLosesTheCountersOfATargetThatBecameIllegal(Scenario scenario) {
        var game = forger(scenario);
        game.resolve(targeting("Grizzly Bears", "Hill Giant"), dividing(to("Grizzly Bears", 2), to("Hill Giant", 1)));
        game.pass();

        game.cast(BOB, "Unsummon", paying("Island"), targeting("Grizzly Bears"));
        game.resolveStack();

        assertThat(game.hand(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Hill Giant")).hasCounters(1, "+1/+1").hasPowerToughness(4, 4);
        assertThat(game.permanent(FORGER)).hasCounters(0, "+1/+1").hasPowerToughness(2, 2);
        assertThat(game.permanent("Eager Cadet")).hasCounters(0, "+1/+1");
    }

    @CardTest(FORGER)
    @Rule("608.2b")
    void forgerDoesNothingIfItsOnlyTargetIsGone(Scenario scenario) {
        var game = forger(scenario);
        game.resolve(targeting("Grizzly Bears"));
        game.pass();

        game.cast(BOB, "Unsummon", paying("Island"), targeting("Grizzly Bears"));
        game.resolveStack();

        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent(FORGER)).hasCounters(0, "+1/+1");
        assertThat(game.permanent("Hill Giant")).hasCounters(0, "+1/+1");
        assertThat(game.permanent("Eager Cadet")).hasCounters(0, "+1/+1");
    }

    // ---------------------------------------------------------------- Grim Reminder

    /** The card is only revealed: it stays in the library. */
    @CardTest(REMINDER)
    @Rule({"701.23a", "201.2", "119.3"})
    void reminderMakesAnOpponentWhoCastASpellWithThatNameLoseSixLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(REMINDER)
                                .battlefield("3 Swamp")
                                .library("Plains", "Grizzly Bears", "Swamp", "Shock"))
                .player(BOB, p -> p.hand("Grizzly Bears").battlefield("2 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Grizzly Bears", paying("2 Forest"));
        game.resolve();
        game.pass();

        game.cast(ALICE, REMINDER, paying("3 Swamp"));
        game.resolve(finding("Grizzly Bears"));

        assertThat(game.life(BOB)).isEqualTo(14);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Plains", "Grizzly Bears", "Swamp", "Shock");
        assertThat(game.graveyard(ALICE)).containsExactly(REMINDER);
    }

    /** A land is not a legal choice, and a player may find nothing. */
    @CardTest(REMINDER)
    @Rule({"701.23a", "701.23b"})
    void reminderFindsOnlyANonlandCardOrNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand(REMINDER).battlefield("3 Swamp").library("Forest", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Grizzly Bears").battlefield("2 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Grizzly Bears", paying("2 Forest"));
        game.resolve();
        game.pass();

        game.cast(ALICE, REMINDER, paying("3 Swamp"));
        game.assertIllegal("cannot choose Forest for SEARCH", () -> game.resolve(finding("Forest")));
        game.resolve(finding());

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Forest", "Grizzly Bears");
        assertThat(game.graveyard(ALICE)).containsExactly(REMINDER);
    }

    /** Not a spell with another name, and not the spell that the player who searches cast. */
    @CardTest(REMINDER)
    @Rule({"201.2", "102.2"})
    void reminderSparesAPlayerWhoCastAnotherSpellAndThePlayerWhoSearches(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(REMINDER, "Shock")
                                .battlefield("3 Swamp", "Mountain")
                                .library("Shock", "Plains"))
                .player(BOB, p -> p.hand("Giant Growth").battlefield("Forest", "Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Giant Growth", paying("Forest"), targeting("Grizzly Bears"));
        game.resolve();
        game.pass();
        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.resolve();
        game.pass();

        game.cast(ALICE, REMINDER, paying("3 Swamp"));
        game.resolve(finding("Shock"));

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    /** "This turn": a spell of an earlier turn is not counted, nor a permanent that was never cast. */
    @CardTest(REMINDER)
    @Rule({"201.2", "608.2i"})
    void reminderIgnoresASpellOfAnEarlierTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(REMINDER).battlefield("3 Swamp").library("Plains", "Grizzly Bears", "Hill Giant"))
                .player(BOB, p -> p.hand("Grizzly Bears").battlefield("2 Forest", "Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Grizzly Bears", paying("2 Forest"));
        game.resolve();

        game.advanceTo(ALICE, UPKEEP);
        game.cast(ALICE, REMINDER, paying("3 Swamp"));
        game.resolve(finding("Grizzly Bears"));

        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** Each opponent who did, and not the player who searches, even if that player cast one too. */
    @CardTest(REMINDER)
    @Rule({"201.2", "119.3", "608.2c"})
    void reminderMakesEachOpponentWhoCastItLoseLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(REMINDER, "Shock")
                                .battlefield("3 Swamp", "Mountain")
                                .library("Shock", "Plains"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .player(CAROL, p -> p.hand("Giant Growth").battlefield("Forest", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.resolve();
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();
        game.pass();
        game.pass();
        game.cast(CAROL, "Giant Growth", paying("Forest"), targeting("Grizzly Bears"));
        game.resolve();

        game.cast(ALICE, REMINDER, paying("3 Swamp"));
        game.resolve(finding("Shock"));

        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(12);
        assertThat(game.life(CAROL)).isEqualTo(20);
    }

    @CardTest(REMINDER)
    @Rule({"201.2", "119.3", "608.2c"})
    void reminderMakesTwoOpponentsLoseLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand(REMINDER).battlefield("3 Swamp").library("Shock", "Plains"))
                .player(BOB, p -> p.hand("Shock").battlefield("Mountain"))
                .player(CAROL, p -> p.hand("Shock").battlefield("Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting(CAROL));
        game.resolve();
        game.pass();
        game.pass();
        game.cast(CAROL, "Shock", paying("Mountain"), targeting(BOB));
        game.resolve();

        game.cast(ALICE, REMINDER, paying("3 Swamp"));
        game.resolve(finding("Shock"));

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(12);
        assertThat(game.life(CAROL)).isEqualTo(12);
    }

    /** A spell was cast even if it was countered. */
    @CardTest(REMINDER)
    @Rule({"601.2i", "701.6a"})
    void reminderCountsASpellThatWasCountered(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(REMINDER, "Remove Soul")
                                .battlefield("3 Swamp", "2 Island")
                                .library("Grizzly Bears", "Plains"))
                .player(BOB, p -> p.hand("Grizzly Bears").battlefield("2 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "Grizzly Bears", paying("2 Forest"));
        game.pass();
        game.cast(ALICE, "Remove Soul", paying("2 Island"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        game.pass();

        game.cast(ALICE, REMINDER, paying("3 Swamp"));
        game.resolve(finding("Grizzly Bears"));

        assertThat(game.life(BOB)).isEqualTo(14);
    }

    @CardTest(REMINDER)
    @Rule({"602.2", "602.5", "113.6"})
    void reminderReturnsFromTheGraveyardDuringTheUpkeepOfItsOwner(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.graveyard(REMINDER).battlefield("2 Swamp"))
                .player(BOB)
                .startAt(BOB, UPKEEP);

        // Not during the upkeep of another player.
        game.pass();
        game.assertIllegal(NOT_NOW, () -> game.activate(ALICE, REMINDER, paying("2 Swamp")));

        game.advanceTo(ALICE, UPKEEP);
        game.assertIllegal(CANNOT_PAY, () -> game.activate(ALICE, REMINDER, paying("Swamp")));
        game.activate(ALICE, REMINDER, paying("2 Swamp"));
        assertThat(game.stack()).containsExactly("ability of " + REMINDER);
        assertThat(game.graveyard(ALICE)).containsExactly(REMINDER);
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly(REMINDER);
        assertThat(game.graveyard(ALICE)).isEmpty();
    }

    @CardTest(table = """
            Grim Reminder | PRECOMBAT_MAIN
            Grim Reminder | END
            """)
    @Rule("602.5")
    void reminderDoesNotReturnOutsideTheUpkeep(Scenario scenario, String card, String step) {
        var game = scenario.player(ALICE, p -> p.graveyard(card).battlefield("2 Swamp"))
                .player(BOB)
                .startAt(ALICE, Step.valueOf(step));

        game.assertIllegal(NOT_NOW, () -> game.activate(ALICE, card, paying("2 Swamp")));
        assertThat(game.graveyard(ALICE)).containsExactly(card);
    }
}
