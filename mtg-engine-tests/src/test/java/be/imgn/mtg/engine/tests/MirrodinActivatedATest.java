package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.tapping;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.to;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Player.CAROL;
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

/** Cards of Mirrodin with activated abilities, from Aether Spellbomb to Megatog. */
class MirrodinActivatedATest {
    private static final String TOO_EARLY = "cannot do this now";

    // Aether Spellbomb

    @CardTest("Aether Spellbomb")
    @Rule({"601.2c", "601.2h", "701.21a"})
    void aetherSpellbombReturnsACreatureToItsOwnersHand(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Aether Spellbomb").mana("{U}").library("Forest", "Swamp"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, "Aether Spellbomb: 1", targeting("Rod of Ruin")));
        game.activate(ALICE, "Aether Spellbomb: 1", targeting("Grizzly Bears"));
        assertThat(game.graveyard(ALICE)).containsExactly("Aether Spellbomb");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears", "Hill Giant", "Rod of Ruin");
        game.resolve();

        assertThat(game.hand(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Hill Giant", "Rod of Ruin");
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.library(ALICE)).containsExactly("Forest", "Swamp");
    }

    @CardTest("Aether Spellbomb")
    @Rule({"108.3", "110.2", "704.5m"})
    void aetherSpellbombReturnsAStolenCreatureToItsOwner(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Aether Spellbomb", "5 Island").hand("Steal Artifact"))
                .player(BOB, p -> p.battlefield("Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Steal Artifact", paying("4 Island"), targeting("Ornithopter"));
        game.resolve();
        assertThat(game.permanent("Ornithopter")).isControlledBy(ALICE);

        game.activate(ALICE, "Aether Spellbomb: 1", paying("Island"), targeting("Ornithopter"));
        game.resolve();

        assertThat(game.hand(BOB)).containsExactly("Ornithopter");
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Aether Spellbomb", "Steal Artifact");
    }

    @CardTest("Aether Spellbomb")
    @Rule({"121.1", "701.21a"})
    void aetherSpellbombDrawsACard(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Aether Spellbomb").mana("{C}").library("Forest", "Swamp"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").library("Island", "Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Aether Spellbomb: 2");
        assertThat(game.graveyard(ALICE)).containsExactly("Aether Spellbomb");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.library(ALICE)).containsExactly("Swamp");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
    }

    @CardTest("Aether Spellbomb")
    @Rule({"118.3", "701.21a"})
    void aetherSpellbombIsSacrificedForOnlyOneOfItsAbilities(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Aether Spellbomb", "2 Island").library("Forest", "Swamp"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Aether Spellbomb: 2", paying("Island"));
        assertThat(game.battlefield(ALICE)).containsExactly("Island", "Island");

