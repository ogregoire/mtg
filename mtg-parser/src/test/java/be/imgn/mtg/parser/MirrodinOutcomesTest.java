package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Removed;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The phrases about what instructions did, and the others that the last cards of Mirrodin brought. */
class MirrodinOutcomesTest {
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.Subject TARGET = new Selection.Subject(0);
    private static final ObjectFilter ARTIFACT = new ObjectFilter.OfType(CardType.ARTIFACT);
    private static final ObjectFilter CREATURE = new ObjectFilter.OfType(CardType.CREATURE);
    private static final String CREATURE_LINE = "Creature — Elemental";

    private static List<WrittenAbility> abilities(String card) {
        var result = new CardParser().parse(Fixtures.card(card));
        assertThat(result).isInstanceOf(ParseResult.Parsed.class);
        return ((Layout.Normal) ((ParseResult.Parsed) result).definition().layout())
                .face()
                .abilities();
    }

    private static ParseResult parse(String typeLine, String text) {
        var face = new FaceData("Test Card", "", typeLine, text, null, null, null, null, List.of());
        return new CardParser().parse(new CardData(new UUID(0, 0), "Test Card", "normal", List.of(face)));
    }

    private static void assertFails(String typeLine, String text) {
        assertThat(parse(typeLine, text)).isInstanceOf(ParseResult.Failed.class);
    }

    private static List<Effect> effects(WrittenAbility ability) {
        var instructions = switch (ability) {
            case Ability.Spell spell -> spell.instructions();
            case Ability.Triggered triggered -> triggered.instructions();
            case Ability.Activated activated -> activated.instructions();
            default -> throw new AssertionError(ability);
        };
        return ((Instructions.Plain) instructions).effects();
    }

    private static List<Effect> mode(String card, int index) {
        var modal = (Instructions.Modal) ((Ability.Spell) abilities(card).getFirst()).instructions();
        return modal.modes().get(index).effects();
    }

    @Test
    @Rule({"118.7a", "602.2b", "702.6a"})
    void readsEquipCostsThatCostLess() {
        assertThat(abilities("Auriok Steelshaper").getFirst())
                .isEqualTo(new Ability.Static(
                        new Condition.Always(),
                        List.of(new Continuous.EquipCostLess(YOU, new ManaCost(List.of(new ManaSymbol.Generic(1)))))));
        assertFails(CREATURE_LINE, "Equip costs you pay cost {1}.");
        assertFails(CREATURE_LINE, "Equip costs cost {1} less.");
        assertFails(CREATURE_LINE, "Equip you pay cost {1} less.");
    }

    @Test
    @Rule({"205.3m", "604.1"})
    void readsEachCreatureThatIsOfASubtype() {
        var boost = (Ability.Static) abilities("Auriok Steelshaper").get(1);
        assertThat(boost.condition()).isEqualTo(new Condition.IsEquipped(THIS));
        assertThat(((Continuous.Modify) boost.effects().getFirst()).objects().toString())
                .contains("AnyOf[filters=[OfSubtype[subtype=SOLDIER], OfSubtype[subtype=KNIGHT]]]");
        assertFails(CREATURE_LINE, "Each creature you control that's a Soldier or a gets +1/+1.");
        assertFails(CREATURE_LINE, "Each creature you control that a Soldier gets +1/+1.");
    }

    @Test
    @Rule("608.2h")
    void readsWhatADestroyedPermanentWas() {
        assertThat(effects(abilities("Molten Rain").getFirst()).get(1))
                .isEqualTo(new Effect.If(
                        new Condition.Matches(
                                TARGET, new ObjectFilter.Not(new ObjectFilter.OfSupertype(Supertype.BASIC))),
                        List.of(new Effect.DealDamage(THIS, Amount.of(2), new Selection.ControllerOf(TARGET))),
                        List.of()));
        assertFails("Sorcery", "Destroy target land. If that land was, ~ deals 2 damage to the land's controller.");
        assertFails("Sorcery", "Destroy target land. If that creature was nonbasic, ~ deals 2 damage to you.");
        assertFails("Sorcery", "Destroy target land. If that land was nonbasic, ~ deals 2 damage to the land's.");
    }

