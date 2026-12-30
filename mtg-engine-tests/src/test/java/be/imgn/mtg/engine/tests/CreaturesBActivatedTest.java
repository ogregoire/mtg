package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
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

/** Creatures with activated abilities. */
class CreaturesBActivatedTest {
    @CardTest({
        "Archivist",
        "Dwarven Demolition Team",
        "Master Decoy",
        "Sage of Lat-Nam",
        "Puppeteer",
        "Anaba Shaman",
        "Nantuko Disciple",
        "Elvish Scrapper",
        "Elvish Lyrist",
        "Orcish Artillery",
        "Elvish Piper",
        "Oracle's Attendants"
    })
    @Rule("107.5")
    void cannotTapToActivateWhenTapped(Scenario scenario, String card) {
        var game = scenario.player(
                        ALICE,
                        p -> p.tapped(card)
                                .mana("{W}{U}{R}{G}")
                                .hand("Grizzly Bears")
                                .battlefield("Wall of Stone", "Rod of Ruin", "Karma"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("already tapped", () -> game.activate(ALICE, card));
    }

    @CardTest("Archivist")
    @Rule({"121.1", "302.6"})
    void archivistDrawsWhenNoLongerSummoningSick(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Archivist").mana("{C}{C}{U}{U}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Archivist");
        game.resolve();
        game.assertIllegal("is new under the control", () -> game.activate(ALICE, "Archivist"));

        game.advanceTo(ALICE, UPKEEP);
        game.activate(ALICE, "Archivist");
        assertThat(game.permanent("Archivist")).isTapped();
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Plains");
        assertThat(game.library(ALICE)).hasSize(19);
        assertThat(game.hand(BOB)).hasSize(1);
    }

    @CardTest("Dwarven Demolition Team")
    @Rule("701.8b")
    void dwarvenDemolitionTeamDestroysWall(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Dwarven Demolition Team"))
                .player(BOB, p -> p.battlefield("Wall of Stone", "Wall of Air", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, "Dwarven Demolition Team", targeting("Grizzly Bears")));
        game.activate(ALICE, "Dwarven Demolition Team", targeting("Wall of Stone"));
        assertThat(game.permanent("Dwarven Demolition Team")).isTapped();
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Wall of Stone");
        assertThat(game.battlefield(BOB)).containsExactly("Wall of Air", "Grizzly Bears");
    }

    @CardTest("Master Decoy")
    @Rule("701.26a")
    void masterDecoyTapsCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Master Decoy", "Plains"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Master Decoy", paying("Plains"), targeting("Hill Giant"));
        assertThat(game.permanent("Master Decoy")).isTapped();
        assertThat(game.permanent("Plains")).isTapped();
        assertThat(game.permanent("Hill Giant")).isUntapped();
        game.resolve();

        assertThat(game.permanent("Hill Giant")).isTapped();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();
    }

