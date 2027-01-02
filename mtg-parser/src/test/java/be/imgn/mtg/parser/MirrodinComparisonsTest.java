package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Entering;
import be.imgn.mtg.oracle.effect.ManaUse;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Prevented;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Extreme;
import be.imgn.mtg.oracle.value.Quantity;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Reads what is compared with everything else, what happened earlier in the turn, and what a player announces. */
class MirrodinComparisonsTest {
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.Subject TARGET = new Selection.Subject(0);
    private static final Selection.OfObjects THAT = new Selection.FromEvent(EventRole.OBJECT);
    private static final ObjectFilter CREATURE = new ObjectFilter.OfType(CardType.CREATURE);
    private static final ObjectFilter ARTIFACT = new ObjectFilter.OfType(CardType.ARTIFACT);
    private static final String ARTIFACT_LINE = "Artifact";
    private static final String CREATURE_LINE = "Creature — Elf";
    private static final String UPKEEP = "At the beginning of your upkeep, ";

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

    private static Instructions.Plain instructions(WrittenAbility ability) {
        var instructions = switch (ability) {
            case Ability.Spell spell -> spell.instructions();
            case Ability.Triggered triggered -> triggered.instructions();
            case Ability.Activated activated -> activated.instructions();
            default -> throw new AssertionError(ability);
        };
        return (Instructions.Plain) instructions;
    }

    private static List<Effect> effects(WrittenAbility ability) {
        return instructions(ability).effects();
    }

    @Test
    @Rule({"120.1", "608.2i"})
    void readsWhatDealtDamageToACreatureThatDies() {
        var scythe = (Ability.Triggered) abilities("Scythe of the Wretched").get(1);
        assertThat(scythe.event())
                .isEqualTo(EventPattern.dies(new ObjectFilter.AllOf(List.of(
                        CREATURE, new ObjectFilter.DealtDamageBy(new Selection.Equipped(), Period.THIS_TURN)))));
        assertThat(effects(scythe))
                .containsExactly(
                        new Effect.Move(THAT, new Destination.Battlefield(List.of(new Entering.UnderControlOf(YOU)))),
                        new Effect.Attach(THIS, THAT));
        assertThat(parse(
                        CREATURE_LINE,
                        "Whenever a creature dealt damage by this creature this turn dies, draw a card."))
                .isInstanceOf(ParseResult.Parsed.class);
        assertFails(ARTIFACT_LINE, "Whenever a creature dealt damage by equipped creature dies, draw a card.");
        assertFails(ARTIFACT_LINE, "Whenever a creature dealt by equipped creature this turn dies, draw a card.");
    }

    @Test
    @Rule({"106.4", "608.2c"})
    void readsAConditionAfterTheEffectAndUnspentMana() {
        assertThat(effects(abilities("Glissa Sunseeker").get(1)))
                .containsExactly(new Effect.If(
                        new Condition.Compare(
                                new Amount.StatOf(Stat.MANA_VALUE, TARGET),
                                Comparison.EQUAL,
                                new Amount.UnspentMana(YOU)),
                        List.of(new Effect.Destroy(TARGET)),
                        List.of()));
        assertFails(CREATURE_LINE, "{T}: Destroy target artifact if its mana value is equal to the unspent mana.");
        assertFails(CREATURE_LINE, "{T}: Destroy target artifact if its mana value is the amount of unspent mana.");
    }