    @Test
    @Rule({"120.3", "608.2c"})
    void readsDamageThatIsDealtInstead() {
        var both = new ObjectFilter.AllOf(List.of(ARTIFACT, CREATURE));
        assertThat(effects(abilities("Electrostatic Bolt").getFirst()))
                .containsExactly(new Effect.If(
                        new Condition.Matches(TARGET, both),
                        List.of(new Effect.DealDamage(THIS, Amount.of(4), TARGET)),
                        List.of(new Effect.DealDamage(THIS, Amount.of(2), TARGET))));
        assertFails(
                "Instant",
                "~ deals 2 damage to target creature. If it's an artifact creature, ~ deals 4 damage to it.");
        assertFails(
                "Instant",
                "~ deals 2 damage to target creature. If an artifact creature, ~ deals 4 damage to it instead.");
        assertFails(
                "Instant", "Destroy target creature. If it's an artifact creature, ~ deals 4 damage to it instead.");
    }

    @Test
    @Rule("118.12a")
    void readsWhatAPlayerMayDiscardInstead() {
        var card = new Selection.Chosen(TARGET, Amount.of(1), new Objects(new PlayerZone.Hand(TARGET), ARTIFACT));
        var condition =
                ((Effect.If) effects(abilities("Wrench Mind").getFirst()).getFirst()).condition();
        assertThat(condition)
                .isEqualTo(new Condition.Unless(
                        new Condition.Pays(TARGET, new Cost(List.of(new CostComponent.Discard(card))))));
        assertFails("Sorcery", "Target player discards two cards unless they discard an artifact.");
        assertFails("Sorcery", "Target player discards two cards unless discard an artifact card.");
    }

    @Test
    @Rule({"118.3", "118.12"})
    void readsWhatHappensIfYouCant() {
        var another = new Selection.Chosen(
                YOU,
                Amount.of(1),
                new Objects(Zone.BATTLEFIELD, new ObjectFilter.AllOf(List.of(new ObjectFilter.Other(THIS), ARTIFACT))));
        assertThat(effects(abilities("Rust Elemental").get(1)))
                .containsExactly(new Effect.If(
                        new Condition.Unless(
                                new Condition.MustPay(YOU, new Cost(List.of(new CostComponent.Sacrifice(another))))),
                        List.of(new Effect.Tap(THIS), new Effect.LoseLife(YOU, Amount.of(4))),
                        List.of()));
        assertFails(
                CREATURE_LINE, "At the beginning of your upkeep, sacrifice another artifact. If you, you lose 4 life.");
        assertFails(
                CREATURE_LINE, "At the beginning of your upkeep, sacrifice another. If you can't, you lose 4 life.");
        assertFails(CREATURE_LINE, "At the beginning of your upkeep, draw a card. If you can't, you lose 4 life.");
    }

    @Test
    @Rule({"118.3", "701.13a"})
    void readsTheCostOfExilingTheTopOfALibrary() {
        var slogger = (Ability.Activated) abilities("Arc-Slogger").getFirst();
        assertThat(slogger.cost().components())
                .contains(new CostComponent.Exile(new Selection.Top(Amount.of(10), new PlayerZone.Library(YOU))));
        assertFails(CREATURE_LINE, "{R}, Exile the top ten cards of library: Draw a card.");
        assertFails(CREATURE_LINE, "{R}, Exile the top ten of your library: Draw a card.");
        assertFails(CREATURE_LINE, "{R}, Exile the ten cards of your library: Draw a card.");
    }

