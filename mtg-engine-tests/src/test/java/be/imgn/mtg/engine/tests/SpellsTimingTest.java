package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.modes;
import static be.imgn.mtg.engine.testing.Answers.paying;
import static be.imgn.mtg.engine.testing.Answers.targeting;
import static be.imgn.mtg.engine.testing.Answers.x;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** When instants and sorceries can be cast. */
class SpellsTimingTest {
    private static final String TOO_EARLY = "cannot do this now";

    @CardTest(table = """
            Sacred Nectar
            Concentrate
            Flashfires
            Stone Rain
            Stream of Life
            Vengeance
            Demolish
            Mind Rot
            Blaze
            Wing Snare
            Ambition's Cost
            Sizzle
            Collective Unconscious
            Nausea
            Pyroclasm
            Monstrous Growth
            Volcanic Hammer
            Creeping Mold
            Peach Garden Oath
            Soul Feast
            Wrath of God
            Panic Attack
            Tremor
            Plow Under
            Lava Axe
            Mind Sludge
            Revive
            Raise Dead
            Plague Wind
            Zombify
            Vicious Hunger
            Diabolic Tutor
            Index
            Pyrotechnics
            Persecute
            Balance of Power
            Coercion
            Sever Soul
            Merchant Scroll
            Rampant Growth
            Obliterate
            Bribery
            Relentless Assault
            Hammer of Bogardan
            Mana Clash
            Thieves' Auction
            """)
    @Rule({"307.1", "117.1a"})
    void sorceriesNeedYourMainPhaseAndAnEmptyStack(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.hand(card, "Giant Growth").battlefield("Forest"))
                .player(BOB, p -> p.battlefield("Hill Giant"))
                .startAt(ALICE, UPKEEP);

        game.assertIllegal(TOO_EARLY, () -> game.cast(ALICE, card));
        game.advanceTo(PRECOMBAT_MAIN);
        game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Hill Giant"));
        game.assertIllegal(TOO_EARLY, () -> game.cast(ALICE, card));
        game.advanceTo(BOB, PRECOMBAT_MAIN);
        game.pass();
        game.assertIllegal(TOO_EARLY, () -> game.cast(ALICE, card));
    }

    @CardTest(table = """
            Boil | {R}{R}{R}{R} | nothing
            Shatter | {R}{R} | Spellbook
            Demystify | {W} | Telepathy
            Inspiration | {U}{U}{U}{U} | Alice
            Shock | {R} | Bob
            Catalog | {U}{U}{U} | nothing
            Naturalize | {G}{G} | Spellbook
            Searing Wind | {R}{R}{R}{R}{R}{R}{R}{R}{R} | Bob
            Unsummon | {U} | Hill Giant
            Boomerang | {U}{U} | Spellbook
            Evacuation | {U}{U}{U}{U}{U} | nothing
            Enrage | {R}{R} | x
            Lightning Blast | {R}{R}{R}{R} | Bob
            Might of Oaks | {G}{G}{G}{G} | Hill Giant
            Blessed Reversal | {W}{W} | nothing
            Solidarity | {W}{W}{W}{W} | nothing
            Hibernation | {U}{U}{U} | nothing
            Holy Day | {W} | nothing
            Inferno | {R}{R}{R}{R}{R}{R}{R} | nothing
            Twiddle | {U} | Hill Giant
            Rain of Blades | {W} | nothing
            Dark Banishing | {B}{B}{B} | Hill Giant
            Execute | {B}{B}{B} | Savannah Lions
            Slay | {B}{B}{B} | Grizzly Bears
            Natural Affinity | {G}{G}{G} | nothing
            Redeem | {W}{W} | Hill Giant
            Sudden Impact | {R}{R}{R}{R} | Bob
            Healing Salve | {W} | salve
            Guerrilla Tactics | {R}{R} | Bob
            Mind Bend | {U} | Hill Giant
            """)
    @Rule({"304.1", "117.1a"})
    void instantsNeedOnlyPriority(Scenario scenario, String card, String mana, String target) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana))
                .player(
                        BOB,
                        p -> p.battlefield("Hill Giant", "Savannah Lions", "Grizzly Bears", "Spellbook", "Telepathy"))
                .startAt(BOB, UPKEEP);

        game.assertIllegal("does not have priority", () -> game.cast(ALICE, card));
        game.pass();
        switch (target) {
            case "nothing" -> game.cast(ALICE, card);
            case "salve" -> game.cast(ALICE, card, modes(1), targeting(ALICE));
            case "x" -> game.cast(ALICE, card, x(1), targeting("Hill Giant"));
            default -> game.cast(ALICE, card, targeting(target));
        }

        assertThat(game.stack()).containsExactly(card);
        assertThat(game.hand(ALICE)).isEmpty();
    }
}