        game.assertIllegal(
                "zone or time is not the right one",
                () -> game.activate(ALICE, "Aether Spellbomb: 1", paying("Island"), targeting("Grizzly Bears")));
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Aether Spellbomb")
    @Rule("118.3")
    void aetherSpellbombNeedsBlueManaForTheCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Aether Spellbomb").mana("{C}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Aether Spellbomb: 1", targeting("Grizzly Bears")));
        assertThat(game.battlefield(ALICE)).containsExactly("Aether Spellbomb");
    }

    @CardTest("Aether Spellbomb")
    @Rule("118.3")
    void aetherSpellbombNeedsManaForTheCard(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Aether Spellbomb"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Aether Spellbomb: 2"));
        assertThat(game.battlefield(ALICE)).containsExactly("Aether Spellbomb");
    }

    @CardTest("Aether Spellbomb")
    @Rule("608.2b")
    void aetherSpellbombDoesNothingWithoutItsTarget(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Aether Spellbomb").mana("{U}").library("Forest"))
                .player(BOB, p -> p.battlefield("Bottle Gnomes"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Aether Spellbomb: 1", targeting("Bottle Gnomes"));
        game.pass();
        game.activate(BOB, "Bottle Gnomes");
        game.resolveStack();

        assertThat(game.graveyard(BOB)).containsExactly("Bottle Gnomes");
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Aether Spellbomb");
    }

    // Atog, Megatog, Krark-Clan Grunt

    @CardTest(table = """
            Atog             |              | 1 | 2 | 3 | 4
            Megatog          | trample      | 3 | 4 | 6 | 7
            Krark-Clan Grunt | first strike | 2 | 2 | 3 | 2
            """)
    @Rule({"601.2h", "611.2a", "701.21a", "514.2"})
    void sacrificesAnArtifactToGrow(
            Scenario scenario, String card, String keyword, int power, int toughness, int newPower, int newToughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Spellbook", "Forest", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, sacrificing("Forest")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, sacrificing("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, sacrificing(card)));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, sacrificing("Rod of Ruin")));
        game.activate(ALICE, card, sacrificing("Spellbook"));
        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook");
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness).isUntapped();
        game.resolve();

        assertThat(game.permanent(card)).hasPowerToughness(newPower, newToughness);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        if (!keyword.isEmpty()) {
            assertThat(game.permanent(card)).has(keyword);
            assertThat(game.permanent("Grizzly Bears")).doesNotHave(keyword);
        }
        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
        if (!keyword.isEmpty()) {
            assertThat(game.permanent(card)).doesNotHave(keyword);
        }
    }

    @CardTest(table = """
            Megatog          | trample
            Krark-Clan Grunt | first strike
            """)
    @Rule("611.2a")
    void hasTheKeywordOnlyAfterItsAbilityResolves(Scenario scenario, String card, String keyword) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Spellbook"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).doesNotHave(keyword);

        game.activate(ALICE, card, sacrificing("Spellbook"));
        assertThat(game.permanent(card)).doesNotHave(keyword);
        game.resolve();

        assertThat(game.permanent(card)).has(keyword);
    }

    @CardTest(table = """
            Atog             | 5 | 6
            Megatog          | 9 | 10
            Krark-Clan Grunt | 4 | 2
            """)
    @Rule({"602.2", "701.21a"})
    void growsForEachArtifactIncludingAnArtifactCreature(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Spellbook", "Ornithopter"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, sacrificing("Spellbook"));
        game.activate(ALICE, card, sacrificing("Ornithopter"));
        assertThat(game.stack()).containsExactly("ability of " + card, "ability of " + card);
        game.resolveStack();

        assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook", "Ornithopter");
        assertThat(game.battlefield(ALICE)).containsExactly(card);
    }

    @CardTest({"Atog", "Megatog", "Krark-Clan Grunt", "Krark-Clan Shaman"})
    @Rule("118.3")
    void needsAnArtifactToSacrifice(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Forest", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("SACRIFICE among []", () -> game.activate(ALICE, card));
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Megatog")
    @Rule("702.19b")
    void megatogTramplesOverItsBlocker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Megatog", "Spellbook"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Megatog"));
        game.activate(ALICE, "Megatog", sacrificing("Spellbook"));
        game.resolve();
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Megatog"));
        game.advanceTo(COMBAT_DAMAGE, assigning("Megatog", to("Grizzly Bears", 2), to("Bob", 4)));

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Megatog")).hasDamage(2);
    }

    @CardTest({"Megatog", "Malachite Golem"})
    @Rule({"510.1c", "702.19a"})
    void dealsNoDamageToThePlayerWhenBlockedWithoutTrample(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", card));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
    }

    @CardTest("Krark-Clan Grunt")
    @Rule({"702.7b", "510.4"})
    void krarkClanGruntStrikesFirstAfterASacrifice(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Krark-Clan Grunt", "Spellbook"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Krark-Clan Grunt"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Krark-Clan Grunt"));
        game.activate(ALICE, "Krark-Clan Grunt", sacrificing("Spellbook"));
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.permanent("Krark-Clan Grunt")).hasDamage(0).hasPowerToughness(3, 2);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Krark-Clan Grunt")
    @Rule({"510.2", "704.5g"})
    void krarkClanGruntDoesNotStrikeFirstByItself(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Krark-Clan Grunt", "Spellbook"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Krark-Clan Grunt"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Krark-Clan Grunt"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(ALICE)).containsExactly("Krark-Clan Grunt");
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
    }

    // Krark-Clan Shaman

    @CardTest("Krark-Clan Shaman")
    @Rule({"120.3e", "701.21a", "704.5g"})
    void krarkClanShamanDamagesEachCreatureWithoutFlying(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Krark-Clan Shaman", "Spellbook", "Horned Turtle"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Wind Drake", "Eager Cadet"))
                .player(CAROL, p -> p.battlefield("Hill Giant", "Storm Crow", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Krark-Clan Shaman", sacrificing("Spellbook"));
        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook");
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook", "Krark-Clan Shaman");
        assertThat(game.permanent("Horned Turtle")).hasDamage(1);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(1);
        assertThat(game.permanent("Wind Drake")).hasDamage(0);
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.permanent("Hill Giant")).hasDamage(1);
        assertThat(game.permanent("Storm Crow")).hasDamage(0);
        assertThat(game.battlefield(CAROL)).containsExactly("Hill Giant", "Storm Crow", "Rod of Ruin");
        assertThat(game.events())
                .contains(
                        "Krark-Clan Shaman deals 1 damage to Krark-Clan Shaman",
                        "Krark-Clan Shaman deals 1 damage to Grizzly Bears",
                        "Krark-Clan Shaman deals 1 damage to Hill Giant")
                .doesNotContain(
                        "Krark-Clan Shaman deals 1 damage to Wind Drake",
                        "Krark-Clan Shaman deals 1 damage to Storm Crow");
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.life(CAROL)).isEqualTo(20);
    }

    @CardTest("Krark-Clan Shaman")
    @Rule("608.2h")
    void krarkClanShamanSparesACreatureThatGainedFlyingInResponse(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Krark-Clan Shaman", "Spellbook"))
                .player(BOB, p -> p.battlefield("Cobalt Golem", "Grizzly Bears").mana("{C}{U}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Krark-Clan Shaman", sacrificing("Spellbook"));
        game.pass();
        game.activate(BOB, "Cobalt Golem");
        game.resolve();
        assertThat(game.permanent("Cobalt Golem")).has("flying");
        game.resolve();

        assertThat(game.permanent("Cobalt Golem")).hasDamage(0);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(1);
    }

    @CardTest("Krark-Clan Shaman")
    @Rule({"113.7a", "608.2h"})
    void krarkClanShamanStillDealsDamageAfterItDied(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Krark-Clan Shaman", "2 Spellbook", "Horned Turtle"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Krark-Clan Shaman", sacrificing("Spellbook"));
        game.activate(ALICE, "Krark-Clan Shaman", sacrificing("Spellbook"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Spellbook", "Spellbook", "Krark-Clan Shaman");
        assertThat(game.stack()).containsExactly("ability of Krark-Clan Shaman");
        game.resolve();

        assertThat(game.permanent("Horned Turtle")).hasDamage(2);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.events().stream().filter("Krark-Clan Shaman deals 1 damage to Horned Turtle"::equals))
                .hasSize(2);
    }

    // Auriok Transfixer, Icy Manipulator

    @CardTest(table = """
            Auriok Transfixer | {W} | Rod of Ruin
            Auriok Transfixer | {W} | Ornithopter
            Icy Manipulator   | {C} | Rod of Ruin
            Icy Manipulator   | {C} | Grizzly Bears
            Icy Manipulator   | {C} | Forest
            Icy Manipulator   | {C} | Ornithopter
            """)
    @Rule({"601.2c", "701.26a", "502.3"})
    void tapsATarget(Scenario scenario, String card, String mana, String target) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana(mana))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Ornithopter", "Grizzly Bears", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, targeting(target));
        assertThat(game.permanent(card)).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent(target)).isUntapped();
        game.resolve();

        for (var permanent : game.battlefield(BOB)) {
            if (permanent.equals(target)) {
                assertThat(game.permanent(permanent)).isTapped();
            } else {
                assertThat(game.permanent(permanent)).isUntapped();
            }
        }
        game.assertIllegal("already tapped", () -> game.activate(ALICE, card, targeting(target)));

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent(target)).isUntapped();
    }

    @CardTest(table = """
            Auriok Transfixer | Grizzly Bears
            Auriok Transfixer | Forest
            Auriok Transfixer | Glorious Anthem
            Auriok Transfixer | Auriok Transfixer
            Icy Manipulator   | Glorious Anthem
            """)
    @Rule({"115.1c", "601.2c"})
    void doesNotTapAnotherKindOfPermanent(Scenario scenario, String card, String illegal) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana("{C}{W}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Grizzly Bears", "Forest", "Glorious Anthem"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, targeting(illegal)));
        assertThat(game.permanent(card)).isUntapped();
    }

    @CardTest("Icy Manipulator")
    @Rule({"115.1c", "601.2c"})
    void icyManipulatorDoesNotTargetAPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Icy Manipulator").mana("{C}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Icy Manipulator", targeting(BOB)));
    }

    @CardTest(table = """
            Auriok Transfixer | {C} | Rod of Ruin
            Icy Manipulator   |     | Rod of Ruin
            """)
    @Rule("118.3")
    void needsManaToTap(Scenario scenario, String card, String mana, String target) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana(mana))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card, targeting(target)));
        assertThat(game.permanent(card)).isUntapped();
    }

    @CardTest(table = """
            Auriok Transfixer | {W}                   | Plains
            Loxodon Mender    | {C}{C}{C}{C}{C}{W}    | Plains
            """)
    @Rule({"302.6", "602.5a"})
    void creatureDoesNotTapTheTurnItEnters(Scenario scenario, String card, String mana, String land) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana).battlefield(land, "Rod of Ruin"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();

        game.assertIllegal(
                "is new under the control", () -> game.activate(ALICE, card, paying(land), targeting("Rod of Ruin")));
        assertThat(game.permanent(card)).isUntapped();
    }

    @CardTest(table = """
            Icy Manipulator | {C}{C}{C}{C} | Plains    | Grizzly Bears
            Dragon Blood    | {C}{C}{C}    | 3 Plains  | Grizzly Bears
            Galvanic Key    | {C}{C}       | 3 Plains  | Rod of Ruin
            """)
    @Rule({"302.6", "602.5a"})
    void artifactThatIsNotACreatureTapsTheTurnItEnters(
            Scenario scenario, String card, String mana, String lands, String target) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand(card)
                                .mana(mana)
                                .battlefield(lands, "Grizzly Bears")
                                .tapped("Rod of Ruin"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();
        game.activate(ALICE, card, paying(lands), targeting(target));

        assertThat(game.permanent(card)).isTapped();
        assertThat(game.stack()).containsExactly("ability of " + card);
    }

    @CardTest(table = """
            Icy Manipulator | {C}{C}{C}{C}
            Dragon Blood    | {C}{C}{C}
            """)
    @Rule({"117.1a", "301.1"})
    void artifactWithoutFlashIsNotCastOnAnotherTurn(Scenario scenario, String card, String mana) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(BOB, UPKEEP);

        game.pass();
        game.assertIllegal(TOO_EARLY, () -> game.cast(ALICE, card));
        assertThat(game.hand(ALICE)).containsExactly(card);
    }

    @CardTest("Icy Manipulator")
    @Rule("508.1a")
    void icyManipulatorKeepsACreatureFromAttacking(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Icy Manipulator", "Plains"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant"))
                .startAt(BOB, UPKEEP);

        game.pass();
        game.activate(ALICE, "Icy Manipulator", paying("Plains"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).isTapped();

        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears")));
    }

    @CardTest("Icy Manipulator")
    @Rule({"113.7a", "601.2h"})
    void icyManipulatorDoesNotStopAnAbilityThatIsAlreadyPaid(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Icy Manipulator", "Plains"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "3 Mountain"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.activate(BOB, "Rod of Ruin", paying("3 Mountain"), targeting(ALICE));
        game.pass();
        game.activate(ALICE, "Icy Manipulator", paying("Plains"), targeting("Rod of Ruin"));
        game.resolveStack();

        assertThat(game.permanent("Rod of Ruin")).isTapped();
        assertThat(game.life(ALICE)).isEqualTo(19);
    }

    // Dragon Blood

    @CardTest("Dragon Blood")
    @Rule({"122.1a", "601.2c", "611.2a"})
    void dragonBloodPutsACounterThatStays(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Dragon Blood", "3 Forest", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose",
                () -> game.activate(ALICE, "Dragon Blood", paying("3 Forest"), targeting("Dragon Blood")));
        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, "Dragon Blood", paying("3 Forest"), targeting("Forest")));
        game.activate(ALICE, "Dragon Blood", paying("3 Forest"), targeting("Grizzly Bears"));
        assertThat(game.permanent("Dragon Blood")).isTapped();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2).hasCounters(0, "+1/+1");
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3).hasCounters(1, "+1/+1");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3).hasCounters(0, "+1/+1");
        game.assertIllegal("already tapped", () -> game.activate(ALICE, "Dragon Blood", targeting("Grizzly Bears")));

        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3).hasCounters(1, "+1/+1");
        assertThat(game.permanent("Dragon Blood")).isUntapped();

        game.activate(ALICE, "Dragon Blood", paying("3 Forest"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 4).hasCounters(2, "+1/+1");
    }

    @CardTest("Dragon Blood")
    @Rule({"122.1a", "601.2c"})
    void dragonBloodPutsACounterOnACreatureOfAnotherPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Dragon Blood").mana("{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Dragon Blood", targeting("Ornithopter"));
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.permanent("Ornithopter")).hasPowerToughness(1, 3).hasCounters(1, "+1/+1");
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
    }

    @CardTest(table = """
            Dragon Blood | Grizzly Bears
            Galvanic Key | Rod of Ruin
            """)
    @Rule("118.3")
    void needsThreeMana(Scenario scenario, String card, String target) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(card, "Grizzly Bears")
                                .tapped("Rod of Ruin")
                                .mana("{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card, targeting(target)));
        assertThat(game.permanent(card)).isUntapped();
    }

    // Galvanic Key, Leonin Bladetrap

    @CardTest(table = """
            Galvanic Key     | {C}{C}
            Leonin Bladetrap | {C}{C}{C}
            """)
    @Rule({"702.8a", "117.1a"})
    void isCastInResponseOnAnotherTurn(Scenario scenario, String card, String mana) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(BOB, UPKEEP);

        game.cast(BOB, "Shock", targeting(ALICE));
        game.pass();
        game.cast(ALICE, card);
        assertThat(game.stack()).containsExactly(card, "Shock");
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly(card);
        assertThat(game.stack()).containsExactly("Shock");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Galvanic Key")
    @Rule({"601.2c", "701.26b"})
    void galvanicKeyUntapsAnArtifact(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Galvanic Key")
                                .tapped("Rod of Ruin", "Grizzly Bears", "Forest", "Spellbook")
                                .mana("{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Galvanic Key", targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Galvanic Key", targeting("Forest")));
        game.activate(ALICE, "Galvanic Key", targeting("Rod of Ruin"));
        assertThat(game.permanent("Galvanic Key")).isTapped();
        assertThat(game.permanent("Rod of Ruin")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.permanent("Rod of Ruin")).isUntapped();
        assertThat(game.permanent("Spellbook")).isTapped();
        assertThat(game.permanent("Grizzly Bears")).isTapped();
        assertThat(game.permanent("Forest")).isTapped();
        assertThat(game.permanent("Galvanic Key")).isTapped();
    }

    @CardTest("Galvanic Key")
    @Rule({"601.2c", "601.2h", "701.26b"})
    void galvanicKeyUntapsItself(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Galvanic Key").mana("{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Galvanic Key", targeting("Galvanic Key"));
        assertThat(game.permanent("Galvanic Key")).isTapped();
        game.resolve();

        assertThat(game.permanent("Galvanic Key")).isUntapped();
    }

    @CardTest("Galvanic Key")
    @Rule("701.26b")
    void galvanicKeyUntapsAnArtifactOfAnotherPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Galvanic Key").mana("{C}{C}{C}"))
                .player(BOB, p -> p.tapped("Ornithopter", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Galvanic Key", targeting("Ornithopter"));
        game.resolve();

        assertThat(game.permanent("Ornithopter")).isUntapped();
        assertThat(game.permanent("Hill Giant")).isTapped();
    }

    @CardTest("Leonin Bladetrap")
    @Rule({"702.8a", "120.3e", "508.1k", "701.21a"})
    void leoninBladetrapDamagesEachAttackingCreatureWithoutFlying(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Leonin Bladetrap").battlefield("5 Plains", "Eager Cadet"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Wind Drake", "Hill Giant", "Glory Seeker"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Wind Drake", "Hill Giant"));
        game.pass();
        game.cast(ALICE, "Leonin Bladetrap", paying("3 Plains"));
        game.resolve();
        game.pass();
        game.activate(ALICE, "Leonin Bladetrap", paying("2 Plains"));
        assertThat(game.graveyard(ALICE)).containsExactly("Leonin Bladetrap");
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Hill Giant")).hasDamage(2).isAttacking();
        assertThat(game.permanent("Wind Drake")).hasDamage(0).isAttacking();
        assertThat(game.permanent("Glory Seeker")).hasDamage(0);
        assertThat(game.permanent("Eager Cadet")).hasDamage(0);
        assertThat(game.events())
                .contains(
                        "Leonin Bladetrap deals 2 damage to Grizzly Bears",
                        "Leonin Bladetrap deals 2 damage to Hill Giant");
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Leonin Bladetrap")
    @Rule({"120.3e", "508.1k"})
    void leoninBladetrapDamagesTheAttackersOfItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Leonin Bladetrap", "2 Plains", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.activate(ALICE, "Leonin Bladetrap", paying("2 Plains"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Leonin Bladetrap", "Grizzly Bears");
        assertThat(game.permanent("Glory Seeker")).hasDamage(0);
    }

    @CardTest("Leonin Bladetrap")
    @Rule({"120.3e", "509.1a"})
    void leoninBladetrapSparesTheBlockers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Leonin Bladetrap", "2 Plains", "Glory Seeker"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Glory Seeker", "Hill Giant"));
        game.pass();
        game.activate(ALICE, "Leonin Bladetrap", paying("2 Plains"));
        game.resolve();

        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.permanent("Glory Seeker")).hasDamage(0).isBlocking();
    }

    @CardTest("Leonin Bladetrap")
    @Rule({"506.4", "608.2h"})
    void leoninBladetrapDamagesNothingOutsideCombat(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Leonin Bladetrap", "Eager Cadet").mana("{C}{C}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Leonin Bladetrap");
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Leonin Bladetrap");
        assertThat(game.permanent("Eager Cadet")).hasDamage(0);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.mana(ALICE)).isEmpty();
    }

    @CardTest("Leonin Bladetrap")
    @Rule("118.3")
    void leoninBladetrapNeedsTwoMana(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Leonin Bladetrap").mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Leonin Bladetrap"));
        assertThat(game.battlefield(ALICE)).containsExactly("Leonin Bladetrap");
    }

    // Bottle Gnomes

    @CardTest("Bottle Gnomes")
    @Rule({"119.3", "701.21a"})
    void bottleGnomesGiveThreeLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Bottle Gnomes", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Bottle Gnomes");
        assertThat(game.graveyard(ALICE)).containsExactly("Bottle Gnomes");
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(23);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.battlefield(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Bottle Gnomes")
    @Rule({"302.6", "602.5a"})
    void bottleGnomesAreSacrificedTheTurnTheyEnter(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Bottle Gnomes").mana("{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Bottle Gnomes");
        game.resolve();
        game.activate(ALICE, "Bottle Gnomes");
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(23);
        assertThat(game.graveyard(ALICE)).containsExactly("Bottle Gnomes");
    }

    @CardTest("Bottle Gnomes")
    @Rule({"608.2b", "113.7a"})
    void bottleGnomesGiveLifeInResponseToASpellThatTargetsThem(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Bottle Gnomes"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Shock", targeting("Bottle Gnomes"));
        game.pass();
        game.activate(ALICE, "Bottle Gnomes");
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(23);
        assertThat(game.graveyard(ALICE)).containsExactly("Bottle Gnomes");
        assertThat(game.graveyard(BOB)).containsExactly("Shock");
        assertThat(game.events()).doesNotContain("Shock deals 2 damage to Bottle Gnomes");
    }

    @CardTest("Bottle Gnomes")
    @Rule({"509.1h", "510.1c"})
    void bottleGnomesStillBlockAfterTheyAreSacrificed(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Bottle Gnomes"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Bottle Gnomes", "Hill Giant"));
        game.pass();
        game.activate(ALICE, "Bottle Gnomes");
        game.resolve();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(ALICE)).isEqualTo(23);
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        assertThat(game.events()).doesNotContain("Hill Giant deals 3 damage to Alice");
    }

    // Cobalt Golem, Malachite Golem

    @CardTest(table = """
            Cobalt Golem    | {C}{U} | flying  | 2 | 3
            Malachite Golem | {C}{G} | trample | 5 | 3
            """)
    @Rule({"602.2", "611.2a", "514.2"})
    void gainsAKeywordUntilEndOfTurn(
            Scenario scenario, String card, String mana, String keyword, int power, int toughness) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(card, "Patagia Golem").mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent(card)).doesNotHave(keyword);

        game.activate(ALICE, card);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent(card)).doesNotHave(keyword).isUntapped();
        game.resolve();
        assertThat(game.permanent(card)).has(keyword).hasPowerToughness(power, toughness);
        assertThat(game.permanent("Patagia Golem")).doesNotHave(keyword);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent(card)).doesNotHave(keyword);
    }

    @CardTest(table = """
            Cobalt Golem       | {C}{C}
            Cobalt Golem       | {U}
            Cobalt Golem       | {G}{C}
            Malachite Golem    | {C}{C}
            Malachite Golem    | {G}
            Malachite Golem    | {U}{C}
            Hematite Golem     | {C}{C}
            Hematite Golem     | {R}
            Leonin Sun Standard | {C}{C}
            Leonin Sun Standard | {W}
            Duskworker         | {C}{C}
            """)
    @Rule("118.3")
    void needsItsMana(Scenario scenario, String card, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card));
        assertThat(game.mana(ALICE)).isEqualTo(mana);
    }

    @CardTest("Cobalt Golem")
    @Rule("702.9b")
    void cobaltGolemIsNotBlockedFromTheGroundOnceItFlies(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Cobalt Golem", "2 Island"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Storm Crow"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Cobalt Golem"));
        game.activate(ALICE, "Cobalt Golem", paying("2 Island"));
        game.resolve();

        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Cobalt Golem")));
    }

    @CardTest("Cobalt Golem")
    @Rule("702.9b")
    void cobaltGolemBlocksAFlyingCreatureOnceItFlies(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Cobalt Golem", "2 Island"))
                .player(BOB, p -> p.battlefield("Wind Drake"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Wind Drake"));
        game.pass();
        game.activate(ALICE, "Cobalt Golem", paying("2 Island"));
        game.resolve();
        game.advanceTo(DECLARE_BLOCKERS, blocking("Cobalt Golem", "Wind Drake"));

        assertThat(game.permanent("Cobalt Golem")).isBlocking();
    }

    @CardTest("Cobalt Golem")
    @Rule("702.9b")
    void cobaltGolemDoesNotBlockAFlyingCreatureByItself(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Cobalt Golem", "2 Island", "Storm Crow"))
                .player(BOB, p -> p.battlefield("Wind Drake"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Wind Drake"));

        game.assertIllegal("block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Cobalt Golem", "Wind Drake")));
    }

    @CardTest("Malachite Golem")
    @Rule("702.19b")
    void malachiteGolemTramplesOverItsBlocker(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Malachite Golem", "2 Forest"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Malachite Golem"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Malachite Golem"));
        game.activate(ALICE, "Malachite Golem", paying("2 Forest"));
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE, assigning("Malachite Golem", to("Grizzly Bears", 2), to("Bob", 3)));

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
    }

    // Hematite Golem, Duskworker, Leonin Sun Standard

    @CardTest(table = """
            Hematite Golem | 2 Mountain | 1 | 4 | 3 | 5
            Duskworker     | 3 Forest   | 2 | 2 | 3 | 4
            """)
    @Rule({"602.2", "611.2a", "514.2"})
    void growsInPowerOnly(Scenario scenario, String card, String lands, int power, int toughness, int once, int twice) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Grizzly Bears", lands, lands))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, paying(lands));
        game.activate(ALICE, card, paying(lands));
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness).isUntapped();
        game.resolve();
        assertThat(game.permanent(card)).hasPowerToughness(once, toughness);
        game.resolve();
        assertThat(game.permanent(card)).hasPowerToughness(twice, toughness);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
    }

    @CardTest("Leonin Sun Standard")
    @Rule({"611.2a", "611.2c", "514.2"})
    void leoninSunStandardRaisesTheCreaturesOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Leonin Sun Standard", "Grizzly Bears", "Ornithopter", "2 Plains")
                                .mana("{C}{W}")
                                .hand("Glory Seeker"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Leonin Sun Standard");
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        game.resolve();
        assertThat(game.permanent("Leonin Sun Standard")).isUntapped();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);
        assertThat(game.permanent("Ornithopter")).hasPowerToughness(1, 3);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);

        game.cast(ALICE, "Glory Seeker", paying("2 Plains"));
        game.resolve();
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 3);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Ornithopter")).hasPowerToughness(0, 2);
    }

    @CardTest("Leonin Sun Standard")
    @Rule("602.2")
    void leoninSunStandardAddsUp(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Leonin Sun Standard", "Grizzly Bears", "4 Plains"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Leonin Sun Standard", paying("2 Plains"));
        game.activate(ALICE, "Leonin Sun Standard", paying("2 Plains"));
        game.resolveStack();

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 4);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
    }

    @CardTest("Leonin Sun Standard")
    @Rule({"514.2", "704.5g"})
    void leoninSunStandardEndsWhenTheDamageIsRemoved(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Leonin Sun Standard", "Eager Cadet", "Rod of Ruin", "3 Mountain")
                                .mana("{C}{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Leonin Sun Standard");
        game.resolve();
        game.activate(ALICE, "Rod of Ruin", paying("3 Mountain"), targeting("Eager Cadet"));
        game.resolve();
        assertThat(game.permanent("Eager Cadet")).hasPowerToughness(2, 2).hasDamage(1);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Eager Cadet")).hasPowerToughness(1, 1).hasDamage(0);
    }

    // Duskworker

    @CardTest("Duskworker")
    @Rule({"509.3c", "701.19a", "614.8", "704.5g"})
    void duskworkerRegeneratesWhenItBecomesBlocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Duskworker"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Duskworker"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Duskworker"));
        assertThat(game.stack()).containsExactly("ability of Duskworker");
        game.resolve();
        assertThat(game.permanent("Duskworker")).isAttacking();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.battlefield(ALICE)).containsExactly("Duskworker");
        assertThat(game.permanent("Duskworker")).isTapped().hasDamage(0);
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.events()).contains("Hill Giant deals 3 damage to Duskworker");
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Duskworker")
    @Rule({"509.3c", "509.1h"})
    void duskworkerDoesNotRegenerateWhenItIsNotBlocked(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Duskworker"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Mountain").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Duskworker"));
        game.advanceTo(DECLARE_BLOCKERS);
        assertThat(game.stack()).isEmpty();
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Duskworker"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Duskworker");
    }

    @CardTest("Duskworker")
    @Rule("509.3c")
    void duskworkerRegeneratesOnceWhenTwoCreaturesBlockIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Duskworker"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Duskworker"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Duskworker"), blocking("Horned Turtle", "Duskworker"));

        assertThat(game.stack()).containsExactly("ability of Duskworker");
    }

    @CardTest("Duskworker")
    @Rule({"509.3c", "704.5g"})
    void duskworkerDoesNotRegenerateWhenItBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Duskworker"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Duskworker", "Hill Giant"));
        assertThat(game.stack()).isEmpty();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(ALICE)).containsExactly("Duskworker");
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
    }

    @CardTest("Duskworker")
    @Rule({"506.4", "510.1d", "701.19a"})
    void duskworkerLeavesCombatWhenItRegeneratesBeforeTheDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Duskworker"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Mountain").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Duskworker"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Duskworker"));
        game.resolve();
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Duskworker"));
        game.resolve();
        assertThat(game.permanent("Duskworker")).isTapped().hasDamage(0).isNotInCombat();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.battlefield(ALICE)).containsExactly("Duskworker");
        assertThat(game.permanent("Hill Giant")).hasDamage(0);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Duskworker")
    @Rule({"701.19a", "704.5g"})
    void duskworkerRegeneratesOnlyOnce(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Duskworker"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Mountain").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Duskworker"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Duskworker"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.permanent("Duskworker")).isTapped().hasDamage(0);

        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Duskworker"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Duskworker");
    }

    @CardTest("Duskworker")
    @Rule({"514.2", "701.19a"})
    void duskworkerKeepsItsShieldOnlyUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Duskworker"))
                .player(BOB, p -> p.battlefield("Eager Cadet", "Mountain").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Duskworker"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Eager Cadet", "Duskworker"));
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Duskworker")).hasDamage(0);

        game.cast(BOB, "Shock", paying("Mountain"), targeting("Duskworker"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Duskworker");
    }

    // Elf Replica, Goblin Replica

    @CardTest(table = """
            Elf Replica    | {C}{G}       | Glorious Anthem | Rod of Ruin
            Goblin Replica | {C}{C}{C}{R} | Rod of Ruin     | Glorious Anthem
            """)
    @Rule({"601.2c", "601.2h", "701.8a", "701.21a"})
    void isSacrificedToDestroy(Scenario scenario, String card, String mana, String target, String other) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana(mana))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Glorious Anthem", "Grizzly Bears", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, targeting(other)));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, targeting("Forest")));
        game.activate(ALICE, card, targeting(target));
        assertThat(game.graveyard(ALICE)).containsExactly(card);
        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.graveyard(BOB)).isEmpty();
        game.resolve();

        assertThat(game.events()).contains(target + " is destroyed");
        assertThat(game.graveyard(BOB)).containsExactly(target);
        assertThat(game.battlefield(BOB)).containsExactly(other, "Grizzly Bears", "Forest");
    }

    @CardTest(table = """
            Elf Replica    | {C}{R}
            Elf Replica    | {G}
            Goblin Replica | {C}{C}{C}{G}
            Goblin Replica | {C}{C}{R}
            """)
    @Rule("118.3")
    void replicaNeedsItsMana(Scenario scenario, String card, String mana) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana(mana))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Glorious Anthem"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        var target = "Elf Replica".equals(card) ? "Glorious Anthem" : "Rod of Ruin";

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, card, targeting(target)));
        assertThat(game.battlefield(ALICE)).containsExactly(card);
    }

    @CardTest(table = """
            Elf Replica    | 2 Forest
            Goblin Replica | 4 Mountain
            """)
    @Rule({"302.6", "602.5a"})
    void replicaIsSacrificedTheTurnItEnters(Scenario scenario, String card, String lands) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana("{C}{C}{C}").battlefield(lands))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Glorious Anthem"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        var target = "Elf Replica".equals(card) ? "Glorious Anthem" : "Rod of Ruin";

        game.cast(ALICE, card);
        game.resolve();
        game.activate(ALICE, card, paying(lands), targeting(target));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly(target);
    }

    @CardTest("Elf Replica")
    @Rule({"701.8a", "704.5m"})
    void elfReplicaDestroysAnAura(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Elf Replica").mana("{C}{G}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").attached("Holy Strength", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(3, 4);

        game.activate(ALICE, "Elf Replica", targeting("Holy Strength"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Holy Strength");
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Goblin Replica")
    @Rule({"601.2c", "608.2b"})
    void goblinReplicaDestroysNothingWhenItTargetsItself(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Goblin Replica").mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Goblin Replica", targeting("Goblin Replica"));
        assertThat(game.graveyard(ALICE)).containsExactly("Goblin Replica");
        game.resolve();

        assertThat(game.battlefield(BOB)).containsExactly("Rod of Ruin");
        assertThat(game.graveyard(ALICE)).containsExactly("Goblin Replica");
        assertThat(game.stack()).isEmpty();
        assertThat(game.events()).doesNotContain("Goblin Replica is destroyed");
    }

    @CardTest("Goblin Replica")
    @Rule("701.8a")
    void goblinReplicaDestroysAnArtifactCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Goblin Replica").mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Bottle Gnomes", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Goblin Replica", targeting("Bottle Gnomes"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Bottle Gnomes");
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.battlefield(BOB)).containsExactly("Grizzly Bears");
    }

    // Loxodon Mender

    @CardTest("Loxodon Mender")
    @Rule({"601.2c", "614.8", "701.19a"})
    void loxodonMenderRegeneratesAnArtifactOnce(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Loxodon Mender", "Rod of Ruin", "Grizzly Bears")
                                .mana("{W}"))
                .player(BOB, p -> p.hand("2 Shatter").battlefield("4 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Loxodon Mender", targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Loxodon Mender", targeting("Loxodon Mender")));
        game.activate(ALICE, "Loxodon Mender", targeting("Rod of Ruin"));
        assertThat(game.permanent("Loxodon Mender")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent("Rod of Ruin")).isUntapped();

        game.pass();
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Rod of Ruin"));
        game.resolve();
        assertThat(game.permanent("Rod of Ruin")).isTapped();
        assertThat(game.graveyard(ALICE)).isEmpty();

        game.pass();
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Rod of Ruin"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Rod of Ruin");
    }

    @CardTest("Loxodon Mender")
    @Rule({"120.6", "701.19a", "704.5g"})
    void loxodonMenderRegeneratesAnArtifactCreatureOfAnotherPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Loxodon Mender", "Mountain")
                                .mana("{W}")
                                .hand("Shock"))
                .player(BOB, p -> p.battlefield("Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Loxodon Mender", targeting("Ornithopter"));
        game.resolve();
        game.cast(ALICE, "Shock", paying("Mountain"), targeting("Ornithopter"));
        game.resolve();

        assertThat(game.battlefield(BOB)).containsExactly("Ornithopter");
        assertThat(game.permanent("Ornithopter")).isTapped().hasDamage(0);
    }

    @CardTest("Loxodon Mender")
    @Rule({"701.8b", "701.21a"})
    void loxodonMenderDoesNotSaveAnArtifactFromASacrifice(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Loxodon Mender", "Bottle Gnomes").mana("{W}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Loxodon Mender", targeting("Bottle Gnomes"));
        game.resolve();
        game.activate(ALICE, "Bottle Gnomes");
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Bottle Gnomes");
        assertThat(game.life(ALICE)).isEqualTo(23);
    }

    @CardTest("Loxodon Mender")
    @Rule({"701.8a", "701.8c", "701.19a"})
    void loxodonMenderSavesAnArtifactFromGoblinReplica(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Loxodon Mender", "Rod of Ruin").mana("{W}"))
                .player(BOB, p -> p.battlefield("Goblin Replica", "4 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Loxodon Mender", targeting("Rod of Ruin"));
        game.resolve();
        game.pass();
        game.activate(BOB, "Goblin Replica", paying("4 Mountain"), targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.battlefield(ALICE)).containsExactly("Loxodon Mender", "Rod of Ruin");
        assertThat(game.permanent("Rod of Ruin")).isTapped();
        assertThat(game.graveyard(BOB)).containsExactly("Goblin Replica");
    }

    @CardTest("Loxodon Mender")
    @Rule({"514.2", "701.19a"})
    void loxodonMenderGivesAShieldThatEndsWithTheTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Loxodon Mender", "Rod of Ruin").mana("{W}"))
                .player(BOB, p -> p.hand("Shatter").battlefield("2 Mountain"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Loxodon Mender", targeting("Rod of Ruin"));
        game.resolve();
        game.advanceTo(BOB, UPKEEP);
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Rod of Ruin"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Rod of Ruin");
    }

    @CardTest("Loxodon Mender")
    @Rule("118.3")
    void loxodonMenderNeedsWhiteMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Loxodon Mender", "Rod of Ruin").mana("{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.activate(ALICE, "Loxodon Mender", targeting("Rod of Ruin")));
        assertThat(game.permanent("Loxodon Mender")).isUntapped();
    }

    // Lodestone Myr

    @CardTest("Lodestone Myr")
    @Rule({"601.2h", "611.2a", "514.2", "118.3"})
    void lodestoneMyrGrowsWhenAnArtifactIsTapped(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Lodestone Myr", "Spellbook", "Ornithopter", "Grizzly Bears", "Forest")
                                .tapped("Rod of Ruin"))
                .player(BOB, p -> p.battlefield("Patagia Golem"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Lodestone Myr")).has("trample").hasPowerToughness(2, 2);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Lodestone Myr", tapping("Rod of Ruin")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Lodestone Myr", tapping("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Lodestone Myr", tapping("Forest")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Lodestone Myr", tapping("Patagia Golem")));
        game.activate(ALICE, "Lodestone Myr", tapping("Spellbook"));
        assertThat(game.permanent("Spellbook")).isTapped();
        assertThat(game.permanent("Lodestone Myr")).hasPowerToughness(2, 2).isUntapped();
        game.resolve();
        assertThat(game.permanent("Lodestone Myr")).hasPowerToughness(3, 3).isUntapped();
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Lodestone Myr", tapping("Spellbook")));

        game.activate(ALICE, "Lodestone Myr", tapping("Ornithopter"));
        game.resolve();
        assertThat(game.permanent("Lodestone Myr")).hasPowerToughness(4, 4).has("trample");
        assertThat(game.permanent("Ornithopter")).isTapped().hasPowerToughness(0, 2);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Lodestone Myr")).hasPowerToughness(2, 2).has("trample");
    }

    @CardTest("Lodestone Myr")
    @Rule({"302.6", "602.5a"})
    void lodestoneMyrTapsItselfTheTurnItEnters(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Lodestone Myr").mana("{C}{C}{C}{C}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Lodestone Myr");
        game.resolve();
        game.activate(ALICE, "Lodestone Myr", tapping("Lodestone Myr"));
        assertThat(game.permanent("Lodestone Myr")).isTapped();
        game.resolve();

        assertThat(game.permanent("Lodestone Myr")).isTapped().hasPowerToughness(3, 3);
        game.assertIllegal("TAP among []", () -> game.activate(ALICE, "Lodestone Myr"));
    }

    @CardTest("Lodestone Myr")
    @Rule("118.3")
    void lodestoneMyrNeedsAnUntappedArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Grizzly Bears").tapped("Lodestone Myr", "Spellbook"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("TAP among []", () -> game.activate(ALICE, "Lodestone Myr"));
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Lodestone Myr")
    @Rule("702.19b")
    void lodestoneMyrTramplesWithItsGrownPower(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Lodestone Myr", "2 Spellbook"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Lodestone Myr"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Lodestone Myr"));
        game.activate(ALICE, "Lodestone Myr", tapping("Spellbook"));
        game.activate(ALICE, "Lodestone Myr", tapping("Spellbook"));
        game.resolveStack();
        game.advanceTo(COMBAT_DAMAGE, assigning("Lodestone Myr", to("Grizzly Bears", 2), to("Bob", 2)));

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Lodestone Myr")).hasDamage(2).hasPowerToughness(4, 4);
    }
}
