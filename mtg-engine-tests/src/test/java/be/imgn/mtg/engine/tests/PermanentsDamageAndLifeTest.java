package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.accepting;
import static be.imgn.mtg.engine.testing.Answers.assigning;
import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.Answers.blocking;
import static be.imgn.mtg.engine.testing.Answers.by;
import static be.imgn.mtg.engine.testing.Answers.choosing;
import static be.imgn.mtg.engine.testing.Answers.declining;
import static be.imgn.mtg.engine.testing.Answers.discarding;
import static be.imgn.mtg.engine.testing.Answers.modes;
import static be.imgn.mtg.engine.testing.Answers.ordering;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.sacrificing;
import static be.imgn.mtg.engine.testing.Answers.spending;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.to;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Step.BEGINNING_OF_COMBAT;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.POSTCOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

class PermanentsDamageAndLifeTest {
    @CardTest(table = """
            Aladdin's Ring | {C}{C}{C}{C}{C}{C}{C}{C} | 4
            Rod of Ruin    | {C}{C}{C}                | 1
            """)
    @Rule({"115.4", "120.3a"})
    void artifactDamagesAPlayer(Scenario scenario, String artifact, String mana, int damage) {
        var game = scenario.player(ALICE, p -> p.battlefield(artifact, "Forest").mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, artifact, targeting("Forest")));
        game.activate(ALICE, artifact, targeting(BOB));
        assertThat(game.permanent(artifact)).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(20 - damage);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }

    @CardTest(table = """
            Aladdin's Ring | {C}{C}{C}{C}{C}{C}{C}{C} | 4
            Rod of Ruin    | {C}{C}{C}                | 1
            """)
    @Rule("120.3e")
    void artifactDamagesACreature(Scenario scenario, String artifact, String mana, int damage) {
        var game = scenario.player(ALICE, p -> p.battlefield(artifact).mana(mana))
                .player(BOB, p -> p.battlefield("Enormous Baloth"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, artifact, targeting("Enormous Baloth"));
        game.resolve();
        assertThat(game.permanent("Enormous Baloth")).hasDamage(damage);
        assertThat(game.life(BOB)).isEqualTo(20);
    }

    @CardTest("Urza's Armor")
    @Rule("615.10")
    void urzasArmorPreventsOneDamageOfEachSource(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Urza's Armor"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Grizzly Bears", "Eager Cadet"))
                .startAt(BOB, BEGINNING_OF_COMBAT);

        game.advanceTo(COMBAT_DAMAGE, attacking("Hill Giant", "Grizzly Bears", "Eager Cadet"));
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    @CardTest("Urza's Armor")
    @Rule("615.10")
    void urzasArmorProtectsOnlyYou(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Urza's Armor", "Enormous Baloth"))
                .player(BOB, p -> p.hand("Inferno").mana("{R}{R}{R}{R}{R}{R}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Inferno");
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(15);
        assertThat(game.life(BOB)).isEqualTo(14);
        assertThat(game.permanent("Enormous Baloth")).hasDamage(6);
    }

    @CardTest("Seismic Assault")
    @Rule("701.9a")
    void seismicAssaultThrowsLands(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Forest", "Coastal Tower", "Shock").battlefield("Seismic Assault"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose", () -> game.activate(ALICE, "Seismic Assault", targeting(BOB), discarding("Shock")));

        game.activate(ALICE, "Seismic Assault", targeting(BOB), discarding("Forest"));
        assertThat(game.graveyard(ALICE)).containsExactly("Forest");
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(18);

        game.activate(ALICE, "Seismic Assault", targeting("Hill Giant"), discarding("Coastal Tower"));
        game.resolve();
        assertThat(game.permanent("Hill Giant")).hasDamage(2);
        assertThat(game.hand(ALICE)).containsExactly("Shock");
        assertThat(game.permanent("Seismic Assault")).isUntapped();
    }

    @CardTest("Death Pits of Rath")
    @Rule("120.4b")
    void deathPitsDestroyDamagedCreatures(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Death Pits of Rath", "Rod of Ruin")
                                .hand("Shock")
                                .mana("{C}{C}{C}{R}"))
                .player(BOB, p -> p.battlefield("Craw Wurm", "Enormous Baloth"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Rod of Ruin", spending("{C}{C}{C}"), targeting("Craw Wurm"));
        game.resolve();
        assertThat(game.permanent("Craw Wurm")).hasDamage(1);
        assertThat(game.stack()).containsExactly("ability of Death Pits of Rath");
        game.resolve();
        assertThat(game.graveyard(BOB)).containsExactly("Craw Wurm");
        assertThat(game.battlefield(BOB)).containsExactly("Enormous Baloth");

        game.cast(ALICE, "Shock", targeting(BOB));
        game.resolve();
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Death Pits of Rath")
    @Rule("701.19c")
    void deathPitsPreventRegeneration(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Death Pits of Rath", "Rod of Ruin", "3 Mountain"))
                .player(BOB, p -> p.battlefield("Horned Troll", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Rod of Ruin", paying("3 Mountain"), targeting("Horned Troll"));
        game.pass();
        game.activate(BOB, "Horned Troll", paying("Forest"));
        game.resolveStack();
        assertThat(game.graveyard(BOB)).containsExactly("Horned Troll");
    }

    @CardTest("Fodder Cannon")
    @Rule({"601.2h", "701.21a"})
    void fodderCannonSacrificesACreatureToDamageAnother(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Fodder Cannon", "Eager Cadet", "Hill Giant")
                                .mana("{C}{C}{C}{C}"))
                .player(BOB, p -> p.battlefield("Enormous Baloth"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal(
                "cannot choose",
                () -> game.activate(ALICE, "Fodder Cannon", targeting(BOB), sacrificing("Eager Cadet")));
        game.assertIllegal(
                "cannot choose",
                () -> game.activate(
                        ALICE, "Fodder Cannon", targeting("Enormous Baloth"), sacrificing("Enormous Baloth")));

        game.activate(ALICE, "Fodder Cannon", targeting("Enormous Baloth"), sacrificing("Eager Cadet"));
        assertThat(game.graveyard(ALICE)).containsExactly("Eager Cadet");
        assertThat(game.permanent("Fodder Cannon")).isTapped();
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();
        assertThat(game.permanent("Enormous Baloth")).hasDamage(4);
        assertThat(game.battlefield(ALICE)).containsExactly("Fodder Cannon", "Hill Giant");
    }

    @CardTest(table = """
            Circle of Protection: White | Glory Seeker  | Grizzly Bears
            Circle of Protection: Blue  | Coral Eel     | Grizzly Bears
            Circle of Protection: Black | Scathe Zombies| Grizzly Bears
            Circle of Protection: Red   | Goblin Raider | Grizzly Bears
            Circle of Protection: Green | Grizzly Bears | Glory Seeker
            """)
    @Rule({"609.7a", "615.6"})
    void circlePreventsTheDamageOfOneSourceOfItsColor(Scenario scenario, String circle, String source, String other) {
        var game = scenario.player(ALICE, p -> p.battlefield(circle, "Plains"))
                .player(BOB, p -> p.battlefield(source + "#chosen", source + "#ignored", other))
                .startAt(BOB, BEGINNING_OF_COMBAT);

        game.advanceTo(DECLARE_ATTACKERS, attacking("#chosen", "#ignored", other));
        game.pass();
        game.activate(ALICE, circle, paying("Plains"));
        game.pass();
        game.assertIllegal("cannot choose", () -> game.pass(choosing(other)));
        game.pass(choosing("#chosen"));

        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(ALICE)).isEqualTo(16);
        assertThat(game.events())
                .contains(other + " deals 2 damage to Alice")
                .contains(source + "#ignored deals 2 damage to Alice")
                .doesNotContain(source + "#chosen deals 2 damage to Alice");
    }

    @CardTest("Circle of Protection: Red")
    @Rule({"609.7b", "615.8", "615.6"})
    void circleWaitsForDamageToYouAndPreventsItOnce(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Circle of Protection: Red", "Plains", "Wall of Stone"))
                .player(BOB, p -> p.battlefield("Goblin Chariot", "8 Mountain").hand("2 Relentless Assault"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.activate(ALICE, "Circle of Protection: Red", paying("Plains"));
        game.resolve(choosing("Goblin Chariot"));

        game.advanceTo(COMBAT_DAMAGE, attacking("Goblin Chariot"), blocking("Wall of Stone", "Goblin Chariot"));
        assertThat(game.permanent("Wall of Stone")).hasDamage(2);

        game.advanceTo(POSTCOMBAT_MAIN);
        game.cast(BOB, "Relentless Assault", paying("4 Mountain"));
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE, attacking("Goblin Chariot"));
        assertThat(game.life(ALICE)).isEqualTo(20);

        game.advanceTo(POSTCOMBAT_MAIN);
        game.cast(BOB, "Relentless Assault", paying("4 Mountain"));
        game.resolve();
        game.advanceTo(COMBAT_DAMAGE, attacking("Goblin Chariot"));
        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Circle of Protection: Red")
    @Rule({"609.7b", "615.9"})
    void circleFailsIfTheSourceChangesColor(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Circle of Protection: Red", "Plains"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Distorting Lens"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.pass();
        game.activate(ALICE, "Circle of Protection: Red", paying("Plains"));
        game.resolve(choosing("Hill Giant"));
        game.activate(BOB, "Distorting Lens", targeting("Hill Giant"));
        game.resolve(choosing("blue"));

        game.advanceTo(COMBAT_DAMAGE, attacking("Hill Giant"));
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    @CardTest("Circle of Protection: Red")
    @Rule({"609.7a", "115.1c"})
    void circleCanChooseASpell(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Circle of Protection: Red", "Plains"))
                .player(
                        BOB,
                        p -> p.hand("Shock", "Lava Axe").mana("{R}{R}{R}{R}{R}").battlefield("Mountain"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Lava Axe", targeting(ALICE));
        game.cast(BOB, "Shock", paying("Mountain"), targeting(ALICE));
        game.pass();
        game.activate(ALICE, "Circle of Protection: Red", paying("Plains"));
        game.resolve(choosing("Lava Axe"));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Circle of Protection: Red")
    @Rule("514.2")
    void circleLastsUntilEndOfTurn(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Circle of Protection: Red", "Plains"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Circle of Protection: Red", paying("Plains"));
        game.resolve(choosing("Hill Giant"));
        game.advanceTo(BOB, COMBAT_DAMAGE, attacking("Hill Giant"));
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    @CardTest("Story Circle")
    @Rule({"614.1c", "607.2d", "609.7a"})
    void storyCirclePreventsDamageOfTheChosenColor(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.hand("Story Circle")
                                .battlefield("Plains", "Forest")
                                .mana("{W}{W}{W}"))
                .player(BOB, p -> p.hand("2 Shock").battlefield("Grizzly Bears").mana("{R}{R}"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Story Circle");
        game.resolve(choosing("red"));
        game.assertIllegal("", () -> game.activate(ALICE, "Story Circle", paying("Forest")));

        game.pass();
        game.cast(BOB, "Shock", targeting(ALICE));
        game.pass();
        game.activate(ALICE, "Story Circle", paying("Plains"));
        game.pass();
        game.assertIllegal("cannot choose", () -> game.pass(choosing("Grizzly Bears")));
        game.pass(choosing("Shock"));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(20);

        game.pass();
        game.cast(BOB, "Shock", targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(18);
    }

    @CardTest("Story Circle")
    @Rule({"609.7b", "615.9"})
    void storyCircleFailsIfTheSourceChangesColor(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.hand("Story Circle").battlefield("Plains").mana("{W}{W}{W}"))
                .player(BOB, p -> p.battlefield("Hill Giant", "Distorting Lens"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Story Circle");
        game.resolve(choosing("red"));

        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.pass();
        game.activate(ALICE, "Story Circle", paying("Plains"));
        game.resolve(choosing("Hill Giant"));
        game.activate(BOB, "Distorting Lens", targeting("Hill Giant"));
        game.resolve(choosing("blue"));
        assertThat(game.permanent("Hill Giant")).hasExactColors("blue");

        game.advanceTo(COMBAT_DAMAGE, attacking("Hill Giant"));
        assertThat(game.life(ALICE)).isEqualTo(17);
        assertThat(game.events()).contains("Hill Giant deals 3 damage to Alice");
    }

    @CardTest("Worship")
    @Rule({"614.6", "120.4b"})
    void worshipKeepsYouAtOneLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Worship", "Grizzly Bears").life(7))
                .player(BOB, p -> p.hand("2 Lava Axe", "Shock").mana("{R}{R}{R}{R}{R}{R}{R}{R}{R}{R}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Lava Axe", targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(2);

        game.cast(BOB, "Lava Axe", targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(1);
        assertThat(game.events())
                .filteredOn(event -> "Lava Axe deals 5 damage to Alice".equals(event))
                .hasSize(2);

        game.cast(BOB, "Shock", targeting(ALICE));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(1);
        assertThat(game.winner()).isEmpty();
    }

    @CardTest("Worship")
    @Rule("704.5a")
    void worshipNeedsACreatureOfYours(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Worship").life(5))
                .player(
                        BOB,
                        p -> p.battlefield("Grizzly Bears").hand("Lava Axe").mana("{R}{R}{R}{R}{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Lava Axe", targeting(ALICE));
        game.resolve();
        assertThat(game.winner()).contains(BOB);
    }

    @CardTest("Worship")
    @Rule("119.3")
    void worshipDoesNotStopLossOfLife(Scenario scenario) {
        var game = scenario.player(
                        ALICE, p -> p.battlefield("Worship", "Grizzly Bears").life(3))
                .player(BOB, p -> p.hand("Soul Feast").mana("{B}{B}{B}{B}{B}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Soul Feast", targeting(ALICE));
        game.resolve();
        assertThat(game.winner()).contains(BOB);
    }

    @CardTest("Furnace of Rath")
    @Rule({"614.6", "120.4b"})
    void furnaceDoublesAllDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Furnace of Rath", "Hill Giant")
                                .hand("2 Shock")
                                .mana("{R}{R}"))
                .player(BOB, p -> p.battlefield("Enormous Baloth"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(16);
        assertThat(game.events()).contains("Shock deals 4 damage to Bob");

        game.cast(ALICE, "Shock", targeting("Enormous Baloth"));
        game.resolve();
        assertThat(game.permanent("Enormous Baloth")).hasDamage(4);

        game.advanceTo(COMBAT_DAMAGE, attacking("Hill Giant"));
        assertThat(game.life(BOB)).isEqualTo(10);

        game.advanceTo(BOB, COMBAT_DAMAGE, attacking("Enormous Baloth"));
        assertThat(game.life(ALICE)).isEqualTo(6);
    }

    @CardTest("Furnace of Rath")
    @Rule("616.1f")
    void twoFurnacesQuadrupleDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("2 Furnace of Rath").hand("Shock").mana("{R}"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, "Shock", targeting(BOB));
        game.resolve(choosing("Furnace of Rath"));
        assertThat(game.life(BOB)).isEqualTo(12);
    }

    @CardTest(table = """
            Furnace of Rath | Urza's Armor    | 18
            Furnace of Rath | Furnace of Rath | 17
            Urza's Armor    | Urza's Armor    | 18
            Urza's Armor    | Furnace of Rath | 17
            """)
    @Rule({"616.1", "615.10"})
    void damagedPlayerChoosesWhatAppliesFirst(Scenario scenario, String card, String first, int life) {
        var other = "Furnace of Rath".equals(card) ? "Urza's Armor" : "Furnace of Rath";
        var game = scenario.player(ALICE, p -> p.battlefield(card, other))
                .player(BOB, p -> p.hand("Shock").mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, "Shock", targeting(ALICE));
        game.resolve(by(ALICE, choosing(first)));
        assertThat(game.life(ALICE)).isEqualTo(life);
    }

    @CardTest(table = """
            Murderous Betrayal | 15 | 7
            Murderous Betrayal | 20 | 10
            """)
    @Rule({"119.4", "701.19c"})
    void murderousBetrayalCostsHalfYourLife(Scenario scenario, String card, int before, int after) {
        var game = scenario.player(ALICE, p -> p.battlefield(card).life(before).mana("{B}{B}"))
                .player(BOB, p -> p.battlefield("Horned Troll", "Scathe Zombies", "Forest"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.activate(ALICE, card, targeting("Scathe Zombies")));
        game.activate(ALICE, card, targeting("Horned Troll"));
        assertThat(game.life(ALICE)).isEqualTo(after);
        assertThat(game.mana(ALICE)).isEmpty();

        game.pass();
        game.activate(BOB, "Horned Troll", paying("Forest"));
        game.resolveStack();
        assertThat(game.graveyard(BOB)).containsExactly("Horned Troll");
        assertThat(game.life(ALICE)).isEqualTo(after);
    }

    @CardTest("Noble Purpose")
    @Rule("510.2")
    void noblePurposeGainsTheCombatDamageOfYourCreatures(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Noble Purpose", "Hill Giant", "Grizzly Bears"))
                .player(BOB, p -> p.battlefield("Horned Turtle"))
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.advanceTo(
                COMBAT_DAMAGE,
                attacking("Hill Giant", "Grizzly Bears"),
                blocking("Horned Turtle", "Hill Giant"),
                ordering("Noble Purpose: 1", "Noble Purpose: 2"));
        assertThat(game.stack()).containsExactly("ability of Noble Purpose", "ability of Noble Purpose");
        game.resolveStack();
        assertThat(game.life(ALICE)).isEqualTo(25);
        assertThat(game.life(BOB)).isEqualTo(18);
    }

    @CardTest("Noble Purpose")
    @Rule({"510.2", "603.2c", "510.1c"})
    void noblePurposeTriggersOnceForACreatureThatDamagesTwoBlockers(Scenario scenario) {
        var game = scenario.player(ALICE, p -> p.battlefield("Noble Purpose", "Craw Wurm"))
                .player(BOB, p -> p.battlefield("Horned Turtle", "Grizzly Bears"))
                .startAt(ALICE, BEGINNING_OF_COMBAT);

        game.advanceTo(
                COMBAT_DAMAGE,
                attacking("Craw Wurm"),
                blocking("Horned Turtle", "Craw Wurm"),
                blocking("Grizzly Bears", "Craw Wurm"),
                assigning("Craw Wurm", to("Horned Turtle", 3), to("Grizzly Bears", 3)));
        assertThat(game.events())
                .contains("Craw Wurm deals 3 damage to Horned Turtle", "Craw Wurm deals 3 damage to Grizzly Bears");
        assertThat(game.stack()).containsExactly("ability of Noble Purpose");
        assertThat(game.life(ALICE)).isEqualTo(20);
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(26);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.stack()).isEmpty();
    }

    @CardTest("Noble Purpose")
    void noblePurposeIgnoresOtherDamage(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Noble Purpose", "Anaba Shaman").mana("{R}"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.activate(ALICE, "Anaba Shaman", targeting(BOB));
        game.resolve();
        assertThat(game.life(BOB)).isEqualTo(19);
        assertThat(game.stack()).isEmpty();

        game.advanceTo(BOB, COMBAT_DAMAGE, attacking("Hill Giant"));
        assertThat(game.stack()).isEmpty();
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    @CardTest("Ivory Mask")
    @Rule("702.18a")
    void ivoryMaskStopsAllTargetingOfYou(Scenario scenario) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield("Ivory Mask", "Grizzly Bears", "Plains")
                                .hand("Healing Salve"))
                .player(
                        BOB,
                        p -> p.hand("Shock", "Sizzle")
                                .battlefield("Rod of Ruin", "6 Mountain")
                                .mana("{R}"))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.assertIllegal("cannot choose", () -> game.cast(BOB, "Shock", targeting(ALICE)));
        game.assertIllegal(
                "cannot choose", () -> game.activate(BOB, "Rod of Ruin", paying("3 Mountain"), targeting(ALICE)));
        game.cast(BOB, "Shock", targeting("Grizzly Bears"));
        game.pass();
        game.assertIllegal(
                "cannot choose", () -> game.cast(ALICE, "Healing Salve", modes(1), paying("Plains"), targeting(ALICE)));
        game.pass();
        assertThat(game.graveyard(ALICE)).containsExactly("Grizzly Bears");

        game.cast(BOB, "Sizzle", paying("3 Mountain"));
        game.resolve();
        assertThat(game.life(ALICE)).isEqualTo(17);
    }

    @CardTest(table = """
            Ivory Cup      | Savannah Lions  | {W}{G} | Norwood Ranger
            Crystal Rod    | Fugitive Wizard | {U}{G} | Norwood Ranger
            Throne of Bone | Plague Beetle   | {B}{G} | Norwood Ranger
            Iron Star      | Raging Goblin   | {R}{G} | Norwood Ranger
            Wooden Sphere  | Norwood Ranger  | {G}{R} | Raging Goblin
            """)
    @Rule({"603.2", "118.12", "608.2g"})
    void gainsLifeForAPaymentWhenAPlayerCastsAColor(
            Scenario scenario, String artifact, String spell, String mana, String other) {
        var game = scenario.player(ALICE, p -> p.battlefield(artifact, "Island"))
                .player(BOB, p -> p.hand(spell, other).mana(mana))
                .startAt(BOB, PRECOMBAT_MAIN);

        game.cast(BOB, other);
        assertThat(game.stack()).containsExactly(other);
        game.resolve();

        game.cast(BOB, spell);
        assertThat(game.stack()).containsExactly("ability of " + artifact, spell);
        game.resolve(accepting(), paying("Island"));
        assertThat(game.life(ALICE)).isEqualTo(21);
        assertThat(game.life(BOB)).isEqualTo(20);
        assertThat(game.permanent("Island")).isTapped();
        assertThat(game.stack()).containsExactly(spell);
    }

    @CardTest(table = """
            Ivory Cup      | Savannah Lions  | {W}
            Crystal Rod    | Fugitive Wizard | {U}
            Throne of Bone | Plague Beetle   | {B}
            Iron Star      | Raging Goblin   | {R}
            Wooden Sphere  | Norwood Ranger  | {G}
            """)
    @Rule("118.12")
    void gainsNoLifeWithoutThePayment(Scenario scenario, String artifact, String spell, String mana) {
        var game = scenario.player(
                        ALICE,
                        p -> p.battlefield(artifact, "Island").hand(spell).mana(mana))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, spell);
        assertThat(game.stack()).containsExactly("ability of " + artifact, spell);
        game.resolve(declining());
        assertThat(game.life(ALICE)).isEqualTo(20);
        assertThat(game.permanent("Island")).isUntapped();
    }
}
