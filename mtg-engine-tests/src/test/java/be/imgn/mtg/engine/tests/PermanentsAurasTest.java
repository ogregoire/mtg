package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
import static be.imgn.mtg.engine.testing.Step.BEGINNING_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.DECLARE_BLOCKERS;
import static be.imgn.mtg.engine.testing.Step.END_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

class PermanentsAurasTest {
    @CardTest({
        "Flight",
        "Holy Strength",
        "Unholy Strength",
        "Pacifism",
        "Invisibility",
        "Lure",
        "Blanchwood Armor",
        "Curiosity",
        "Spirit Link",
        "Dehydration",
        "Reflexes",
        "Fear",
        "Regeneration"
    })
    @Rule({"303.4a", "702.5a"})
    void enchantCreatureCannotTargetAnotherPermanent(Scenario scenario, String aura) {
        var game = scenario.player(ALICE, p -> p.hand(aura).battlefield("Grizzly Bears", "Rod of Ruin"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.cast(ALICE, aura, targeting("Rod of Ruin")));
    }

    @CardTest(table = """
            Holy Strength   | Plains | 3 | 4
            Unholy Strength | Swamp  | 4 | 3
            """)
    @Rule({"303.4", "613.4c", "704.5m"})
    void changesPowerAndToughness(Scenario scenario, String aura, String land, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.hand(aura).battlefield(land, "Hill Giant"))
                .player(BOB, p -> p.hand("Demystify").battlefield("Plains#bob", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, aura, paying(land), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent(aura)).isAttachedTo("Grizzly Bears").isControlledBy(ALICE);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(power, toughness);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);

        game.pass();
        game.cast(BOB, "Demystify", paying("#bob"), targeting(aura));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly(aura);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Flight")
    @Rule({"702.9b", "303.4c", "704.5m"})
    void flightLetsACreatureFlyUntilItLeaves(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Flight").battlefield("Island", "Grizzly Bears"))
                .player(BOB, p -> p.hand("Unsummon").battlefield("Island#bob", "Hill Giant", "Storm Crow"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Flight", paying("Island"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).has("flying");
        assertThat(game.permanent("Hill Giant")).doesNotHave("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.assertIllegal(
                "cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Grizzly Bears")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Storm Crow", "Grizzly Bears"));

        game.pass();
        game.cast(BOB, "Unsummon", paying("#bob"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Flight");
    }

    @CardTest("Steal Artifact")
    @Rule({"303.4e", "613.1b", "602.2"})
    void stealArtifactGivesControlUntilItLeaves(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Steal Artifact")
                                .battlefield("3 Forest", "Grizzly Bears")
                                .mana("{U}{U}{U}{U}"))
                .player(BOB, p -> p.hand("Demystify").battlefield("Rod of Ruin", "Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.cast(ALICE, "Steal Artifact", targeting("Grizzly Bears")));
        game.cast(ALICE, "Steal Artifact", targeting("Rod of Ruin"));
        game.resolve();
        assertThat(game.permanent("Rod of Ruin")).isControlledBy(ALICE);

        game.activate(ALICE, "Rod of Ruin", paying("3 Forest"), targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);

        game.pass();
        game.cast(BOB, "Demystify", paying("Plains"), targeting("Steal Artifact"));
        game.resolve();
        assertThat(game.permanent("Rod of Ruin")).isControlledBy(BOB).isTapped();
    }

    @CardTest("Steal Artifact")
    @Rule("302.6")
    void stolenArtifactCreatureCannotAttackAtOnce(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Steal Artifact")
                                .battlefield("Grizzly Bears")
                                .mana("{U}{U}{U}{U}"))
                .player(BOB, p -> p.battlefield("Phyrexian Hulk"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Steal Artifact", targeting("Phyrexian Hulk"));
        game.resolve();
        assertThat(game.permanent("Phyrexian Hulk")).isControlledBy(ALICE);
        game.advanceTo(BEGINNING_OF_COMBAT);
        game.assertIllegal("cannot attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Phyrexian Hulk")));
        game.advanceTo(ALICE, UPKEEP);
        game.advanceTo(ALICE, COMBAT_DAMAGE, attacking("Phyrexian Hulk"));
        assertThat(game.life(BOB)).isEqualTo(15);
    }

    @CardTest(table = """
            Confiscate | Grizzly Bears
            Confiscate | Rod of Ruin
            Confiscate | Telepathy
            Confiscate | Forest
            """)
    @Rule({"303.4", "613.1b"})
    void confiscateTakesAnyPermanent(Scenario scenario, String aura, String permanent) {
        var game = scenario.player(ALICE, p -> p.hand(aura).mana("{U}{U}{U}{U}{U}{U}"))
                .player(BOB, p -> p.battlefield(permanent, "Plains").hand("Demystify"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, aura, targeting(permanent));
        game.resolve();
        assertThat(game.permanent(permanent)).isControlledBy(ALICE);
        assertThat(game.permanent("Plains")).isControlledBy(BOB);

        game.pass();
        game.cast(BOB, "Demystify", paying("Plains"), targeting(aura));
        game.resolve();
        assertThat(game.permanent(permanent)).isControlledBy(BOB);
    }

    @CardTest("Confiscate")
    @Rule("303.4e")
    void confiscateLeavesTheAttachmentsToTheirController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Confiscate").mana("{U}{U}{U}{U}{U}{U}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").attached("Holy Strength", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Confiscate", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE).hasPowerToughness(3, 4);
        assertThat(game.permanent("Holy Strength")).isControlledBy(BOB).isAttachedTo("Grizzly Bears");
    }

    @CardTest("Confiscate")
    @Rule("303.4e")
    void confiscatedAuraStaysWhereItIs(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Confiscate").mana("{U}{U}{U}{U}{U}{U}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").attached("Holy Strength", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Confiscate", targeting("Holy Strength"));
        game.resolve();
        assertThat(game.permanent("Holy Strength")).isControlledBy(ALICE).isAttachedTo("Grizzly Bears");
        assertThat(game.permanent("Grizzly Bears")).isControlledBy(BOB).hasPowerToughness(3, 4);
    }

    @CardTest("Pacifism")
    @Rule("508.1c")
    void pacifismStopsAttacks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Grizzly Bears#calm", "Grizzly Bears#wild"))
                .player(BOB, p -> p.attached("Pacifism", "#calm"))
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("#calm")));
        game.advanceTo(DECLARE_ATTACKERS, attacking("#wild"));
        assertThat(game.permanent("#wild")).isAttacking();
    }