    @Test
    @Rule({"107.3f", "202.3"})
    void readsAManaValueOfXOrLess() {
        var paid =
                (Effect.If) effects(abilities("Taj-Nar Swordsmith").getFirst()).getFirst();
        assertThat(paid.condition().toString()).contains("Pays[player=You[]").contains("symbols=[X]");
        assertThat(((Effect.Search) paid.then().getFirst()).cards().toString())
                .contains("WithStat[stat=MANA_VALUE, comparison=AT_MOST, amount=X[]]");
        assertFails(
                CREATURE_LINE,
                "When this creature enters, search your library for an Equipment card with mana value X or, put that"
                        + " card onto the battlefield, then shuffle.");
        assertFails(
                CREATURE_LINE,
                "When this creature enters, search your library for an Equipment card with X or less, put that card"
                        + " onto the battlefield, then shuffle.");
    }

    @Test
    @Rule({"107.3c", "111.3"})
    void readsATokenWhoseSizeIsX() {
        var where = (Effect.WhereX) mode("Promise of Power", 1).getFirst();
        assertThat(where.x())
                .isEqualTo(new Amount.Count(new Objects(new PlayerZone.Hand(YOU), new ObjectFilter.Any())));
        var create = (Effect.CreateTokens) where.effects().getFirst();
        assertThat(((TokenDefinition) create.token()).stats())
                .isEqualTo(new Stats.Creature(new PrintedNumber.Variable(), new PrintedNumber.Variable()));
        assertFails("Sorcery", "Create an X/X black Demon creature token with flying, where X is the number of.");
        assertFails(
                "Sorcery",
                "Create an X/X black Demon creature token with flying, where is the number of cards in"
                        + " your hand.");
        assertFails("Sorcery", "Create a 2/2 black Demon creature token, where X is the number of cards in your hand.");
    }

    @Test
    @Rule({"111.1", "122.1", "603.4", "603.7c"})
    void readsCountersThatAreAllRemovedAndTheTokensThatAreMade() {
        var coils = (Ability.Triggered) abilities("Lightning Coils").get(1);
        assertThat(coils.condition())
                .isEqualTo(new Condition.Compare(
                        new Amount.CountersOn(THIS, CounterKind.Marker.CHARGE), Comparison.AT_LEAST, Amount.of(5)));
        var instructions = (Instructions.Plain) coils.instructions();
        assertThat(instructions.subjects()).containsExactly(new Selection.Created());
        assertThat(instructions.effects().getFirst())
                .isEqualTo(new Effect.RemoveCounters(THIS, new Removed.All(), CounterKind.Marker.CHARGE));
        assertThat(((Effect.CreateTokens) instructions.effects().get(1)).amount())
                .isEqualTo(new Amount.RemovedCounters());
        var later = ((Effect.Delay) instructions.effects().get(2)).ability();
        assertThat(effects(later)).containsExactly(new Effect.Move(TARGET, new Destination.Exile()));

        var upkeep = "At the beginning of your upkeep, ";
        assertFails(
                "Artifact",
                upkeep + "remove all of them from it and create that many 3/1 red Elemental creature"
                        + " tokens with haste.");
        assertFails("Artifact", upkeep + "if this artifact has five or more charge counters, draw a card.");
        assertFails("Artifact", upkeep + "if this artifact has five or charge counters on it, draw a card.");
        assertFails("Artifact", upkeep + "draw a card. Exile them at the beginning of the next end step.");
    }

    @Test
    @Rule({"611.2a", "613.1b", "701.21a"})
    void readsControlThatIsGainedForATurnAndWhatWasSacrificed() {
        assertThat(mode("Grab the Reins", 0))
                .containsExactly(
                        new Effect.Apply(
                                new Continuous.Modify(TARGET, List.of(new Modification.ChangeController(YOU))),
                                Duration.Fixed.UNTIL_END_OF_TURN),
                        new Effect.Apply(
                                new Continuous.Modify(
                                        TARGET, List.of(new Modification.GainAbility(KeywordAbility.Simple.HASTE))),
                                Duration.Fixed.UNTIL_END_OF_TURN));
        assertThat(mode("Grab the Reins", 1).get(1))
                .isEqualTo(
                        new Effect.DealDamage(THIS, new Amount.StatOf(Stat.POWER, new Selection.Sacrificed()), TARGET));
        assertFails("Instant", "Until end of turn, you gain control of target creature and it gains.");
        assertFails("Instant", "Until end of turn, you gain of target creature and it gains haste.");
        assertFails("Instant", "Sacrifice a creature. ~ deals damage equal to that creature's to any target.");
        assertFails("Instant", "Sacrifice a creature. ~ deals damage equal to that power to any target.");
    }