    @CardTest(table = """
            Deepwood Ghoul   |        | 2
            Drudge Skeletons | {B}    | 0
            Carrion Wall     | {C}{B} | 0
            """)
    @Rule({"614.8", "701.19a", "704.5g"})
    void regenerationReplacesOneDestruction(Scenario scenario, String card, String mana, int life) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield(card, "2 Mountain").mana(mana).hand("2 Shock"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card);
        assertThat(game.life(ALICE)).isEqualTo(20 - life);
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent(card)).isUntapped();

        game.cast(ALICE, "Shock", paying("Mountain"), targeting(card));
        game.resolve();
        assertThat(game.permanent(card)).isTapped().hasDamage(0);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting(card));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains(card);
    }

    @CardTest(table = """
            Deepwood Ghoul   |        | 18
            Drudge Skeletons | {B}    | 20
            Carrion Wall     | {C}{B} | 20
            """)
    @Rule({"514.2", "701.19a"})
    void regenerationShieldLastsUntilEndOfTurn(Scenario scenario, String card, String mana, int life) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).mana(mana))
                .player(BOB, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card);
        game.resolve();
        game.advanceTo(BOB, UPKEEP);
        game.cast(BOB, "Shock", paying("Mountain"), targeting(card));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly(card);
        assertThat(game.life(ALICE)).isEqualTo(life);
    }

    @CardTest("Drudge Skeletons")
    @Rule({"506.4", "510.1c", "701.19a"})
    void regeneratedBlockerLeavesCombat(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Drudge Skeletons", "Swamp"))
                .player(BOB, p -> p.battlefield("Sabretooth Tiger"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Sabretooth Tiger"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Drudge Skeletons", "Sabretooth Tiger"));
        game.pass();
        game.activate(ALICE, "Drudge Skeletons", paying("Swamp"));
        game.resolve();
        assertThat(game.permanent("Drudge Skeletons")).isUntapped().isBlocking();

        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.permanent("Drudge Skeletons")).isTapped().hasDamage(0);
        assertThat(game.permanent("Sabretooth Tiger")).hasDamage(0);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Deepwood Ghoul")
    @Rule("119.4")
    void deepwoodGhoulNeedsTwoLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Deepwood Ghoul").life(1))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay 2 life", () -> game.activate(ALICE, "Deepwood Ghoul"));
        assertThat(game.life(ALICE)).isEqualTo(1);
    }

    @CardTest("Sage of Lat-Nam")
    @Rule({"602.2b", "701.21a"})
    void sageOfLatNamSacrificesArtifactToDraw(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Sage of Lat-Nam", "Rod of Ruin", "Patagia Golem", "Karma"))
                .player(BOB, p -> p.battlefield("Aladdin's Ring"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, "Sage of Lat-Nam", sacrificing("Karma")));
        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, "Sage of Lat-Nam", sacrificing("Aladdin's Ring")));
        game.activate(ALICE, "Sage of Lat-Nam", sacrificing("Patagia Golem"));
        assertThat(game.permanent("Sage of Lat-Nam")).isTapped();
        assertThat(game.graveyard(ALICE)).containsExactly("Patagia Golem");
        assertThat(game.hand(ALICE)).isEmpty();

        game.resolve();
        assertThat(game.hand(ALICE)).containsExactly("Plains");
    }

    @CardTest("Sage of Lat-Nam")
    @Rule("602.2b")
    void sageOfLatNamNeedsAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sage of Lat-Nam", "Karma"))
                .player(BOB, p -> p.battlefield("Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("SACRIFICE among []", () -> game.activate(ALICE, "Sage of Lat-Nam"));
    }

    @CardTest("Puppeteer")
    @Rule("608.2d")
    void puppeteerTapsCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Puppeteer", "Island"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Puppeteer", paying("Island"), targeting("Hill Giant"));
        assertThat(game.permanent("Puppeteer")).isTapped();
        game.resolve(accepting());

        assertThat(game.permanent("Hill Giant")).isTapped();
    }

    @CardTest("Puppeteer")
    @Rule("608.2d")
    void puppeteerUntapsCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Puppeteer", "Island").tapped("Hill Giant"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Puppeteer", paying("Island"), targeting("Hill Giant"));
        game.resolve(accepting());

        assertThat(game.permanent("Hill Giant")).isUntapped();
        assertThat(game.permanent("Puppeteer")).isTapped();
    }

    @CardTest("Puppeteer")
    @Rule("608.2d")
    void puppeteerMayDoNothing(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Puppeteer", "Island"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Puppeteer", paying("Island"), targeting("Hill Giant"));
        game.resolve(declining());

        assertThat(game.permanent("Hill Giant")).isUntapped();
    }

    @CardTest(table = """
            Looming Shade    | Swamp    | 1 | 1 | 1 | 1
            Ridgeline Rager  | Mountain | 1 | 2 | 1 | 0
            Aven Flock       | Plains   | 2 | 3 | 0 | 1
            """)
    @Rule({"514.2", "611.2a"})
    void pumpsItselfUntilEndOfTurn(
            Scenario scenario, String card, String land, int power, int toughness, int morePower, int moreToughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "2 " + land, "Glory Seeker"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, card, paying(land));
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
        game.resolve();
        assertThat(game.permanent(card)).hasPowerToughness(power + morePower, toughness + moreToughness);
        game.activate(ALICE, card, paying(land));
        game.resolve();
        assertThat(game.permanent(card)).hasPowerToughness(power + 2 * morePower, toughness + 2 * moreToughness);
        assertThat(game.permanent("Glory Seeker")).hasPowerToughness(2, 2);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
    }

    @CardTest("Patagia Golem")
    @Rule({"514.2", "702.9b"})
    void patagiaGolemFliesUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Patagia Golem", "Eager Cadet", "3 Island"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Patagia Golem")).doesNotHave("flying");

        game.activate(ALICE, "Patagia Golem", paying("3 Island"));
        game.resolve();
        assertThat(game.permanent("Patagia Golem")).has("flying").isUntapped();

        game.advanceTo(DECLARE_ATTACKERS, attacking("Patagia Golem", "Eager Cadet"));
        game.assertIllegal(
                "cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Patagia Golem")));
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(17);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Patagia Golem")).doesNotHave("flying");
    }

    @CardTest("Daring Apprentice")
    @Rule({"701.6a", "701.21a"})
    void daringApprenticeCountersSpell(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Daring Apprentice", "Island"))
                .player(BOB, p -> p.hand("Grizzly Bears").battlefield("2 Forest"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears", paying("2 Forest"));
        game.pass();
        game.activate(ALICE, "Daring Apprentice", targeting("Grizzly Bears"));
        assertThat(game.graveyard(ALICE)).containsExactly("Daring Apprentice");
        assertThat(game.stack()).containsExactly("ability of Daring Apprentice", "Grizzly Bears");
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.battlefield(BOB)).containsExactly("Forest", "Forest");
    }

    @CardTest("Daring Apprentice")
    @Rule("602.2b")
    void daringApprenticeNeedsSpell(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Daring Apprentice"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "no legal targets", () -> game.activate(ALICE, "Daring Apprentice", targeting("Hill Giant")));
        assertThat(game.battlefield(ALICE)).containsExactly("Daring Apprentice");
    }

    @CardTest("Daring Apprentice")
    @Rule("107.5")
    void tappedDaringApprenticeCannotCounter(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.tapped("Daring Apprentice"))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", targeting(ALICE));
        game.pass();

        game.assertIllegal("already tapped", () -> game.activate(ALICE, "Daring Apprentice", targeting("Shock")));
    }

    @CardTest(table = """
            Anaba Shaman | Bob           | 19 | 0
            Anaba Shaman | Horned Turtle | 20 | 1
            """)
    @Rule("115.4")
    void anabaShamanDealsDamageToAnyTarget(Scenario scenario, String card, String target, int life, int damage) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Mountain"))
                .player(BOB, p -> p.battlefield("Horned Turtle", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, card, paying("Mountain"), targeting("Rod of Ruin")));
        game.activate(ALICE, card, paying("Mountain"), targeting(target));
        assertThat(game.permanent(card)).isTapped();
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(life);
        assertThat(game.permanent("Horned Turtle")).hasDamage(damage);
        assertThat(game.events()).contains(card + " deals 1 damage to " + target);
    }

    @CardTest("Nantuko Disciple")
    @Rule({"514.2", "611.2a"})
    void nantukoDisciplePumpsUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Nantuko Disciple", "Forest", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Nantuko Disciple", paying("Forest"), targeting("Grizzly Bears"));
        assertThat(game.permanent("Nantuko Disciple")).isTapped();
        game.resolve();
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(4, 4);
        assertThat(game.permanent("Nantuko Disciple")).hasPowerToughness(2, 2);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
    }

    @CardTest("Shock Troops")
    @Rule({"113.7a", "302.6", "701.21a"})
    void shockTroopsCanBeSacrificedOnTheTurnTheyEnter(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.hand("Shock Troops").mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock Troops");
        game.resolve();
        game.activate(ALICE, "Shock Troops", targeting("Grizzly Bears"));
        assertThat(game.graveyard(ALICE)).containsExactly("Shock Troops");
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Glory Seeker")).hasDamage(0);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Shock Troops")
    @Rule("115.4")
    void shockTroopsCanDamagePlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Shock Troops"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Shock Troops", targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest(table = """
            Elvish Scrapper | Patagia Golem | Karma
            Elvish Lyrist   | Karma         | Patagia Golem
            """)
    @Rule({"701.8b", "701.21a"})
    void destroysAfterSacrificingItself(Scenario scenario, String card, String target, String other) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Forest"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "Glorious Anthem", "Grizzly Bears", target, other))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, card, paying("Forest"), targeting("Grizzly Bears")));
        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, paying("Forest"), targeting(other)));
        game.activate(ALICE, card, paying("Forest"), targeting(target));
        assertThat(game.graveyard(ALICE)).containsExactly(card);
        assertThat(game.graveyard(BOB)).isEmpty();
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly(target);
        assertThat(game.battlefield(BOB)).hasSize(4);
    }

    @CardTest("Orcish Artillery")
    @Rule("115.4")
    void orcishArtilleryAlsoDamagesItsController(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Orcish Artillery"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Orcish Artillery", targeting("Horned Turtle"));
        assertThat(game.permanent("Orcish Artillery")).isTapped();
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve();

        assertThat(game.permanent("Horned Turtle")).hasDamage(2);
        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Orcish Artillery")
    @Rule("115.4")
    void orcishArtilleryCanTargetPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Orcish Artillery"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Orcish Artillery", targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    @CardTest("Orcish Artillery")
    @Rule("608.2b")
    void orcishArtilleryDoesNothingWithoutItsTarget(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Orcish Artillery"))
                .player(BOB, p -> p.battlefield("Horned Turtle", "Island").hand("Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Orcish Artillery", targeting("Horned Turtle"));
        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Horned Turtle"));
        game.resolveStack();

        assertThat(game.hand(BOB)).containsExactly("Horned Turtle");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Elvish Piper")
    @Rule("608.2d")
    void elvishPiperPutsCreatureOntoTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Elvish Piper", "Forest").hand("Shock", "Craw Wurm", "Patagia Golem"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Elvish Piper", paying("Forest"));
        assertThat(game.permanent("Elvish Piper")).isTapped();
        game.assertIllegal("cannot choose", () -> game.resolve(accepting(), choosing("Shock")));
        game.resolve(accepting(), choosing("Craw Wurm"));

        assertThat(game.permanent("Craw Wurm")).isControlledBy(ALICE).isUntapped();
        assertThat(game.hand(ALICE)).containsExactly("Shock", "Patagia Golem");
        assertThat(game.events()).doesNotContain("Craw Wurm is cast");
    }

    @CardTest("Elvish Piper")
    @Rule("608.2d")
    void elvishPiperMayPutNothing(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Elvish Piper", "Forest").hand("Craw Wurm"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Elvish Piper", paying("Forest"));
        game.resolve(declining());

        assertThat(game.hand(ALICE)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(ALICE)).containsExactly("Elvish Piper", "Forest");
    }

    @CardTest("Oracle's Attendants")
    @Rule({"609.7a", "614.9"})
    void oraclesAttendantsTakeAllDamageOfOneSource(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Oracle's Attendants", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Seismic Assault", "Mountain").hand("3 Forest", "Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Oracle's Attendants", targeting("Grizzly Bears"));
        assertThat(game.permanent("Oracle's Attendants")).isTapped();
        game.resolve(choosing("Seismic Assault"));
        game.pass();
        game.activate(BOB, "Seismic Assault", discarding("Forest"), targeting("Grizzly Bears"));
        game.activate(BOB, "Seismic Assault", discarding("Forest"), targeting("Grizzly Bears"));
        game.resolveStack();
        assertThat(game.permanent("Oracle's Attendants")).hasDamage(4);
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);

        game.pass();
        game.activate(BOB, "Seismic Assault", discarding("Forest"), targeting(ALICE));
        game.resolveStack();
        assertThat(game.life(ALICE)).isEqualTo(18);

        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Oracle's Attendants")).hasDamage(4);
    }

    @CardTest("Oracle's Attendants")
    @Rule("514.2")
    void oraclesAttendantsProtectOnlyThisTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Oracle's Attendants", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Seismic Assault").hand("Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Oracle's Attendants", targeting("Grizzly Bears"));
        game.resolve(choosing("Seismic Assault"));
        game.advanceTo(BOB, UPKEEP);
        game.activate(BOB, "Seismic Assault", discarding("Forest"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        assertThat(game.permanent("Oracle's Attendants")).hasDamage(0);
    }

    @CardTest("Oracle's Attendants")
    @Rule("614.9")
    void oraclesAttendantsProtectNothingOnceTheyLeft(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Oracle's Attendants", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Seismic Assault", "Island").hand("Forest", "Unsummon"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Oracle's Attendants", targeting("Grizzly Bears"));
        game.resolve(choosing("Seismic Assault"));
        game.pass();
        game.cast(BOB, "Unsummon", paying("Island"), targeting("Oracle's Attendants"));
        game.resolve();
        game.pass();
        game.activate(BOB, "Seismic Assault", discarding("Forest"), targeting("Grizzly Bears"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
    }

    @CardTest("Oracle's Attendants")
    @Rule({"510.2", "614.9"})
    void oraclesAttendantsTakeCombatDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Oracle's Attendants", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Hill Giant"));
        game.pass();
        game.activate(ALICE, "Oracle's Attendants", targeting("Grizzly Bears"));
        game.resolve(choosing("Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE);

        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.permanent("Oracle's Attendants")).hasDamage(3);
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
    }

    @CardTest("Spitting Spider")
    @Rule({"120.3e", "701.21a"})
    void spittingSpiderDamagesEachFlyer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Spitting Spider", "Forest", "Storm Crow"))
                .player(BOB, p -> p.battlefield("Wind Drake", "Suntail Hawk", "Grizzly Bears", "Island"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Spitting Spider", sacrificing("Forest"));
        assertThat(game.graveyard(ALICE)).containsExactly("Forest");
        game.resolve();

        assertThat(game.permanent("Storm Crow")).hasDamage(1);
        assertThat(game.permanent("Wind Drake")).hasDamage(1);
        assertThat(game.graveyard(BOB)).containsExactly("Suntail Hawk");
        assertThat(game.permanent("Grizzly Bears")).hasDamage(0);
        assertThat(game.permanent("Spitting Spider")).hasDamage(0).isUntapped();
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.assertIllegal("SACRIFICE among []", () -> game.activate(ALICE, "Spitting Spider"));
    }

    @CardTest("Phyrexian Plaguelord")
    @Rule({"514.2", "701.21a"})
    void phyrexianPlaguelordSacrificesItselfForMinusFour(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Phyrexian Plaguelord"))
                .player(BOB, p -> p.battlefield("Silverback Ape"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Phyrexian Plaguelord: 1", targeting("Silverback Ape"));
        assertThat(game.graveyard(ALICE)).containsExactly("Phyrexian Plaguelord");
        game.resolve();
        assertThat(game.permanent("Silverback Ape")).hasPowerToughness(1, 1);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Silverback Ape")).hasPowerToughness(5, 5);
    }

    @CardTest("Phyrexian Plaguelord")
    @Rule({"514.2", "701.21a"})
    void phyrexianPlaguelordSacrificesCreatureForMinusOne(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.tapped("Phyrexian Plaguelord").battlefield("Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        game.assertIllegal(
                "already tapped", () -> game.activate(ALICE, "Phyrexian Plaguelord: 1", targeting("Hill Giant")));

        game.activate(ALICE, "Phyrexian Plaguelord: 2", targeting("Hill Giant"), sacrificing("Grizzly Bears"));
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(2, 2);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
    }

    @CardTest("Phyrexian Plaguelord")
    @Rule({"704.5f", "701.8b"})
    void phyrexianPlaguelordCanSacrificeItselfForMinusOne(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Phyrexian Plaguelord", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Phyrexian Plaguelord: 2", targeting("Eager Cadet"), sacrificing("Phyrexian Plaguelord"));
        game.resolve();

        assertThat(game.graveyard(ALICE)).containsExactly("Phyrexian Plaguelord");
        assertThat(game.graveyard(BOB)).containsExactly("Eager Cadet");
        assertThat(game.events()).doesNotContain("Eager Cadet is destroyed");
    }
}