    @CardTest("Pacifism")
    @Rule("509.1b")
    void pacifismStopsBlocks(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Hill Giant").hand("Pacifism").mana("{W}{W}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#calm", "Grizzly Bears#wild"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Pacifism", targeting("#calm"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("#calm", "Hill Giant")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("#wild", "Hill Giant"));
        assertThat(game.permanent("#wild")).isBlocking();
    }

    @CardTest(table = """
            Invisibility | {U}{U} | Wall of Stone
            Fear         | {B}{B} | Scathe Zombies
            Fear         | {B}{B} | Wall of Spears
            """)
    @Rule({"509.1b", "702.36b"})
    void onlySomeCreaturesCanBlock(Scenario scenario, String aura, String mana, String blocker) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(aura)
                                .battlefield("Hill Giant#hidden", "Hill Giant#other")
                                .mana(mana))
                .player(BOB, p -> p.battlefield("Grizzly Bears", blocker))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, aura, targeting("#hidden"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("#hidden", "#other"));
        game.assertIllegal(
                "cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "#hidden")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "#other"), blocking(blocker, "#hidden"));
        assertThat(game.permanent(blocker)).isBlocking();
        assertThat(game.permanent("Grizzly Bears")).isBlocking();
    }

    @CardTest("Fear")
    void fearGivesTheKeyword(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears", "Hill Giant").attached("Fear", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Grizzly Bears")).has("fear");
        assertThat(game.permanent("Hill Giant")).doesNotHave("fear");
    }

    @CardTest("Lure")
    @Rule("509.1c")
    void lureMakesEveryAbleCreatureBlock(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Craw Wurm", "Hill Giant").attached("Lure", "Craw Wurm"))
                .player(
                        BOB,
                        p -> p.battlefield("Grizzly Bears", "Coral Eel", "Goblin Raider")
                                .tapped("Horned Turtle"))
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm", "Hill Giant"));
        game.assertIllegal("must block", () -> game.advanceTo(DECLARE_BLOCKERS));
        game.assertIllegal(
                "must block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Craw Wurm")));
        game.assertIllegal(
                "must block",
                () -> game.advanceTo(
                        DECLARE_BLOCKERS, blocking("Grizzly Bears", "Craw Wurm"), blocking("Coral Eel", "Hill Giant")));

        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Craw Wurm"), blocking("Coral Eel", "Craw Wurm"));
        assertThat(game.permanent("Grizzly Bears")).isBlocking();
        assertThat(game.permanent("Coral Eel")).isBlocking();
        assertThat(game.permanent("Horned Turtle")).isTapped();
    }

    @CardTest("Lure")
    @Rule("509.1c")
    void lureGivesNoAbilityToBlock(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Storm Crow").attached("Lure", "Storm Crow"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Giant Spider"))
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Storm Crow"));
        game.assertIllegal("must block", () -> game.advanceTo(DECLARE_BLOCKERS));
        game.advanceTo(COMBAT_DAMAGE, blocking("Giant Spider", "Storm Crow"));
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Storm Crow", "Lure");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Blanchwood Armor")
    @Rule({"109.5", "611.3a"})
    void blanchwoodArmorCountsYourForests(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Blanchwood Armor", "Forest")
                                .battlefield("2 Forest", "Island")
                                .mana("{G}{G}{G}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "4 Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Blanchwood Armor", targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 4);

        game.play(ALICE, "Forest");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(5, 5);
    }

    @CardTest("Curiosity")
    @Rule("120.1")
    void curiosityDrawsWhenTheCreatureDamagesAnOpponent(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears", "Hill Giant").attached("Curiosity", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.advanceTo(COMBAT_DAMAGE, attacking("Grizzly Bears", "Hill Giant"));
        assertThat(game.stack()).containsExactly("ability of Curiosity");
        game.resolve(accepting());
        assertThat(game.hand(ALICE)).hasSize(1);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Curiosity")
    void curiosityCanBeDeclined(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Grizzly Bears").attached("Curiosity", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.advanceTo(COMBAT_DAMAGE, attacking("Grizzly Bears"));
        game.resolve(declining());
        assertThat(game.hand(ALICE)).isEmpty();
    }

    @CardTest("Curiosity")
    @Rule("120.1")
    void curiosityTriggersForNoncombatDamageToAnOpponentOnly(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Anaba Shaman#wise", "Anaba Shaman#other")
                                .attached("Curiosity", "#wise")
                                .mana("{R}{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "#other", targeting(BOB));
        game.resolve();
        assertThat(game.stack()).isEmpty();

        game.activate(ALICE, "#wise", targeting(BOB));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Curiosity");
        game.resolve(accepting());
        assertThat(game.hand(ALICE)).hasSize(1);
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest(table = """
            Curiosity | Hill Giant
            Curiosity | Alice
            """)
    @Rule("109.5")
    void curiosityIgnoresDamageToCreaturesAndToYou(Scenario scenario, String aura, String target) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Anaba Shaman", "Hill Giant")
                                .attached(aura, "Anaba Shaman")
                                .mana("{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Anaba Shaman", targeting(target));
        game.resolve();
        assertThat(game.events()).contains("Anaba Shaman deals 1 damage to " + target);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Curiosity")
    @Rule({"109.5", "303.4e"})
    void curiosityDrawsForItsOwnController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.attached("Curiosity", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .player(CAROL)
                .startAt(BOB, BEGINNING_OF_COMBAT);

        game.advanceTo(COMBAT_DAMAGE, attacking(CAROL, "Grizzly Bears"));
        game.resolve(by(ALICE, accepting()));
        assertThat(game.hand(ALICE)).hasSize(1);
        assertThat(game.hand(BOB)).isEmpty();
    }

    @CardTest("Spirit Link")
    @Rule({"603.3", "109.5"})
    void spiritLinkGainsTheDamageOfAnyonesCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Spirit Link").mana("{W}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Spirit Link", targeting("Hill Giant"));
        game.resolve();
        game.advanceTo(BOB, COMBAT_DAMAGE, attacking("Hill Giant", "Grizzly Bears"));
        assertThat(game.life(ALICE)).isEqualTo(15);
        assertThat(game.stack()).containsExactly("ability of Spirit Link");
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Spirit Link")
    void spiritLinkCountsNoncombatDamageToACreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Orcish Artillery").attached("Spirit Link", "Orcish Artillery"))
                .player(BOB, p -> p.battlefield("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Orcish Artillery", targeting("Craw Wurm"));
        game.resolveStack();
        assertThat(game.permanent("Craw Wurm")).hasDamage(2);
        assertThat(game.life(ALICE)).isEqualTo(22);
    }

    @CardTest("Spirit Link")
    @Rule("704.5a")
    void spiritLinkIsTooLateForLethalDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.life(2).attached("Spirit Link", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(BOB, BEGINNING_OF_COMBAT);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(DECLARE_BLOCKERS);
        game.pass();
        assertThat(game.winner()).isEmpty();
        game.pass();
        assertThat(game.winner()).contains(BOB);
    }

    @CardTest("Dehydration")
    @Rule("502.3")
    void dehydrationKeepsACreatureTapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Dehydration").mana("{U}{U}{U}{U}"))
                .player(BOB, p -> p.tapped("Grizzly Bears", "Hill Giant", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Dehydration", targeting("Grizzly Bears"));
        game.resolve();
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).isTapped();
        assertThat(game.permanent("Hill Giant")).isUntapped();
        assertThat(game.permanent("Forest")).isUntapped();
    }

    @CardTest("Reflexes")
    @Rule("702.7b")
    void reflexesLetsACreatureStrikeFirst(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Reflexes")
                                .battlefield("Grizzly Bears#quick")
                                .mana("{R}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears#slow"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Reflexes", targeting("#quick"));
        game.resolve();
        assertThat(game.permanent("#quick")).has("first strike");
        assertThat(game.permanent("#slow")).doesNotHave("first strike");

        game.advanceTo(END_OF_COMBAT, attacking("#quick"), blocking("#slow", "#quick"));
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears#slow");
        assertThat(game.permanent("#quick")).hasDamage(0);
    }

    @CardTest("Regeneration")
    @Rule({"701.19a", "704.5m"})
    void regenerationReplacesOneDestruction(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("2 Shock")
                                .battlefield("Grizzly Bears")
                                .attached("Regeneration", "Grizzly Bears")
                                .battlefield("Forest", "2 Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Regeneration", paying("Forest"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).isTapped().hasDamage(0);
        assertThat(game.permanent("Regeneration")).isAttachedTo("Grizzly Bears");

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains("Grizzly Bears", "Regeneration");
    }

    @CardTest("Regeneration")
    @Rule({"701.19a", "608.2h", "611.2a"})
    void regenerationShieldStaysOnTheCreatureAfterTheAuraLeaves(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Shock", "Demystify")
                                .battlefield("Grizzly Bears", "Hill Giant")
                                .attached("Regeneration", "Grizzly Bears")
                                .battlefield("Forest", "Plains", "Mountain"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Regeneration", paying("Forest"));
        game.resolve();
        game.cast(ALICE, "Demystify", paying("Plains"), targeting("Regeneration"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactlyInAnyOrder("Regeneration", "Demystify");

        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).isTapped().hasDamage(0);
        assertThat(game.graveyard(ALICE)).doesNotContain("Grizzly Bears");
        assertThat(game.permanent("Hill Giant")).isUntapped();
    }

    @CardTest("Regeneration")
    @Rule({"303.4e", "701.19c"})
    void regenerationBelongsToTheControllerOfTheAura(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Regeneration").mana("{G}{G}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Forest#bob"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Regeneration", targeting("Hill Giant"));
        game.resolve();
        game.pass();
        game.assertIllegal("this player, zone or time", () -> game.activate(BOB, "Regeneration", paying("#bob")));
        assertThat(game.permanent("Regeneration")).isControlledBy(ALICE).isAttachedTo("Hill Giant");
    }

    @CardTest("Regeneration")
    @Rule({"701.19c", "701.19a"})
    void regenerationFailsIfTheEffectForbidsIt(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Dark Banishing")
                                .battlefield("Forest", "3 Swamp", "Grizzly Bears")
                                .attached("Regeneration", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Regeneration", paying("Forest"));
        game.resolve();
        game.cast(ALICE, "Dark Banishing", paying("3 Swamp"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains("Grizzly Bears");
    }

    @CardTest("Regeneration")
    @Rule("701.19a")
    void regenerationRemovesTheCreatureFromCombat(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grizzly Bears", "Forest").attached("Regeneration", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Sabretooth Tiger"))
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.activate(ALICE, "Regeneration", paying("Forest"));
        game.resolve();
        game.advanceTo(END_OF_COMBAT, attacking("Grizzly Bears"), blocking("Sabretooth Tiger", "Grizzly Bears"));
        assertThat(game.permanent("Grizzly Bears")).isTapped().hasDamage(0);
        assertThat(game.permanent("Sabretooth Tiger")).hasDamage(0);
    }
}