    @Test
    @Rule({"608.2d", "702.16a"})
    void readsProtectionFromAQualityOrFromTheColorOfYourChoice() {
        var choice = (Effect.ChooseOne)
                effects(abilities("Razor Barrier").getFirst()).getFirst();
        assertThat(choice.options()).hasSize(2);
        assertThat(choice.options().getFirst().toString()).contains("Protection[quality=OfType[type=ARTIFACT]]");
        assertThat(choice.options().get(1).getFirst()).isEqualTo(new Effect.ChooseColor(YOU));
        assertThat(choice.options().get(1).get(1).toString())
                .contains(new KeywordAbility.Protection(new ObjectFilter.OfColor(new ColorChoice.ChosenColor()))
                        .toString());
        var gains = "Target permanent you control gains protection from artifacts ";
        assertFails("Instant", gains + "or from the color until end of turn.");
        assertFails("Instant", gains + "or the color of your choice until end of turn.");
        assertFails("Instant", gains + "or from the color of your choice.");
    }

    @Test
    @Rule({"400.7d", "601.2a", "603.4"})
    void readsWhetherYouCastItFromYourHand() {
        var demon = (Ability.Triggered) abilities("Reiver Demon").get(1);
        assertThat(demon.condition()).isEqualTo(new Condition.Cast(YOU, THIS, new PlayerZone.Hand(YOU)));
        assertFails(CREATURE_LINE, "When this creature enters, if you cast it from your, draw a card.");
        assertFails(CREATURE_LINE, "When this creature enters, if you cast from your hand, draw a card.");
        assertFails(CREATURE_LINE, "When this creature enters, if cast it from your hand, draw a card.");
    }

    @Test
    @Rule({"608.2c", "608.2i", "701.9a"})
    void readsWhatAPlayerDiscardedThisWay() {
        assertThat(effects(abilities("Lumengrid Augur").getFirst()).get(2))
                .isEqualTo(new Effect.If(
                        new Condition.Happened(new EventPattern.Discard(TARGET, ARTIFACT), Period.THIS_WAY),
                        List.of(new Effect.Untap(THIS)),
                        List.of()));
        var draws = "{T}: Target player draws a card, then discards a card. ";
        assertFails(CREATURE_LINE, draws + "If that player discards an artifact card this, untap this creature.");
        assertFails(CREATURE_LINE, draws + "If that player discards an artifact card, untap this creature.");
        assertFails(CREATURE_LINE, draws + "If that player an artifact card this way, untap this creature.");
    }

    @Test
    @Rule({"603.2", "701.24a"})
    void readsAShuffleThatASpellOrAbilityCauses() {
        var probe = (Ability.Triggered) abilities("Psychogenic Probe").getFirst();
        assertThat(probe.event())
                .isEqualTo(new EventPattern.CausedBy(
                        new EventPattern.Shuffle(new Selection.EachPlayer(PlayerGroup.ALL)), new ObjectFilter.Any()));
        assertThat(effects(probe))
                .containsExactly(new Effect.DealDamage(THIS, Amount.of(2), new Selection.FromEvent(EventRole.PLAYER)));
        assertFails("Artifact", "Whenever a spell or ability causes a player to shuffle, draw a card.");
        assertFails("Artifact", "Whenever a spell or ability causes a player shuffle their library, draw a card.");
        assertFails("Artifact", "Whenever a spell causes a player to shuffle their library, draw a card.");
    }
}