    @Test
    @Rule({"109.2", "202.3"})
    void readsThePermanentWithTheLowestManaValue() {
        var lowest = new ObjectFilter.WithExtreme(
                Extreme.LOWEST, Stat.MANA_VALUE, new ObjectFilter.Not(new ObjectFilter.OfType(CardType.LAND)));
        assertThat(instructions(abilities("Culling Scales").getFirst()).subjects())
                .containsExactly(new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, lowest)));
        var greatest = (Ability.Triggered) ((Layout.Normal) ((ParseResult.Parsed) parse(
                                ARTIFACT_LINE, UPKEEP + "destroy target creature you control with the greatest power."))
                        .definition()
                        .layout())
                .face()
                .abilities()
                .getFirst();
        assertThat(instructions(greatest).subjects())
                .containsExactly(new Target(
                        Amount.of(1),
                        new Objects(
                                Zone.BATTLEFIELD,
                                new ObjectFilter.WithExtreme(
                                        Extreme.GREATEST,
                                        Stat.POWER,
                                        new ObjectFilter.AllOf(
                                                List.of(CREATURE, new ObjectFilter.ControlledBy(YOU)))))));
        assertFails(ARTIFACT_LINE, UPKEEP + "destroy target nonland permanent with the lowest.");
        assertFails(ARTIFACT_LINE, UPKEEP + "destroy target nonland permanent with the lower mana value.");
    }

    @Test
    @Rule({"500.1", "608.2i"})
    void readsWhatAPlayerHadAsTheTurnBegan() {
        var aCard = new Condition.Exists(new Objects(new PlayerZone.Hand(YOU), new ObjectFilter.Any()));
        assertThat(effects(abilities("Mindstorm Crown").getFirst()))
                .containsExactly(
                        new Effect.If(
                                new Condition.AtBeginningOfTurn(new Condition.Unless(aCard)),
                                List.of(new Effect.Draw(YOU, Amount.of(1))),
                                List.of()),
                        new Effect.If(
                                new Condition.AtBeginningOfTurn(aCard),
                                List.of(new Effect.DealDamage(THIS, Amount.of(1), YOU)),
                                List.of()));
        var glimmervoid = (Ability.Triggered) abilities("Glimmervoid").getFirst();
        assertThat(glimmervoid.condition())
                .isEqualTo(new Condition.Unless(new Condition.Exists(new Objects(
                        Zone.BATTLEFIELD,
                        new ObjectFilter.AllOf(List.of(
                                new ObjectFilter.OfType(CardType.ARTIFACT), new ObjectFilter.ControlledBy(YOU)))))));
        assertFails(ARTIFACT_LINE, UPKEEP + "draw a card if you had no cards in hand at the beginning of this.");
        assertFails(ARTIFACT_LINE, UPKEEP + "draw a card. If you had a card in hand, ~ deals 1 damage to you.");
    }

    @Test
    @Rule({"115.1", "608.2k"})
    void readsTheControllerOfTheSpellOrAbilityThatTargets() {
        var loyalty = (Ability.Triggered) abilities("Fractured Loyalty").get(1);
        assertThat(loyalty.event()).isEqualTo(new EventPattern.BecomesTarget(new Selection.Enchanted()));
        var controller = new Selection.ControllerOf(new Selection.FromEvent(EventRole.SPELL_OR_ABILITY));
        assertThat(effects(loyalty))
                .containsExactly(new Effect.Apply(
                        new Continuous.Modify(THAT, List.of(new Modification.ChangeController(controller))),
                        Duration.Fixed.INDEFINITE));
        assertFails(
                "Enchantment — Aura",
                "Enchant creature\nWhenever enchanted creature attacks, that spell or ability's controller gains"
                        + " control of that creature.");
    }

    @Test
    @Rule({"615.5", "615.8"})
    void readsThePreventionOfTheNextDamageOfATargetAndWhatFollowsIt() {
        var prevent = new Continuous.Prevent(
                new EventPattern.DealsDamage(TARGET, DamageRecipients.Anything.ANYTHING, DamageKind.ANY),
                new Prevented.All(),
                Uses.ONCE,
                List.of(new Effect.GainLife(YOU, new Amount.PreventedDamage())));
        assertThat(effects(abilities("Awe Strike").getFirst()))
                .containsExactly(new Effect.Apply(prevent, Duration.Fixed.UNTIL_END_OF_TURN));
        assertFails(
                "Instant",
                "The next time target creature would deal damage this turn, prevent that damage. You gain life equal"
                        + " to the damage prevented.");
        assertFails("Instant", "The next time target creature would deal damage, prevent that damage.");
    }

    @Test
    @Rule({"119.1", "608.2d"})
    void readsThePlayerWithTheLowestLifeTotalAndWhoChoosesIfPlayersAreTied() {
        assertThat(effects(abilities("Loxodon Peacekeeper").getFirst()))
                .containsExactly(new Effect.Apply(
                        new Continuous.Modify(
                                THIS,
                                List.of(new Modification.ChangeController(
                                        new Selection.WithLifeTotal(Extreme.LOWEST, YOU)))),
                        Duration.Fixed.INDEFINITE));
        // Without the sentence about a tie, nothing says who chooses.
        assertFails(CREATURE_LINE, UPKEEP + "the player with the lowest life total gains control of this creature.");
    }

    @Test
    @Rule({"205.1b", "608.2f", "613.4b"})
    void readsArtifactsThatAreCreaturesAsLargeAsTheirManaValue() {
        var march = (Ability.Static) abilities("March of the Machines").getFirst();
        assertThat(march.effects())
                .containsExactly(new Continuous.Modify(
                        new Selection.Each(new Objects(
                                Zone.BATTLEFIELD,
                                new ObjectFilter.AllOf(List.of(new ObjectFilter.Not(CREATURE), ARTIFACT)))),
                        List.of(
                                new Modification.AddTypes(
                                        new TypeLine(Set.of(), Set.of(CardType.ARTIFACT, CardType.CREATURE), Set.of())),
                                new Modification.SetPowerAndToughness(
                                        new Size.Each(new Amount.StatOf(Stat.MANA_VALUE, new Selection.Each.It()))))));
        assertFails(
                "Enchantment", "Each noncreature artifact is an artifact creature with power equal to its mana value.");
    }

    @Test
    @Rule({"107.3a", "601.2h"})
    void readsWhichManaCanBeSpentOnX() {
        assertThat(abilities("Consume Spirit").getFirst())
                .isEqualTo(new Ability.Static(
                        new Condition.Always(), new Continuous.SpendOnly(Set.of(ManaType.BLACK), new ManaUse.X())));
        assertFails("Sorcery", "Spend only black mana.\nYou gain X life.");
        assertFails("Sorcery", "Spend only mana on X.\nYou gain X life.");
    }

    @Test
    @Rule({"113.3b", "113.7"})
    void readsAnActivatedAbilityAndItsSourceAsATarget() {
        var ability = new ObjectFilter.AllOf(
                List.of(ObjectFilter.State.ACTIVATED_ABILITY, new ObjectFilter.FromSource(ARTIFACT)));
        var ouphe = instructions(abilities("Brown Ouphe").getFirst());
        assertThat(ouphe.subjects()).containsExactly(new Target(Amount.of(1), new Objects(Zone.STACK, ability)));
        assertThat(ouphe.effects()).containsExactly(new Effect.Counter(TARGET));
        assertFails(CREATURE_LINE, "{T}: Counter target activated ability from an artifact.");
        assertFails(CREATURE_LINE, "{T}: Counter target ability from an artifact source.");
    }

    @Test
    @Rule({"107.1c", "122.6", "601.2d"})
    void readsCountersThatAreDistributedAmongANumberOfTargets() {
        var forger = instructions(abilities("Wurmskin Forger").getFirst());
        assertThat(forger.subjects())
                .containsExactly(new Target(
                        new Quantity.OneOf(List.of(Amount.of(1), Amount.of(2), Amount.of(3))),
                        new Objects(Zone.BATTLEFIELD, CREATURE)));
        assertThat(forger.effects())
                .containsExactly(
                        new Effect.DistributeCounters(Amount.of(3), new CounterKind.PowerToughness(1, 1), TARGET));
        assertFails(CREATURE_LINE, "When this creature enters, distribute three +1/+1 counters among creatures.");
        assertFails(CREATURE_LINE, "When this creature enters, distribute +1/+1 counters among two target creatures.");
    }

    @Test
    @Rule({"201.2", "608.2i"})
    void readsThePlayersWhoCastASpellWithTheNameOfTheCardThatWasFound() {
        var casters = new Selection.Who(
                new EventPattern.SpellCast(
                        new ObjectFilter.SharesWith(Characteristic.NAME, new Selection.Found()),
                        new Selection.EachPlayer(PlayerGroup.OPPONENTS)),
                Period.THIS_TURN);
        assertThat(effects(abilities("Grim Reminder").getFirst())).contains(new Effect.LoseLife(casters, Amount.of(6)));
        assertFails(
                "Instant", "Each opponent who cast a spell this turn with the same name as that card loses 6 life.");
        assertFails("Instant", "Each opponent who cast a spell with the same name loses 6 life.");
    }
}
