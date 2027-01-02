package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.modes;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.producing;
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
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/**
 * The cards of Mirrodin that say what cannot happen, or that limit what reaches a player or a creature: spells that
 * cannot be cast, abilities that cannot be activated, a game that cannot be lost, protection, and their neighbours.
 */
class MirrodinRestrictionsTest {
    private static final String CANNOT_CAST = "cannot do this now";
    private static final String CANNOT_ACTIVATE = "cannot activate this ability";

    /** The creatures with protection from artifacts, with their power and toughness. */
    private static final String PROTECTED = """
            Needlebug         | 2 | 2
            Tel-Jilad Archers | 2 | 4
            Tel-Jilad Chosen  | 2 | 1
            """;

    // ---------------------------------------------------------------- Grid Monitor

    @CardTest("Grid Monitor")
    @Rule({"101.2", "601.3"})
    void gridMonitorStopsItsControllerFromCastingCreatureSpells(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grid Monitor", "4 Forest")
                                .hand("Grizzly Bears", "Ornithopter", "Copper Myr"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Grid Monitor")).hasPowerToughness(4, 6);

        game.assertIllegal(CANNOT_CAST, () -> game.cast(ALICE, "Grizzly Bears", paying("2 Forest")));
        game.assertIllegal(CANNOT_CAST, () -> game.cast(ALICE, "Ornithopter"));
        game.assertIllegal(CANNOT_CAST, () -> game.cast(ALICE, "Copper Myr", paying("2 Forest")));

        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Grizzly Bears", "Ornithopter", "Copper Myr");
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Grid Monitor")
    @Rule("601.3")
    void gridMonitorAllowsSpellsThatAreNotCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grid Monitor", "Mountain", "3 Plains")
                                .hand("Shock", "Spellbook", "Arrest"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.resolve();
        game.cast(ALICE, "Spellbook");
        game.resolve();
        game.cast(ALICE, "Arrest", paying("3 Plains"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.permanent("Spellbook")).isControlledBy(ALICE);
        assertThat(game.permanent("Arrest")).isAttachedTo("Hill Giant");
    }

    @CardTest("Grid Monitor")
    @Rule("109.5")
    void gridMonitorDoesNotStopItsControllersOpponents(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Grid Monitor"))
                .player(BOB, p -> p.battlefield("2 Forest").hand("Grizzly Bears", "Ornithopter"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Grizzly Bears", paying("2 Forest"));
        game.resolve();
        game.cast(BOB, "Ornithopter");
        game.resolve();

        assertThat(game.battlefield(BOB)).contains("Grizzly Bears", "Ornithopter");
    }

    @CardTest("Grid Monitor")
    @Rule({"113.6", "611.3a"})
    void gridMonitorStopsNothingOnceItIsDestroyed(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grid Monitor", "2 Mountain", "2 Forest")
                                .hand("Shatter", "Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_CAST, () -> game.cast(ALICE, "Grizzly Bears", paying("2 Forest")));
        game.cast(ALICE, "Shatter", paying("2 Mountain"), targeting("Grid Monitor"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains("Grid Monitor");

        game.cast(ALICE, "Grizzly Bears", paying("2 Forest"));
        game.resolve();
        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears");
    }

    /** Its ability works only on the battlefield: it can be cast, and a creature with flash can answer it. */
    @CardTest("Grid Monitor")
    @Rule({"113.6", "702.8a"})
    void gridMonitorOnTheStackStopsNothingYet(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("12 Island").hand("Grid Monitor", "Needlebug#first", "Needlebug#second"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grid Monitor", paying("4 Island"));
        game.cast(ALICE, "#first", paying("4 Island"));
        assertThat(game.stack()).containsExactly("Needlebug#first", "Grid Monitor");
        game.resolve();
        game.resolve();
        assertThat(game.battlefield(ALICE)).contains("Needlebug#first", "Grid Monitor");

        game.assertIllegal(CANNOT_CAST, () -> game.cast(ALICE, "#second", paying("4 Island")));
        assertThat(game.hand(ALICE)).containsExactly("Needlebug#second");
    }

    @CardTest("Grid Monitor")
    @Rule("109.5")
    void gridMonitorFollowsItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Grid Monitor", "2 Forest").hand("Grizzly Bears#alice"))
                .player(BOB, p -> p.battlefield("3 Island", "2 Forest").hand("Domineer", "Grizzly Bears#bob"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Domineer", paying("3 Island"), targeting("Grid Monitor"));
        game.resolve();
        assertThat(game.permanent("Grid Monitor")).isControlledBy(BOB);

        game.assertIllegal(CANNOT_CAST, () -> game.cast(BOB, "#bob", paying("2 Forest")));
        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        game.cast(ALICE, "#alice", paying("2 Forest"));
        game.resolve();
        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears#alice");
    }

    /** Putting a creature onto the battlefield is not casting a creature spell. */
    @CardTest("Grid Monitor")
    @Rule({"601.2", "111.1"})
    void gridMonitorAllowsCreaturesThatAreNotCast(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Grid Monitor", "4 Swamp", "2 Plains")
                                .hand("Zombify", "Raise the Alarm")
                                .graveyard("Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Zombify", paying("4 Swamp"), targeting("Grizzly Bears"));
        game.resolve();
        game.cast(ALICE, "Raise the Alarm", paying("2 Plains"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).isControlledBy(ALICE);
        assertThat(game.battlefield(ALICE)).hasSize(1 + 6 + 1 + 2);
    }

    // ---------------------------------------------------------------- Rule of Law

    @CardTest("Rule of Law")
    @Rule({"101.2", "601.3"})
    void ruleOfLawLetsEachPlayerCastOneSpellEachTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Rule of Law", "2 Mountain").hand("Shock#a1", "Shock#a2"))
                .player(BOB, p -> p.battlefield("2 Mountain").hand("Shock#b1", "Shock#b2"))
                .player(CAROL, p -> p.battlefield("2 Mountain").hand("Shock#c1", "Shock#c2"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        // Each of the three players casts one spell this turn, and no second one.
        game.cast(ALICE, "#a1", paying("Mountain"), targeting(BOB));
        game.assertIllegal(CANNOT_CAST, () -> game.cast(ALICE, "#a2", paying("Mountain"), targeting(BOB)));
        game.resolve();
        game.assertIllegal(CANNOT_CAST, () -> game.cast(ALICE, "#a2", paying("Mountain"), targeting(BOB)));
        game.pass();
        game.cast(BOB, "#b1", paying("Mountain"), targeting(ALICE));
        game.assertIllegal(CANNOT_CAST, () -> game.cast(BOB, "#b2", paying("Mountain"), targeting(ALICE)));
        game.resolve();
        game.pass();
        game.pass();
        game.cast(CAROL, "#c1", paying("Mountain"), targeting(ALICE));
        game.assertIllegal(CANNOT_CAST, () -> game.cast(CAROL, "#c2", paying("Mountain"), targeting(ALICE)));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.life(BOB)).isEqualTo(18);

        // On the next turn, each of them casts one again.
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.cast(BOB, "#b2", paying("Mountain"), targeting(CAROL));
        game.resolve();
        game.pass();
        game.cast(CAROL, "#c2", paying("Mountain"), targeting(BOB));
        game.resolve();
        game.pass();
        game.pass();
        game.cast(ALICE, "#a2", paying("Mountain"), targeting(BOB));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.life(BOB)).isEqualTo(14);
        assertThat(game.life(CAROL)).isEqualTo(18);
    }

    /** The spells that were cast before it entered count, and Rule of Law itself is one of them. */
    @CardTest("Rule of Law")
    @Rule({"601.3", "113.6"})
    void ruleOfLawCountsTheSpellsCastBeforeItEntered(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("3 Plains", "Mountain").hand("Rule of Law", "Shock#a"))
                .player(BOB, p -> p.battlefield("2 Mountain").hand("Shock#b1", "Shock#b2"))
                .player(CAROL, p -> p.battlefield("Mountain").hand("Shock#c"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Rule of Law", paying("3 Plains"));
        game.pass();
        game.cast(BOB, "#b1", paying("Mountain"), targeting(ALICE));
        game.resolve();
        game.resolve();
        assertThat(game.battlefield(ALICE)).contains("Rule of Law");

        game.assertIllegal(CANNOT_CAST, () -> game.cast(ALICE, "#a", paying("Mountain"), targeting(BOB)));
        game.pass();
        game.assertIllegal(CANNOT_CAST, () -> game.cast(BOB, "#b2", paying("Mountain"), targeting(ALICE)));
        game.pass();
        game.cast(CAROL, "#c", paying("Mountain"), targeting(BOB));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest("Rule of Law")
    @Rule({"601.3", "701.6a"})
    void ruleOfLawCountsASpellThatWasCountered(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Rule of Law", "2 Forest", "Mountain")
                                .hand("Grizzly Bears", "Shock#a"))
                .player(BOB, p -> p.battlefield("2 Island", "Mountain").hand("Remove Soul", "Shock#b"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Grizzly Bears", paying("2 Forest"));
        game.pass();
        game.cast(BOB, "Remove Soul", paying("2 Island"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");

        game.assertIllegal(CANNOT_CAST, () -> game.cast(ALICE, "#a", paying("Mountain"), targeting(BOB)));
        game.pass();
        game.assertIllegal(CANNOT_CAST, () -> game.cast(BOB, "#b", paying("Mountain"), targeting(ALICE)));
    }

    /** Playing a land and activating an ability are not casting a spell. */
    @CardTest("Rule of Law")
    @Rule({"305.1", "602.2"})
    void ruleOfLawLimitsNeitherLandsNorAbilities(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Rule of Law", "Rod of Ruin#one", "Rod of Ruin#two", "7 Mountain")
                                .hand("Shock", "Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.resolve();
        game.play(ALICE, "Forest");
        game.activate(ALICE, "#one", paying("3 Mountain"), targeting(BOB));
        game.resolve();
        game.activate(ALICE, "#two", paying("3 Mountain"), targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.battlefield(ALICE)).contains("Forest");
    }

    @CardTest("Rule of Law")
    @Rule({"113.6", "611.3a"})
    void ruleOfLawLimitsNothingOnceItIsDestroyed(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Rule of Law", "2 Mountain").hand("Shock#a1", "Shock#a2"))
                .player(BOB, p -> p.battlefield("Plains", "Mountain").hand("Demystify", "Shock#b"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#a1", paying("Mountain"), targeting(BOB));
        game.resolve();
        game.assertIllegal(CANNOT_CAST, () -> game.cast(ALICE, "#a2", paying("Mountain"), targeting(BOB)));
        game.pass();
        game.cast(BOB, "Demystify", paying("Plains"), targeting("Rule of Law"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains("Rule of Law");

        game.cast(ALICE, "#a2", paying("Mountain"), targeting(BOB));
        game.resolve();
        game.pass();
        game.cast(BOB, "#b", paying("Mountain"), targeting(ALICE));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    // ---------------------------------------------------------------- Platinum Angel

    @CardTest("Platinum Angel")
    @Rule({"702.9b", "509.1b"})
    void platinumAngelFlies(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Platinum Angel", "Eager Cadet"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Platinum Angel")).hasPowerToughness(4, 4).has("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Platinum Angel", "Eager Cadet"));
        game.assertIllegal(
                "cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Platinum Angel")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Eager Cadet"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(16);
    }

    @CardTest("Platinum Angel")
    @Rule({"101.2", "104.3b", "704.5a"})
    void platinumAngelKeepsItsControllerInTheGameWithNoLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Platinum Angel").life(2))
                .player(BOB, p -> p.battlefield("2 Mountain").hand("2 Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isZero();
        assertThat(game.winner()).isEmpty();

        // The damage still makes the player lose life, below 0.
        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(-2);
        assertThat(game.winner()).isEmpty();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.winner()).isEmpty();
        assertThat(game.activePlayer()).isEqualTo(ALICE);
    }

    @CardTest("Platinum Angel")
    @Rule({"101.2", "104.3c", "121.4", "704.5b"})
    void platinumAngelKeepsItsControllerInTheGameWithAnEmptyLibrary(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Platinum Angel").library())
                .player(BOB)
                .startAt(ALICE, UPKEEP);

        game.advanceTo(PRECOMBAT_MAIN);
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.winner()).isEmpty();

        // And again on the next turn of that player.
        game.advanceTo(ALICE, PRECOMBAT_MAIN);
        assertThat(game.winner()).isEmpty();
        assertThat(game.hand(BOB)).hasSize(1);
    }

    @CardTest("Platinum Angel")
    @Rule({"104.3b", "104.2a", "109.5"})
    void platinumAngelDoesNotKeepAnOpponentInTheGame(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.life(2))
                .player(BOB, p -> p.battlefield("Platinum Angel", "Mountain").hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();

        assertThat(game.winner()).contains(BOB);
    }

    /** A player wins when every opponent has left the game: this is not a way of winning that an effect stops. */
    @CardTest("Platinum Angel")
    @Rule("104.2a")
    void platinumAngelsControllerWinsWhenTheOpponentLoses(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Platinum Angel", "Mountain").hand("Shock"))
                .player(BOB, p -> p.life(2))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.resolve();

        assertThat(game.winner()).contains(ALICE);
    }

    /** With an Angel on each side, neither player loses, and so neither wins. */
    @CardTest("Platinum Angel")
    @Rule({"101.2", "104.3b", "104.2a"})
    void platinumAngelOnEachSideKeepsBothPlayersInTheGame(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Platinum Angel", "2 Mountain")
                                .hand("Shock#a")
                                .life(2))
                .player(
                        BOB,
                        p -> p.battlefield("Platinum Angel", "2 Mountain")
                                .hand("Shock#b")
                                .life(2))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#a", paying("Mountain"), targeting(BOB));
        game.resolve();
        game.pass();
        game.cast(BOB, "#b", paying("Mountain"), targeting(ALICE));
        game.resolve();

        assertThat(game.life(ALICE)).isZero();
        assertThat(game.life(BOB)).isZero();
        assertThat(game.winner()).isEmpty();
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.winner()).isEmpty();
    }

    @CardTest("Platinum Angel")
    @Rule({"704.5a", "704.3", "113.6"})
    void platinumAngelsControllerLosesWithNoLifeOnceItIsDestroyed(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Platinum Angel").life(2))
                .player(BOB, p -> p.battlefield("3 Mountain").hand("Shock", "Shatter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.winner()).isEmpty();

        game.pass();
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Platinum Angel"));
        assertThat(game.winner()).isEmpty();
        game.resolve();

        assertThat(game.winner()).contains(BOB);
    }

    /**
     * A draw from an empty library only counts until the next check of the state-based actions. So the player who drew
     * under the Angel does not lose when it is destroyed later, and loses at the next draw.
     */
    @CardTest("Platinum Angel")
    @Rule({"704.5b", "121.4"})
    void platinumAngelsControllerLosesAtTheNextDrawOnceItIsDestroyed(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Platinum Angel").library())
                .player(BOB, p -> p.battlefield("2 Mountain").hand("Shatter"))
                .startAt(ALICE, UPKEEP);

        game.advanceTo(PRECOMBAT_MAIN);
        game.pass();
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Platinum Angel"));
        game.resolve();
        assertThat(game.graveyard(ALICE)).contains("Platinum Angel");
        assertThat(game.winner()).isEmpty();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.winner()).isEmpty();
        game.pass();
        game.pass();

        assertThat(game.winner()).contains(BOB);
    }

    @CardTest("Platinum Angel")
    @Rule({"104.3a", "104.2a"})
    void platinumAngelsControllerCanConcede(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Platinum Angel"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.concede(ALICE);

        assertThat(game.winner()).contains(BOB);
    }

    /** Of three players, the one without the Angel loses, and the game goes on between the two others. */
    @CardTest("Platinum Angel")
    @Rule({"104.3b", "104.2a", "800.4"})
    void platinumAngelKeepsOnlyItsControllerAmongThreePlayers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Platinum Angel").life(2))
                .player(BOB, p -> p.battlefield("2 Mountain").hand("2 Shock"))
                .player(CAROL, p -> p.life(2))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting(CAROL));
        game.resolve();
        assertThat(game.winner()).isEmpty();

        game.pass();
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isZero();
        assertThat(game.winner()).isEmpty();

        // Carol has left the game: the turn of Bob is followed by the turn of Alice.
        game.advanceTo(BOB, UPKEEP);
        game.advanceTo(UPKEEP);
        assertThat(game.activePlayer()).isEqualTo(ALICE);
        assertThat(game.winner()).isEmpty();
    }

    // ---------------------------------------------------------------- Arrest

    @CardTest("Arrest")
    @Rule({"303.4a", "508.1c"})
    void arrestKeepsTheEnchantedCreatureFromAttacking(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("3 Plains").hand("Arrest"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Arrest", paying("3 Plains"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.permanent("Arrest")).isAttachedTo("Hill Giant").isControlledBy(ALICE);
        assertThat(game.permanent("Hill Giant")).isUntapped().isControlledBy(BOB);

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant")));
        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant", "Grizzly Bears")));
        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Arrest")
    @Rule("509.1b")
    void arrestKeepsTheEnchantedCreatureFromBlocking(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Savannah Lions"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears").attached("Arrest", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Savannah Lions"));
        game.assertIllegal(
                "cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Hill Giant", "Savannah Lions")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Savannah Lions"));

        assertThat(game.permanent("Grizzly Bears")).isBlocking();
        assertThat(game.permanent("Hill Giant")).isNotInCombat();
    }

    /** The ability of a creature that produces mana is an activated ability too. */
    @CardTest("Arrest")
    @Rule({"602.5", "605.1a"})
    void arrestKeepsTheActivatedAbilitiesFromBeingActivated(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Anaba Shaman#held", "Anaba Shaman#free", "Copper Myr", "3 Mountain")
                                .hand("Giant Growth"))
                .player(BOB, p -> p.attached("Arrest#one", "#held").attached("Arrest#two", "Copper Myr"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_ACTIVATE, () -> game.activate(ALICE, "#held", paying("Mountain"), targeting(BOB)));
        game.assertIllegal(CANNOT_ACTIVATE, () -> game.activate(ALICE, "Copper Myr"));
        game.assertIllegal(
                "Copper Myr",
                () -> game.cast(ALICE, "Giant Growth", paying("Copper Myr"), targeting("Anaba Shaman#free")));
        assertThat(game.permanent("#held")).isUntapped();
        assertThat(game.permanent("Copper Myr")).isUntapped();
        assertThat(game.mana(ALICE)).isEmpty();

        // The same ability of a creature that is not enchanted works.
        game.activate(ALICE, "#free", paying("Mountain"), targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);
    }

    /**
     * Equip is an ability of the Equipment, so the enchanted creature can still be equipped. An activated ability that
     * the Equipment gives to the creature is one of "its activated abilities".
     */
    @CardTest("Arrest")
    @Rule({"602.5", "702.6a", "113.1a"})
    void arrestStopsAGrantedAbilityButNotTheEquipment(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Grizzly Bears", "Viridian Longbow", "3 Forest"))
                .player(BOB, p -> p.attached("Arrest", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Viridian Longbow", paying("3 Forest"), targeting("Grizzly Bears"));
        game.resolve();
        assertThat(game.permanent("Viridian Longbow")).isAttachedTo("Grizzly Bears");

        game.assertIllegal(CANNOT_ACTIVATE, () -> game.activate(ALICE, "Grizzly Bears", targeting(BOB)));
        assertThat(game.permanent("Grizzly Bears")).isUntapped();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Arrest")
    @Rule({"604.1", "603.2a"})
    void arrestLeavesStaticAbilitiesAlone(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Elvish Champion", "Elvish Pioneer"))
                .player(BOB, p -> p.attached("Arrest", "Elvish Champion"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent("Elvish Pioneer")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Elvish Champion")).hasPowerToughness(2, 2);
    }

    @CardTest("Arrest")
    @Rule({"702.5a", "303.4a"})
    void arrestEnchantsOnlyACreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("3 Plains").hand("Arrest"))
                .player(BOB, p -> p.battlefield("Spellbook", "Forest", "Copper Myr"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Spellbook",
                () -> game.cast(ALICE, "Arrest", paying("3 Plains"), targeting("Spellbook")));
        game.assertIllegal(
                "cannot choose Forest", () -> game.cast(ALICE, "Arrest", paying("3 Plains"), targeting("Forest")));
        game.cast(ALICE, "Arrest", paying("3 Plains"), targeting("Copper Myr"));
        game.resolve();

        assertThat(game.permanent("Arrest")).isAttachedTo("Copper Myr");
    }

    @CardTest("Arrest")
    @Rule({"611.3a", "704.5m"})
    void arrestEndsWhenItLeavesTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Anaba Shaman", "Mountain", "Plains").hand("Demystify"))
                .player(BOB, p -> p.attached("Arrest", "Anaba Shaman"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                CANNOT_ACTIVATE, () -> game.activate(ALICE, "Anaba Shaman", paying("Mountain"), targeting(BOB)));
        game.cast(ALICE, "Demystify", paying("Plains"), targeting("Arrest"));
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Arrest");

        game.activate(ALICE, "Anaba Shaman", paying("Mountain"), targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);

        game.advanceTo(BOB, UPKEEP);
        game.advanceTo(ALICE, DECLARE_ATTACKERS, attacking("Anaba Shaman"));
        assertThat(game.permanent("Anaba Shaman")).isAttacking();
    }

    // ---------------------------------------------------------------- Damping Matrix

    @CardTest("Damping Matrix")
    @Rule({"101.2", "602.5"})
    void dampingMatrixStopsTheAbilitiesOfArtifactsAndCreaturesOfEveryPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Damping Matrix", "Rod of Ruin#alice", "Anaba Shaman", "4 Mountain"))
                .player(BOB, p -> p.battlefield("Rod of Ruin#bob", "Master Decoy", "3 Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(CANNOT_ACTIVATE, () -> game.activate(ALICE, "#alice", paying("3 Mountain"), targeting(BOB)));
        game.assertIllegal(
                CANNOT_ACTIVATE, () -> game.activate(ALICE, "Anaba Shaman", paying("Mountain"), targeting(BOB)));
        game.pass();
        game.assertIllegal(CANNOT_ACTIVATE, () -> game.activate(BOB, "#bob", paying("3 Plains"), targeting(ALICE)));
        game.assertIllegal(
                CANNOT_ACTIVATE, () -> game.activate(BOB, "Master Decoy", paying("Plains"), targeting("Anaba Shaman")));

        assertThat(game.permanent("#alice")).isUntapped();
        assertThat(game.permanent("#bob")).isUntapped();
        assertThat(game.permanent("Anaba Shaman")).isUntapped();
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Damping Matrix")
    @Rule("605.1a")
    void dampingMatrixAllowsManaAbilities(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Damping Matrix", "Copper Myr", "Vine Trellis", "Talisman of Dominance#one")
                                .battlefield("Talisman of Dominance#two")
                                .hand("Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Talisman of Dominance#one: 1");
        game.activate(ALICE, "Talisman of Dominance#two: 2", producing("blue"));
        assertThat(game.mana(ALICE)).isEqualTo("{U}{C}");
        assertThat(game.life(ALICE)).isEqualTo(19);

        game.cast(ALICE, "Grizzly Bears", paying("Copper Myr", "Vine Trellis"), spending("{G}{G}"));
        game.resolve();
        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears");
        assertThat(game.permanent("Copper Myr")).isTapped();
        assertThat(game.permanent("Vine Trellis")).isTapped();
    }

    @CardTest("Damping Matrix")
    @Rule({"602.5", "702.6a"})
    void dampingMatrixStopsEquipAbilities(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Damping Matrix", "Bonesplitter", "Grizzly Bears", "Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                CANNOT_ACTIVATE,
                () -> game.activate(ALICE, "Bonesplitter", paying("Forest"), targeting("Grizzly Bears")));

        assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
        assertThat(game.permanent("Forest")).isUntapped();
    }

    /**
     * A land is neither an artifact nor a creature, so its ability can be activated. Once Stalking Stones is an
     * artifact creature, the same ability cannot be activated any more, but its mana ability still can.
     */
    @CardTest("Damping Matrix")
    @Rule({"602.5", "605.1a", "109.2"})
    void dampingMatrixStopsALandOnlyOnceItIsAnArtifactCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Damping Matrix", "Stalking Stones", "12 Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Stalking Stones: 2", paying("6 Forest"));
        game.resolve();
        assertThat(game.permanent("Stalking Stones"))
                .hasPowerToughness(3, 3)
                .hasExactTypes("land", "artifact", "creature", "elemental");

        game.assertIllegal(CANNOT_ACTIVATE, () -> game.activate(ALICE, "Stalking Stones: 2", paying("6 Forest")));
        game.activate(ALICE, "Stalking Stones: 1");
        assertThat(game.mana(ALICE)).isEqualTo("{C}");
    }

    @CardTest("Damping Matrix")
    @Rule({"603.2a", "109.2"})
    void dampingMatrixLeavesTriggeredAbilitiesAlone(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Damping Matrix", "Farsight Mask"))
                .player(BOB, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Farsight Mask");
        game.resolve(accepting());

        assertThat(game.hand(ALICE)).hasSize(1);
    }

    @CardTest("Damping Matrix")
    @Rule({"113.6", "611.3a"})
    void dampingMatrixStopsNothingOnceItIsDestroyed(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Damping Matrix", "Rod of Ruin", "5 Mountain")
                                .hand("Shatter"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                CANNOT_ACTIVATE, () -> game.activate(ALICE, "Rod of Ruin", paying("3 Mountain"), targeting(BOB)));
        game.cast(ALICE, "Shatter", paying("2 Mountain"), targeting("Damping Matrix"));
        game.resolve();
        game.activate(ALICE, "Rod of Ruin", paying("3 Mountain"), targeting(BOB));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
    }

    // ---------------------------------------------------------------- Assert Authority

    @CardTest("Assert Authority")
    @Rule({"701.6a", "614.1a", "400.3"})
    void assertAuthorityCountersTheSpellAndExilesIt(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("7 Island").hand("Assert Authority"))
                .player(BOB, p -> p.battlefield("4 Mountain").hand("Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Hill Giant", paying("4 Mountain"));
        game.pass();
        game.cast(ALICE, "Assert Authority", paying("7 Island"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.exile(BOB)).containsExactly("Hill Giant");
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.battlefield(BOB)).doesNotContain("Hill Giant");
        assertThat(game.exile(ALICE)).isEmpty();
        assertThat(game.graveyard(ALICE)).containsExactly("Assert Authority");
    }

    @CardTest("Assert Authority")
    @Rule({"701.6a", "608.2n"})
    void assertAuthorityExilesAnInstantAndItsEffectNeverHappens(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("7 Island").hand("Assert Authority"))
                .player(BOB, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.pass();
        game.cast(ALICE, "Assert Authority", paying("7 Island"), targeting("Shock"));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.exile(BOB)).containsExactly("Shock");
        assertThat(game.graveyard(BOB)).isEmpty();
    }

    @CardTest("Assert Authority")
    @Rule({"702.41a", "601.2f"})
    void assertAuthorityCostsLessForEachArtifactOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Spellbook", "Ornithopter", "Rod of Ruin", "4 Island")
                                .hand("Assert Authority"))
                .player(BOB, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.pass();
        game.assertIllegal(
                "cannot pay", () -> game.cast(ALICE, "Assert Authority", paying("3 Island"), targeting("Shock")));
        game.cast(ALICE, "Assert Authority", paying("4 Island"), targeting("Shock"));
        game.resolve();

        assertThat(game.exile(BOB)).containsExactly("Shock");
    }

    @CardTest("Assert Authority")
    @Rule({"702.41a", "109.5"})
    void assertAuthorityDoesNotCountTheArtifactsOfAnOpponent(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("6 Island").hand("Assert Authority"))
                .player(
                        BOB,
                        p -> p.battlefield("Spellbook", "Ornithopter", "Rod of Ruin", "Mountain")
                                .hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.pass();
        game.assertIllegal(
                "cannot pay", () -> game.cast(ALICE, "Assert Authority", paying("6 Island"), targeting("Shock")));
    }

    /** Affinity reduces only the generic mana: with seven artifacts, the spell still costs {U}{U}. */
    @CardTest("Assert Authority")
    @Rule({"702.41a", "601.2f"})
    void assertAuthorityStillCostsItsColoredMana(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("7 Spellbook", "Island", "Forest", "Mountain")
                                .hand("Assert Authority"))
                .player(BOB, p -> p.battlefield("Mountain#bob").hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("#bob"), targeting(ALICE));
        game.pass();
        game.assertIllegal(
                "cannot pay", () -> game.cast(ALICE, "Assert Authority", paying("Island"), targeting("Shock")));
        game.assertIllegal(
                "cannot pay",
                () -> game.cast(ALICE, "Assert Authority", paying("Island", "Forest"), targeting("Shock")));
    }

    @CardTest("Assert Authority")
    @Rule("115.1")
    void assertAuthorityTargetsOnlyASpell(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("7 Island").hand("Assert Authority"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "3 Mountain"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.activate(BOB, "Rod of Ruin", paying("3 Mountain"), targeting(ALICE));
        game.pass();

        game.assertIllegal(
                "no legal targets",
                () -> game.cast(ALICE, "Assert Authority", paying("7 Island"), targeting("ability of Rod of Ruin")));
    }

    // ---------------------------------------------------------------- Temporal Cascade

    @CardTest("Temporal Cascade")
    @Rule({"700.2a", "701.24a", "608.2n"})
    void temporalCascadeMakesEachPlayerShuffleTheirHandAndGraveyardIntoTheirLibrary(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("7 Island", "Grizzly Bears")
                                .hand("Temporal Cascade", "Shock")
                                .graveyard("Hill Giant")
                                .exile("Craw Wurm")
                                .library("Forest", "Mountain"))
                .player(
                        BOB,
                        p -> p.hand("Terror", "Swamp").graveyard("Storm Crow").library("Spellbook"))
                .player(
                        CAROL,
                        p -> p.graveyard("Glory Seeker", "Savannah Lions").library("Plains"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Temporal Cascade", modes(1), paying("7 Island"));
        game.resolve();

        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.hand(BOB)).isEmpty();
        assertThat(game.hand(CAROL)).isEmpty();
        assertThat(game.library(ALICE)).containsExactlyInAnyOrder("Shock", "Hill Giant", "Forest", "Mountain");
        assertThat(game.library(BOB)).containsExactlyInAnyOrder("Terror", "Swamp", "Storm Crow", "Spellbook");
        assertThat(game.library(CAROL)).containsExactlyInAnyOrder("Glory Seeker", "Savannah Lions", "Plains");
        // The spell itself is still on the stack while the graveyards are shuffled away.
        assertThat(game.graveyard(ALICE)).containsExactly("Temporal Cascade");
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.graveyard(CAROL)).isEmpty();
        assertThat(game.exile(ALICE)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(ALICE)).contains("Grizzly Bears");
        assertThat(game.events())
                .contains("Alice shuffles their library", "Bob shuffles their library", "Carol shuffles their library");
    }

    @CardTest("Temporal Cascade")
    @Rule({"700.2a", "121.2"})
    void temporalCascadeMakesEachPlayerDrawSevenCards(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("7 Island")
                                .hand("Temporal Cascade", "Shock")
                                .graveyard("Hill Giant"))
                .player(BOB, p -> p.graveyard("Storm Crow"))
                .player(CAROL, p -> p.hand("Terror"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Temporal Cascade", modes(2), paying("7 Island"));
        game.resolve();

        assertThat(game.hand(ALICE)).hasSize(8).contains("Shock");
        assertThat(game.hand(BOB)).hasSize(7);
        assertThat(game.hand(CAROL)).hasSize(8).contains("Terror");
        assertThat(game.library(ALICE)).hasSize(13);
        assertThat(game.library(BOB)).hasSize(13);
        assertThat(game.library(CAROL)).hasSize(13);
        assertThat(game.graveyard(ALICE)).containsExactly("Hill Giant", "Temporal Cascade");
        assertThat(game.graveyard(BOB)).containsExactly("Storm Crow");
        assertThat(game.events()).doesNotContain("Alice shuffles their library");
    }

    /** Entwined, the players shuffle first and draw afterwards, so they can draw what they had in hand. */
    @CardTest("Temporal Cascade")
    @Rule({"702.42a", "702.42b"})
    void temporalCascadeEntwinedShufflesThenDraws(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("9 Island")
                                .hand("Temporal Cascade", "Shock", "Terror")
                                .graveyard("Hill Giant")
                                .library("Forest", "Mountain", "Swamp", "Plains", "Spellbook"))
                .player(
                        BOB,
                        p -> p.hand("Storm Crow", "Glory Seeker")
                                .graveyard("Savannah Lions", "Craw Wurm")
                                .library("Forest", "Mountain", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Temporal Cascade", modes(1, 2), paying("9 Island"));
        game.resolve();

        // Alice had eight cards in all, apart from the spell: she draws seven of them.
        assertThat(game.hand(ALICE)).hasSize(7);
        assertThat(game.library(ALICE)).hasSize(1);
        assertThat(game.graveyard(ALICE)).containsExactly("Temporal Cascade");
        // Bob had exactly seven: he draws them all, and does not lose for an empty library.
        assertThat(game.hand(BOB))
                .containsExactlyInAnyOrder(
                        "Storm Crow", "Glory Seeker", "Savannah Lions", "Craw Wurm", "Forest", "Mountain", "Swamp");
        assertThat(game.library(BOB)).isEmpty();
        assertThat(game.graveyard(BOB)).isEmpty();
        assertThat(game.winner()).isEmpty();
    }

    @CardTest("Temporal Cascade")
    @Rule({"702.42a", "601.2h"})
    void temporalCascadeNeedsTheEntwineCostForBothModes(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("8 Island").hand("Temporal Cascade"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot pay", () -> game.cast(ALICE, "Temporal Cascade", modes(1, 2), paying("8 Island")));
        game.assertIllegal("cannot pay", () -> game.cast(ALICE, "Temporal Cascade", modes(2), paying("6 Island")));
    }

    @CardTest("Temporal Cascade")
    @Rule({"104.3c", "704.5b"})
    void temporalCascadeMakesAPlayerWithFewerThanSevenCardsLose(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("7 Island").hand("Temporal Cascade"))
                .player(BOB, p -> p.library("Forest", "Mountain", "Swamp"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Temporal Cascade", modes(2), paying("7 Island"));
        game.resolve();

        assertThat(game.hand(ALICE)).hasSize(7);
        assertThat(game.winner()).contains(ALICE);
    }

    // ---------------------------------------------------------------- Blinding Beam

    @CardTest("Blinding Beam")
    @Rule({"700.2a", "701.26a"})
    void blindingBeamTapsTwoTargetCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("3 Plains", "Grizzly Bears").hand("Blinding Beam"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Craw Wurm", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Blinding Beam", modes(1), paying("3 Plains"), targeting("Grizzly Bears", "Hill Giant"));
        game.resolve();

        assertThat(game.permanent("Grizzly Bears")).isTapped();
        assertThat(game.permanent("Hill Giant")).isTapped();
        assertThat(game.permanent("Craw Wurm")).isUntapped();
        assertThat(game.permanent("Forest")).isUntapped();

        // This mode does not keep them tapped.
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).isUntapped();
    }

    @CardTest("Blinding Beam")
    @Rule({"601.2c", "115.3"})
    void blindingBeamNeedsTwoDifferentCreaturesToTap(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("3 Plains").hand("Blinding Beam"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Craw Wurm", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose",
                () -> game.cast(
                        ALICE, "Blinding Beam", modes(1), paying("3 Plains"), targeting("Hill Giant", "Hill Giant")));
        game.assertIllegal(
                "cannot choose Spellbook",
                () -> game.cast(
                        ALICE, "Blinding Beam", modes(1), paying("3 Plains"), targeting("Hill Giant", "Spellbook")));
        assertThat(game.hand(ALICE)).containsExactly("Blinding Beam");
    }

    /** With a single creature on the battlefield, the first mode has no legal targets and cannot be chosen. */
    @CardTest("Blinding Beam")
    @Rule({"700.2a", "601.2c"})
    void blindingBeamCannotTapASingleCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("4 Plains").hand("Blinding Beam"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose 1 for MODES",
                () -> game.cast(ALICE, "Blinding Beam", modes(1), paying("3 Plains"), targeting("Hill Giant")));
        game.assertIllegal(
                "cannot choose",
                () -> game.cast(
                        ALICE,
                        "Blinding Beam",
                        modes(1, 2),
                        paying("4 Plains"),
                        targeting("Hill Giant"),
                        targeting(BOB)));
        assertThat(game.hand(ALICE)).containsExactly("Blinding Beam");
    }

    @CardTest("Blinding Beam")
    @Rule({"700.2a", "502.3"})
    void blindingBeamKeepsTheCreaturesOfTheTargetPlayerTappedForOneUntapStep(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("3 Plains").tapped("Glory Seeker").hand("Blinding Beam"))
                .player(
                        BOB,
                        p -> p.battlefield("Grizzly Bears").tapped("Hill Giant", "Copper Myr", "Forest", "Rod of Ruin"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Blinding Beam", modes(2), paying("3 Plains"), targeting(BOB));
        game.resolve();
        // This mode taps nothing.
        assertThat(game.permanent("Grizzly Bears")).isUntapped();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).isTapped();
        assertThat(game.permanent("Copper Myr")).isTapped();
        assertThat(game.permanent("Forest")).isUntapped();
        assertThat(game.permanent("Rod of Ruin")).isUntapped();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();

        // The creatures of the player who cast it untap as usual.
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.permanent("Glory Seeker")).isUntapped();
        assertThat(game.permanent("Hill Giant")).isTapped();

        // Only the next untap step of the target player is concerned.
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).isUntapped();
        assertThat(game.permanent("Copper Myr")).isUntapped();
    }

    /** The effect changes a rule, so it also holds for a creature that becomes tapped after the spell resolved. */
    @CardTest("Blinding Beam")
    @Rule("611.2c")
    void blindingBeamAlsoKeepsACreatureThatWasTappedLater(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("3 Plains", "Island").hand("Blinding Beam", "Dream's Grip"))
                .player(BOB, p -> p.battlefield("Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Blinding Beam", modes(2), paying("3 Plains"), targeting(BOB));
        game.resolve();
        game.cast(ALICE, "Dream's Grip", modes(1), paying("Island"), targeting("Grizzly Bears"));
        game.resolve();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Grizzly Bears")).isTapped();
    }

    @CardTest("Blinding Beam")
    @Rule({"702.42a", "702.42b"})
    void blindingBeamEntwinedTapsTwoCreaturesThatStayTapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("4 Plains").hand("Blinding Beam"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Craw Wurm", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot pay",
                () -> game.cast(
                        ALICE,
                        "Blinding Beam",
                        modes(1, 2),
                        paying("3 Plains"),
                        targeting("Hill Giant", "Craw Wurm"),
                        targeting(BOB)));
        game.cast(
                ALICE,
                "Blinding Beam",
                modes(1, 2),
                paying("4 Plains"),
                targeting("Hill Giant", "Craw Wurm"),
                targeting(BOB));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).isTapped();
        assertThat(game.permanent("Craw Wurm")).isTapped();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).isTapped();
        assertThat(game.permanent("Craw Wurm")).isTapped();
        assertThat(game.permanent("Grizzly Bears")).isUntapped();
    }

    @CardTest("Blinding Beam")
    @Rule("502.3")
    void blindingBeamConcernsOnlyTheUntapStepOfTheTargetPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("3 Plains").hand("Blinding Beam"))
                .player(BOB, p -> p.tapped("Hill Giant"))
                .player(CAROL, p -> p.tapped("Craw Wurm"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Blinding Beam", modes(2), paying("3 Plains"), targeting(CAROL));
        game.resolve();

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Hill Giant")).isUntapped();
        game.advanceTo(CAROL, UPKEEP);
        assertThat(game.permanent("Craw Wurm")).isTapped();
        game.advanceTo(CAROL, UPKEEP);
        assertThat(game.permanent("Craw Wurm")).isUntapped();
    }

    // ---------------------------------------------------------------- Bloodscent

    @CardTest("Bloodscent")
    @Rule({"509.1c", "509.1a", "509.1b"})
    void bloodscentMakesEveryAbleCreatureBlockTheTarget(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("4 Forest", "Craw Wurm", "Hill Giant")
                                .hand("Bloodscent"))
                .player(
                        BOB,
                        p -> p.battlefield("Glory Seeker", "Savannah Lions", "Goblin Raider")
                                .tapped("Eager Cadet"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Bloodscent", paying("4 Forest"), targeting("Craw Wurm"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm", "Hill Giant"));

        game.assertIllegal("must block", () -> game.advanceTo(DECLARE_BLOCKERS));
        game.assertIllegal("must block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Glory Seeker", "Craw Wurm")));
        game.assertIllegal(
                "must block",
                () -> game.advanceTo(
                        DECLARE_BLOCKERS,
                        blocking("Glory Seeker", "Craw Wurm"),
                        blocking("Savannah Lions", "Hill Giant")));

        // The tapped creature and the one that can't block are not able to block.
        game.advanceTo(
                DECLARE_BLOCKERS, blocking("Glory Seeker", "Craw Wurm"), blocking("Savannah Lions", "Craw Wurm"));
        assertThat(game.permanent("Glory Seeker")).isBlocking();
        assertThat(game.permanent("Savannah Lions")).isBlocking();
        assertThat(game.permanent("Goblin Raider")).isNotInCombat();
        assertThat(game.permanent("Eager Cadet")).isNotInCombat();
    }

    @CardTest("Bloodscent")
    @Rule({"509.1c", "702.9b"})
    void bloodscentDoesNotConcernACreatureThatCannotBlockAFlyingTarget(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("4 Forest", "Storm Crow", "Savannah Lions")
                                .hand("Bloodscent"))
                .player(BOB, p -> p.battlefield("Giant Spider", "Grizzly Bears"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Bloodscent", paying("4 Forest"), targeting("Storm Crow"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Storm Crow", "Savannah Lions"));

        game.assertIllegal("must block", () -> game.advanceTo(DECLARE_BLOCKERS));
        game.assertIllegal(
                "must block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Giant Spider", "Savannah Lions")));
        game.assertIllegal(
                "cannot block",
                () -> game.advanceTo(
                        DECLARE_BLOCKERS,
                        blocking("Giant Spider", "Storm Crow"),
                        blocking("Grizzly Bears", "Storm Crow")));

        // Grizzly Bears is free to block the other attacker, or not to block.
        game.advanceTo(
                DECLARE_BLOCKERS, blocking("Giant Spider", "Storm Crow"), blocking("Grizzly Bears", "Savannah Lions"));
        assertThat(game.permanent("Giant Spider")).isBlocking();
        assertThat(game.permanent("Grizzly Bears")).isBlocking();
    }

    @CardTest("Bloodscent")
    @Rule("509.1c")
    void bloodscentForcesNothingWhenTheTargetDoesNotAttack(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("4 Forest", "Craw Wurm", "Hill Giant")
                                .hand("Bloodscent"))
                .player(BOB, p -> p.battlefield("Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Bloodscent", paying("4 Forest"), targeting("Craw Wurm"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(17);
        assertThat(game.battlefield(BOB)).containsExactly("Glory Seeker");
    }

    @CardTest("Bloodscent")
    @Rule({"514.2", "611.2a"})
    void bloodscentLastsUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("4 Forest", "Craw Wurm").hand("Bloodscent"))
                .player(BOB, p -> p.battlefield("Wall of Stone"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Bloodscent", paying("4 Forest"), targeting("Craw Wurm"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.assertIllegal("must block", () -> game.advanceTo(DECLARE_BLOCKERS));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Stone", "Craw Wurm"));
        assertThat(game.life(BOB)).isEqualTo(20);

        game.advanceTo(ALICE, DECLARE_ATTACKERS, attacking("Craw Wurm"));
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(14);
    }

    /** The defending player may cast it on an attacker, and then their own creatures must block it. */
    @CardTest("Bloodscent")
    @Rule({"509.1c", "117.1a"})
    void bloodscentOnAnAttackerMakesTheCreaturesOfItsControllerBlock(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("4 Forest", "Glory Seeker", "Savannah Lions")
                                .hand("Bloodscent"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Hill Giant", "Grizzly Bears"));
        game.pass();
        game.cast(ALICE, "Bloodscent", paying("4 Forest"), targeting("Hill Giant"));
        game.resolve();

        game.assertIllegal("must block", () -> game.advanceTo(DECLARE_BLOCKERS));
        game.assertIllegal(
                "must block",
                () -> game.advanceTo(
                        DECLARE_BLOCKERS,
                        blocking("Glory Seeker", "Hill Giant"),
                        blocking("Savannah Lions", "Grizzly Bears")));
        game.advanceTo(
                DECLARE_BLOCKERS, blocking("Glory Seeker", "Hill Giant"), blocking("Savannah Lions", "Hill Giant"));
        assertThat(game.permanent("Glory Seeker")).isBlocking();
        assertThat(game.permanent("Savannah Lions")).isBlocking();
    }

    /** Only the creatures of the player that the target attacks are able to block it. */
    @CardTest("Bloodscent")
    @Rule({"509.1a", "509.1c", "802.2a"})
    void bloodscentConcernsOnlyTheCreaturesOfTheDefendingPlayer(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("4 Forest", "Craw Wurm").hand("Bloodscent"))
                .player(BOB, p -> p.battlefield("Wall of Stone"))
                .player(CAROL, p -> p.battlefield("Glory Seeker"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Bloodscent", paying("4 Forest"), targeting("Craw Wurm"));
        game.resolve();
        game.advanceTo(DECLARE_ATTACKERS, attacking(BOB, "Craw Wurm"));
        game.assertIllegal("must block", () -> game.advanceTo(DECLARE_BLOCKERS));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Stone", "Craw Wurm"));

        assertThat(game.permanent("Wall of Stone")).isBlocking();
        assertThat(game.permanent("Glory Seeker")).isNotInCombat();
    }

    // ---------------------------------------------------------------- Domineer

    @CardTest("Domineer")
    @Rule({"303.4e", "613.1b", "508.1a"})
    void domineerGivesControlOfTheEnchantedArtifactCreature(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("3 Island", "Eager Cadet").hand("Domineer"))
                .player(BOB, p -> p.battlefield("Yotian Soldier", "Copper Myr"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Domineer", paying("3 Island"), targeting("Yotian Soldier"));
        assertThat(game.permanent("Yotian Soldier")).isControlledBy(BOB);
        game.resolve();

        assertThat(game.permanent("Domineer")).isAttachedTo("Yotian Soldier").isControlledBy(ALICE);
        assertThat(game.permanent("Yotian Soldier")).isControlledBy(ALICE);
        assertThat(game.permanent("Copper Myr")).isControlledBy(BOB);
        assertThat(game.battlefield(BOB)).containsExactly("Copper Myr");

        // It cannot attack on the turn on which its controller changed.
        game.assertIllegal(
                "Yotian Soldier is not among",
                () -> game.advanceTo(DECLARE_ATTACKERS, attacking("Yotian Soldier", "Eager Cadet")));
        game.advanceTo(ALICE, UPKEEP);
        game.advanceTo(DECLARE_ATTACKERS, attacking("Yotian Soldier"));
        assertThat(game.permanent("Yotian Soldier")).isAttacking();
        game.advanceTo(POSTCOMBAT_MAIN);
        assertThat(game.life(BOB)).isEqualTo(19);
    }

    @CardTest("Domineer")
    @Rule({"702.5a", "303.4a"})
    void domineerEnchantsOnlyAnArtifactCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("3 Island").hand("Domineer"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Spellbook", "Copper Myr"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Grizzly Bears",
                () -> game.cast(ALICE, "Domineer", paying("3 Island"), targeting("Grizzly Bears")));
        game.assertIllegal(
                "cannot choose Spellbook",
                () -> game.cast(ALICE, "Domineer", paying("3 Island"), targeting("Spellbook")));
    }

    @CardTest("Domineer")
    @Rule({"611.3a", "704.5m"})
    void domineerGivesTheCreatureBackWhenItLeavesTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Yotian Soldier", "Plains").hand("Demystify"))
                .player(BOB, p -> p.attached("Domineer", "Yotian Soldier"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Yotian Soldier")).isControlledBy(BOB);

        game.cast(ALICE, "Demystify", paying("Plains"), targeting("Domineer"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Domineer");
        assertThat(game.permanent("Yotian Soldier")).isControlledBy(ALICE);
    }

    /** Protection from artifacts does not concern an Aura that is not an artifact. */
    @CardTest("Domineer")
    @Rule("702.16c")
    void domineerEnchantsAnArtifactCreatureWithProtectionFromArtifacts(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("3 Island").hand("Domineer"))
                .player(BOB, p -> p.battlefield("Needlebug"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Domineer", paying("3 Island"), targeting("Needlebug"));
        game.resolve();

        assertThat(game.permanent("Domineer")).isAttachedTo("Needlebug");
        assertThat(game.permanent("Needlebug")).isControlledBy(ALICE);
    }

    // ---------------------------------------------------------------- Relic Bane

    /** "You" in the ability that the artifact gains is the controller of the artifact, not of the Aura. */
    @CardTest("Relic Bane")
    @Rule({"109.5", "603.2b", "303.4e"})
    void relicBaneMakesTheControllerOfTheArtifactLoseLifeInTheirUpkeep(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("3 Swamp").hand("Relic Bane"))
                .player(BOB, p -> p.battlefield("Spellbook#cursed", "Spellbook#other"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Relic Bane", paying("3 Swamp"), targeting("#cursed"));
        game.resolve();
        assertThat(game.permanent("Relic Bane"))
                .isAttachedTo("Spellbook#cursed")
                .isControlledBy(ALICE);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Spellbook");
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);

        // Not in the upkeep of the player who controls the Aura.
        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(20);

        game.advanceTo(BOB, UPKEEP);
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest("Relic Bane")
    @Rule({"109.5", "603.2b"})
    void relicBaneOnYourOwnArtifactMakesYouLoseLife(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Spellbook").attached("Relic Bane", "Spellbook"))
                .player(BOB)
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Relic Bane")
    @Rule({"702.5a", "303.4a"})
    void relicBaneEnchantsOnlyAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("3 Swamp").hand("Relic Bane"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Forest", "Ornithopter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose Grizzly Bears",
                () -> game.cast(ALICE, "Relic Bane", paying("3 Swamp"), targeting("Grizzly Bears")));
        game.assertIllegal(
                "cannot choose Forest", () -> game.cast(ALICE, "Relic Bane", paying("3 Swamp"), targeting("Forest")));
        game.cast(ALICE, "Relic Bane", paying("3 Swamp"), targeting("Ornithopter"));
        game.resolve();

        assertThat(game.permanent("Relic Bane")).isAttachedTo("Ornithopter");
        game.advanceTo(BOB, UPKEEP);
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest("Relic Bane")
    @Rule({"611.3a", "704.5m"})
    void relicBaneEndsWhenItLeavesTheBattlefield(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Spellbook", "Plains").hand("Demystify"))
                .player(BOB, p -> p.attached("Relic Bane", "Spellbook"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(ALICE, UPKEEP);
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);
        game.advanceTo(PRECOMBAT_MAIN);
        game.cast(ALICE, "Demystify", paying("Plains"), targeting("Relic Bane"));
        game.resolve();

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Relic Bane")
    @Rule({"113.2c", "603.3b"})
    void relicBaneTwiceOnOneArtifactTriggersTwice(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Spellbook")
                                .attached("Relic Bane#one", "Spellbook")
                                .attached("Relic Bane#two", "Spellbook"))
                .player(BOB)
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(ALICE, UPKEEP, ordering("Spellbook: 1", "Spellbook: 2"));
        assertThat(game.stack()).containsExactly("ability of Spellbook", "ability of Spellbook");
        game.resolveStack();

        assertThat(game.life(ALICE)).isEqualTo(16);
    }

    /** When another player takes the artifact, that player loses the life, in their own upkeep. */
    @CardTest("Relic Bane")
    @Rule({"109.5", "303.4e"})
    void relicBaneFollowsTheControllerOfTheArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Ornithopter"))
                .player(BOB, p -> p.attached("Relic Bane", "Ornithopter").attached("Domineer", "Ornithopter"))
                .startAt(BOB, PRECOMBAT_MAIN);
        assertThat(game.permanent("Ornithopter")).isControlledBy(BOB);

        game.advanceTo(ALICE, UPKEEP);
        assertThat(game.stack()).isEmpty();
        game.advanceTo(BOB, UPKEEP);
        assertThat(game.stack()).containsExactly("ability of Ornithopter");
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(18);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Sphere of Purity

    @CardTest("Sphere of Purity")
    @Rule({"615.1a", "120.1"})
    void sphereOfPurityPreventsOneDamageOfAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sphere of Purity"))
                .player(BOB, p -> p.battlefield("Rod of Ruin", "3 Mountain"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.activate(BOB, "Rod of Ruin", paying("3 Mountain"), targeting(ALICE));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.events()).doesNotContain("Rod of Ruin deals 1 damage to Alice");
    }

    /** Each artifact creature deals 1 damage less, and the creature that is not an artifact deals all of its damage. */
    @CardTest("Sphere of Purity")
    @Rule({"615.1a", "510.2"})
    void sphereOfPurityPreventsOneCombatDamageOfEachArtifactCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sphere of Purity"))
                .player(BOB, p -> p.battlefield("Myr Enforcer", "Yotian Soldier", "Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Myr Enforcer", "Yotian Soldier", "Hill Giant"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(ALICE)).isEqualTo(20 - 3 - 0 - 3);
        assertThat(game.events())
                .contains("Myr Enforcer deals 3 damage to Alice", "Hill Giant deals 3 damage to Alice")
                .doesNotContain("Yotian Soldier deals 1 damage to Alice");
    }

    @CardTest("Sphere of Purity")
    @Rule("615.1a")
    void sphereOfPurityDoesNotPreventTheDamageOfAnotherSource(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sphere of Purity"))
                .player(BOB, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();

        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    /** Only the damage to its controller: not to their creatures, and not to another player. */
    @CardTest("Sphere of Purity")
    @Rule({"615.1a", "109.5"})
    void sphereOfPurityProtectsOnlyItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Sphere of Purity", "Hill Giant", "Rod of Ruin#alice", "3 Mountain"))
                .player(BOB, p -> p.battlefield("Rod of Ruin#bob", "3 Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "#alice", paying("3 Mountain"), targeting(BOB));
        game.resolve();
        game.pass();
        game.activate(BOB, "#bob", paying("3 Forest"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.permanent("Hill Giant")).hasDamage(1);
    }

    /** The source of the combat damage of an equipped creature is the creature, not the Equipment. */
    @CardTest("Sphere of Purity")
    @Rule({"615.1a", "120.2a"})
    void sphereOfPurityDoesNotPreventTheDamageOfAnEquippedCreature(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sphere of Purity"))
                .player(BOB, p -> p.battlefield("Grizzly Bears").attached("Bonesplitter", "Grizzly Bears"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(ALICE)).isEqualTo(16);
    }

    @CardTest("Sphere of Purity")
    @Rule({"615.1a", "616.1"})
    void sphereOfPurityTwicePreventsTwoDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sphere of Purity#one", "Sphere of Purity#two"))
                .player(BOB, p -> p.battlefield("Myr Enforcer"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Myr Enforcer"));
        game.advanceTo(POSTCOMBAT_MAIN, choosing("#one"));

        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    /** "An artifact" is any artifact, also one of the player's own. */
    @CardTest("Sphere of Purity")
    @Rule({"615.1a", "605.3b"})
    void sphereOfPurityPreventsTheDamageOfYourOwnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Sphere of Purity", "Talisman of Dominance"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Talisman of Dominance: 2", producing("blue"));

        assertThat(game.mana(ALICE)).isEqualTo("{U}");
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Farsight Mask

    @CardTest("Farsight Mask")
    @Rule({"603.2", "603.4", "121.1"})
    void farsightMaskLetsItsControllerDrawWhenAnOpponentsSourceDealsDamageToThem(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Farsight Mask").library("Forest", "Island", "Swamp"))
                .player(BOB, p -> p.battlefield("Mountain").hand("Shock#bob"))
                .player(CAROL, p -> p.battlefield("Mountain").hand("Shock#carol"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "#bob", paying("Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Farsight Mask");
        assertThat(game.hand(ALICE)).isEmpty();
        game.resolve(accepting());
        assertThat(game.hand(ALICE)).containsExactly("Forest");

        // Every opponent counts, and the player may decline.
        game.pass();
        game.cast(CAROL, "#carol", paying("Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Farsight Mask");
        game.resolve(declining());

        assertThat(game.hand(ALICE)).containsExactly("Forest");
        assertThat(game.library(ALICE)).containsExactly("Island", "Swamp");
        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.permanent("Farsight Mask")).isUntapped();
    }

    @CardTest("Farsight Mask")
    @Rule("603.4")
    void farsightMaskDoesNotTriggerWhileItIsTapped(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.tapped("Farsight Mask"))
                .player(BOB, p -> p.battlefield("Mountain").hand("Shock"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    /** The condition is checked again when the ability resolves. */
    @CardTest("Farsight Mask")
    @Rule("603.4")
    void farsightMaskDoesNothingWhenItBecameTappedBeforeItsAbilityResolves(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Farsight Mask"))
                .player(BOB, p -> p.battlefield("Mountain", "Island").hand("Shock", "Dream's Grip"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.resolve();
        assertThat(game.stack()).containsExactly("ability of Farsight Mask");
        game.cast(BOB, "Dream's Grip", modes(1), paying("Island"), targeting("Farsight Mask"));
        game.resolve();
        assertThat(game.permanent("Farsight Mask")).isTapped();
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.hand(ALICE)).isEmpty();
    }

    /** Not for a source of its controller, and not for damage to a creature of its controller. */
    @CardTest("Farsight Mask")
    @Rule({"603.2", "109.5"})
    void farsightMaskTriggersOnlyForAnOpponentsSourceAndDamageToItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Farsight Mask", "Hill Giant", "Mountain#mine")
                                .hand("Shock#alice"))
                .player(BOB, p -> p.battlefield("Mountain#his").hand("Shock#bob"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "#alice", paying("#mine"), targeting(ALICE));
        game.resolve();
        assertThat(game.stack()).isEmpty();

        game.pass();
        game.cast(BOB, "#bob", paying("#his"), targeting("Hill Giant"));
        game.resolve();
        assertThat(game.stack()).isEmpty();
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.life(ALICE)).isEqualTo(18);
        assertThat(game.hand(ALICE)).isEmpty();
    }

    /** It is the Mask of the damaged player that triggers, not the one of the player who deals the damage. */
    @CardTest("Farsight Mask")
    @Rule({"603.2", "109.5"})
    void farsightMaskDoesNotTriggerForDamageToAnOpponent(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Farsight Mask", "Mountain").hand("Shock"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", paying("Mountain"), targeting(BOB));
        game.resolve();

        assertThat(game.stack()).isEmpty();
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    /** Two creatures that deal combat damage at the same time are two sources: it triggers twice. */
    @CardTest("Farsight Mask")
    @Rule({"603.2c", "510.2"})
    void farsightMaskTriggersOnceForEachSourceOfCombatDamage(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Farsight Mask").library("Forest", "Island", "Swamp"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Hill Giant"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Grizzly Bears", "Hill Giant"));
        game.advanceTo(COMBAT_DAMAGE, ordering("Farsight Mask: 1", "Farsight Mask: 2"));
        assertThat(game.stack()).containsExactly("ability of Farsight Mask", "ability of Farsight Mask");
        game.resolve(accepting());
        game.resolve(accepting());

        assertThat(game.life(ALICE)).isEqualTo(15);
        assertThat(game.hand(ALICE)).containsExactlyInAnyOrder("Forest", "Island");
        assertThat(game.library(ALICE)).containsExactly("Swamp");
    }

    // ---------------------------------------------------------------- Neurok Spy

    @CardTest("Neurok Spy")
    @Rule({"509.1b", "611.3a"})
    void neurokSpyCannotBeBlockedWhileTheDefendingPlayerControlsAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Neurok Spy", "Eager Cadet"))
                .player(BOB, p -> p.battlefield("Grizzly Bears", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Neurok Spy")).hasPowerToughness(2, 2);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Neurok Spy", "Eager Cadet"));
        game.assertIllegal(
                "cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Neurok Spy")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Grizzly Bears", "Eager Cadet"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(18);
    }

    /** The artifact of the attacking player does not count. */
    @CardTest("Neurok Spy")
    @Rule("509.1b")
    void neurokSpyCanBeBlockedWhenTheDefendingPlayerControlsNoArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Neurok Spy", "Spellbook"))
                .player(BOB, p -> p.battlefield("Wall of Stone"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Neurok Spy"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Stone", "Neurok Spy"));
        assertThat(game.permanent("Wall of Stone")).isBlocking();
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(20);
    }

    /** An artifact creature is an artifact that the defending player controls, so it cannot block the Spy. */
    @CardTest("Neurok Spy")
    @Rule("509.1b")
    void neurokSpyCannotBeBlockedByTheOnlyArtifactOfTheDefendingPlayer(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Neurok Spy", "Eager Cadet"))
                .player(BOB, p -> p.battlefield("Steel Wall"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Neurok Spy", "Eager Cadet"));
        game.assertIllegal(
                "cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Steel Wall", "Neurok Spy")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Steel Wall", "Eager Cadet"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(18);
    }

    /** The defending player is the one that the Spy attacks: the artifact of a third player does not count. */
    @CardTest("Neurok Spy")
    @Rule({"802.2a", "509.1b"})
    void neurokSpyLooksAtThePlayerItAttacks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Neurok Spy#first", "Neurok Spy#second"))
                .player(BOB, p -> p.battlefield("Wall of Stone#bob"))
                .player(CAROL, p -> p.battlefield("Wall of Stone#carol", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(BOB, "#first"), attacking(CAROL, "#second"));
        game.assertIllegal(
                "cannot block",
                () -> game.advanceTo(DECLARE_BLOCKERS, blocking("#bob", "#first"), blocking("#carol", "#second")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("#bob", "#first"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.life(CAROL)).isEqualTo(18);
    }

    /** Once it is blocked, an artifact that arrives does not make it unblocked. */
    @CardTest("Neurok Spy")
    @Rule({"509.1h", "506.4a"})
    void neurokSpyStaysBlockedWhenAnArtifactArrivesAfterTheBlock(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Neurok Spy"))
                .player(BOB, p -> p.battlefield("Wall of Stone", "4 Forest").hand("Needlebug"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Neurok Spy"));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Stone", "Neurok Spy"));
        game.pass();
        game.cast(BOB, "Needlebug", paying("4 Forest"));
        game.resolve();
        assertThat(game.battlefield(BOB)).contains("Needlebug");
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Wall of Stone")).hasDamage(2);
    }

    // ---------------------------------------------------------------- Needlebug, Tel-Jilad Archers, Tel-Jilad Chosen

    @CardTest(table = PROTECTED)
    @Rule("702.16a")
    void hasProtectionFromArtifacts(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent(card)).hasPowerToughness(power, toughness).has("protection from artifacts");
    }

    /** Not by the ability of an artifact, whoever controls it. A spell that is not an artifact targets it. */
    @CardTest(table = PROTECTED)
    @Rule("702.16b")
    void cannotBeTargetedByTheAbilityOfAnArtifact(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Rod of Ruin#alice", "3 Forest"))
                .player(BOB, p -> p.battlefield("Rod of Ruin#bob", "4 Mountain").hand("Shock"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose " + card, () -> game.activate(ALICE, "#alice", paying("3 Forest"), targeting(card)));
        game.pass();
        game.assertIllegal(
                "cannot choose " + card, () -> game.activate(BOB, "#bob", paying("3 Mountain"), targeting(card)));

        game.cast(BOB, "Shock", paying("Mountain"), targeting(card));
        game.resolve();
        assertThat(game.events()).contains("Shock deals 2 damage to " + card);
    }

    @CardTest(table = PROTECTED)
    @Rule({"702.16e", "615.1"})
    void takesNoDamageFromAnArtifactCreature(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Myr Enforcer"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Myr Enforcer"));
        game.advanceTo(DECLARE_BLOCKERS, blocking(card, "Myr Enforcer"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.permanent(card)).hasDamage(0);
        assertThat(game.permanent("Myr Enforcer")).hasDamage(power);
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.events()).doesNotContain("Myr Enforcer deals 4 damage to " + card);
    }

    /** The damage of a creature that is not an artifact is dealt, even when that creature carries an Equipment. */
    @CardTest(table = PROTECTED)
    @Rule({"702.16e", "120.2a"})
    void takesTheDamageOfAnEquippedCreatureThatIsNotAnArtifact(
            Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Eager Cadet").attached("Leonin Scimitar", "Eager Cadet"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Eager Cadet"));
        game.advanceTo(DECLARE_BLOCKERS, blocking(card, "Eager Cadet"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.events()).contains("Eager Cadet deals 2 damage to " + card);
        assertThat(game.graveyard(BOB)).contains("Eager Cadet");
    }

    @CardTest(table = PROTECTED)
    @Rule({"702.16f", "509.1b"})
    void cannotBeBlockedByArtifactCreatures(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card))
                .player(BOB, p -> p.battlefield("Steel Wall", "Wall of Stone"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        game.assertIllegal("cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Steel Wall", card)));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Wall of Stone", card));

        assertThat(game.permanent("Wall of Stone")).isBlocking();
    }

    @CardTest(table = PROTECTED)
    @Rule({"702.16b", "702.16d", "702.6a"})
    void cannotBeEquipped(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card, "Glory Seeker", "Bonesplitter", "Forest"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose " + card, () -> game.activate(ALICE, "Bonesplitter", paying("Forest"), targeting(card)));
        game.activate(ALICE, "Bonesplitter", paying("Forest"), targeting("Glory Seeker"));
        game.resolve();

        assertThat(game.permanent("Bonesplitter")).isAttachedTo("Glory Seeker");
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
    }

    /** An Equipment that is attached to it anyway becomes unattached, and stays on the battlefield. */
    @CardTest(table = PROTECTED)
    @Rule({"702.16d", "704.5n"})
    void anEquipmentAttachedToItBecomesUnattached(Scenario scenario, String card, int power, int toughness) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).attached("Bonesplitter", card))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.pass();

        assertThat(game.battlefield(ALICE)).containsExactlyInAnyOrder(card, "Bonesplitter");
        assertThat(game.permanent("Bonesplitter").toString()).doesNotContain("attached to");
        assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
    }

    /** Flash: it is cast after the attackers are declared, where another creature cannot be. */
    @CardTest("Needlebug")
    @Rule({"702.8a", "117.1a", "702.16e"})
    void needlebugIsCastAtInstantSpeedAndBlocks(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("6 Forest").hand("Needlebug", "Copper Myr"))
                .player(BOB, p -> p.battlefield("Myr Enforcer"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.advanceTo(DECLARE_ATTACKERS, attacking("Myr Enforcer"));
        game.pass();
        game.assertIllegal(CANNOT_CAST, () -> game.cast(ALICE, "Copper Myr", paying("2 Forest")));
        game.cast(ALICE, "Needlebug", paying("4 Forest"));
        game.resolve();
        assertThat(game.permanent("Needlebug")).hasExactTypes("artifact", "creature", "insect");
        game.advanceTo(DECLARE_BLOCKERS, blocking("Needlebug", "Myr Enforcer"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.permanent("Needlebug")).hasDamage(0);
        assertThat(game.permanent("Myr Enforcer")).hasDamage(2);
    }

    /** Needlebug is an artifact itself, and that does not protect a creature from it. */
    @CardTest("Needlebug")
    @Rule("702.16e")
    void needlebugDealsItsDamageAsAnArtifact(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Needlebug#alice"))
                .player(BOB, p -> p.battlefield("Needlebug#bob", "Tel-Jilad Chosen"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        // Another Needlebug has protection from this one: it cannot block it.
        game.advanceTo(DECLARE_ATTACKERS, attacking("#alice"));
        game.assertIllegal("cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("#bob", "#alice")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Tel-Jilad Chosen", "#alice"));
        game.advanceTo(POSTCOMBAT_MAIN);

        // Tel-Jilad Chosen takes no damage from the artifact, and Needlebug takes 2 from the Elf.
        assertThat(game.battlefield(BOB)).containsExactlyInAnyOrder("Needlebug#bob", "Tel-Jilad Chosen");
        assertThat(game.graveyard(ALICE)).containsExactly("Needlebug#alice");
    }

    @CardTest("Tel-Jilad Archers")
    @Rule({"702.17b", "702.9b"})
    void telJiladArchersBlocksACreatureWithFlying(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Storm Crow"))
                .player(BOB, p -> p.battlefield("Tel-Jilad Archers", "Tel-Jilad Chosen"))
                .startAt(ALICE, PRECOMBAT_MAIN);
        assertThat(game.permanent("Tel-Jilad Archers")).has("reach").doesNotHave("flying");

        game.advanceTo(DECLARE_ATTACKERS, attacking("Storm Crow"));
        game.assertIllegal(
                "cannot block", () -> game.advanceTo(DECLARE_BLOCKERS, blocking("Tel-Jilad Chosen", "Storm Crow")));
        game.advanceTo(DECLARE_BLOCKERS, blocking("Tel-Jilad Archers", "Storm Crow"));
        game.advanceTo(POSTCOMBAT_MAIN);

        assertThat(game.graveyard(ALICE)).containsExactly("Storm Crow");
        assertThat(game.permanent("Tel-Jilad Archers")).hasDamage(1);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    // ---------------------------------------------------------------- Irradiate

    @CardTest("Irradiate")
    @Rule({"613.4c", "514.2", "608.2h"})
    void irradiateGivesMinusOneMinusOneForEachArtifactUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("4 Swamp", "Spellbook", "Rod of Ruin")
                                .hand("Irradiate"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Irradiate", paying("4 Swamp"), targeting("Craw Wurm"));
        assertThat(game.permanent("Craw Wurm")).hasPowerToughness(6, 4);
        game.resolve();

        assertThat(game.permanent("Craw Wurm")).hasPowerToughness(4, 2);
        assertThat(game.permanent("Hill Giant")).hasPowerToughness(3, 3);
        assertThat(game.graveyard(ALICE)).containsExactly("Irradiate");

        game.advanceTo(BOB, UPKEEP);
        assertThat(game.permanent("Craw Wurm")).hasPowerToughness(6, 4);
    }

    @CardTest("Irradiate")
    @Rule({"109.5", "608.2h"})
    void irradiateCountsOnlyTheArtifactsOfItsController(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("8 Swamp", "Spellbook").hand("2 Irradiate"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Rod of Ruin", "Ornithopter", "Millstone"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Irradiate", paying("4 Swamp"), targeting("Craw Wurm"));
        game.resolve();
        assertThat(game.permanent("Craw Wurm")).hasPowerToughness(5, 3);

        // Two of them add up.
        game.cast(ALICE, "Irradiate", paying("4 Swamp"), targeting("Craw Wurm"));
        game.resolve();
        assertThat(game.permanent("Craw Wurm")).hasPowerToughness(4, 2);
    }

    @CardTest("Irradiate")
    @Rule("608.2h")
    void irradiateChangesNothingWithoutArtifacts(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("4 Swamp").hand("Irradiate"))
                .player(BOB, p -> p.battlefield("Savannah Lions", "Spellbook"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Irradiate", paying("4 Swamp"), targeting("Savannah Lions"));
        game.resolve();

        assertThat(game.permanent("Savannah Lions")).hasPowerToughness(2, 1);
    }

    @CardTest("Irradiate")
    @Rule("704.5f")
    void irradiateKillsACreatureWhoseToughnessBecomesZero(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("4 Swamp", "Spellbook", "Ornithopter", "Copper Myr")
                                .hand("Irradiate"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Irradiate", paying("4 Swamp"), targeting("Hill Giant"));
        game.resolve();

        assertThat(game.graveyard(BOB)).containsExactly("Hill Giant");
    }

    /** The artifacts are counted once, when the spell resolves: neither when it is cast, nor afterwards. */
    @CardTest("Irradiate")
    @Rule({"608.2h", "611.2c"})
    void irradiateCountsTheArtifactsWhenItResolves(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("4 Swamp", "Rod of Ruin", "Millstone")
                                .hand("Irradiate", "2 Spellbook"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "2 Mountain").hand("Shatter"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Irradiate", paying("4 Swamp"), targeting("Craw Wurm"));
        game.pass();
        game.cast(BOB, "Shatter", paying("2 Mountain"), targeting("Millstone"));
        game.resolve();
        game.resolve();
        assertThat(game.permanent("Craw Wurm")).hasPowerToughness(5, 3);

        game.cast(ALICE, "Spellbook");
        game.resolve();
        game.cast(ALICE, "Spellbook");
        game.resolve();
        assertThat(game.permanent("Craw Wurm")).hasPowerToughness(5, 3);
    }

    /** An artifact creature is an artifact, so the target counts itself when its controller casts the spell. */
    @CardTest("Irradiate")
    @Rule("608.2h")
    void irradiateCountsArtifactCreaturesAndTheTargetItself(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("4 Swamp", "Yotian Soldier", "Ornithopter")
                                .hand("Irradiate"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Irradiate", paying("4 Swamp"), targeting("Yotian Soldier"));
        game.resolve();

        assertThat(game.permanent("Yotian Soldier")).hasPowerToughness(-1, 2);
        assertThat(game.permanent("Ornithopter")).hasPowerToughness(0, 2);
    }
}
