package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CreatedToken;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.SpellPayment;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What an object does with the card that another of its abilities exiled. */
class ImprintTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.Exiled EXILED = new Selection.Exiled();
    private static final ObjectFilter CREATURE = new ObjectFilter.OfType(CardType.CREATURE);
    private static final Effect GAIN = new Effect.GainLife(YOU, Amount.of(1));
    private static final Ability.Activated EXILE_FROM_HAND = free(Instructions.of(new Effect.Move(
            new Selection.Chosen(YOU, Amount.of(1), new Objects(new PlayerZone.Hand(YOU), new ObjectFilter.Any())),
            new Destination.Exile())));
    private static final Ability.Activated EXILE_CREATURE = free(new Instructions.Plain(
            List.of(new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, CREATURE))),
            List.of(new Effect.Move(new Selection.Subject(0), new Destination.Exile()))));

    private final Scenario scenario = new Scenario();

    private static Ability.Activated free(Instructions instructions) {
        return new Ability.Activated(new Cost(List.of()), instructions, List.of());
    }

    private ObjectView view(ObjectId id) {
        return scenario.find(id).orElseThrow();
    }

    private void exileFromHand(ObjectId source, Nature card) {
        scenario.hand(ALICE, card);
        scenario.activate(ALICE, source, EXILE_FROM_HAND);
        scenario.resolveStack();
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);
    }

    private void tapForMana(ObjectId permanent) {
        var ability = view(permanent)
                .characteristics()
                .abilitiesOf(Ability.Activated.class)
                .findFirst()
                .orElseThrow();
        scenario.activate(ALICE, permanent, ability);
    }

    @Test
    @Rule({"607.2a", "702.16b"})
    void protectionFromTheCardTypesOfTheExiledCardStopsSpellsOfThoseTypes() {
        var protection = new KeywordAbility.Protection(new ObjectFilter.SharesWith(Characteristic.CARD_TYPE, EXILED));
        var golem = scenario.permanent(
                ALICE,
                creature(
                        3,
                        4,
                        EXILE_FROM_HAND,
                        new Ability.Static(
                                new Condition.Always(),
                                new Continuous.Modify(THIS, List.of(new Modification.GainAbility(protection))))));
        var destroy = new Instructions.Plain(
                List.of(new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, CREATURE))),
                List.of(new Effect.Destroy(new Selection.Subject(0))));

        scenario.answer(Question.TARGETS, golem);
        var first = scenario.hand(BOB, instant(destroy));
        exileFromHand(golem, instant(GAIN));

        assertThatThrownBy(() -> scenario.cast(BOB, first)).isInstanceOf(IllegalActionException.class);
        assertThat(scenario.isOnBattlefield(golem)).isTrue();
    }

    @Test
    @Rule({"205.1b", "607.2a", "613.4b"})
    void anObjectHasThePowerToughnessAndCreatureTypesOfTheLastCreatureCardItExiled() {
        var exiledCreatures =
                new Objects(Zone.EXILE, new ObjectFilter.AllOf(List.of(CREATURE, new Selection.ExiledWith(THIS))));
        var copying = new Ability.Static(
                new Condition.Exists(exiledCreatures),
                new Continuous.Modify(
                        THIS,
                        List.of(
                                new Modification.HaveCharacteristics(
                                        List.of(
                                                Characteristic.POWER,
                                                Characteristic.TOUGHNESS,
                                                Characteristic.CREATURE_TYPE),
                                        new Selection.LastExiled(exiledCreatures)),
                                new Modification.AddSubtypes(Set.of(CreatureType.SHAPESHIFTER)))));
        var shapeshifter = Models.card(
                Models.FREE,
                new TypeLine(Set.of(), Set.of(CardType.ARTIFACT, CardType.CREATURE), Set.of(CreatureType.SHAPESHIFTER)),
                new Stats.Creature(new PrintedNumber.Fixed(2), new PrintedNumber.Fixed(4)),
                EXILE_CREATURE,
                copying);
        var duplicant = scenario.permanent(ALICE, shapeshifter);
        var small = scenario.permanent(BOB, creature(1, 1));
        var big = scenario.permanent(BOB, creature(5, 6));

        assertThat(view(duplicant).characteristics().power()).hasValue(2);

        scenario.answer(Question.TARGETS, big);
        scenario.activate(ALICE, duplicant, EXILE_CREATURE);
        scenario.resolveStack();
        assertThat(view(duplicant).characteristics().power()).hasValue(5);
        assertThat(view(duplicant).characteristics().toughness()).hasValue(6);
        assertThat(view(duplicant).characteristics().types().subtypes())
                .containsExactlyInAnyOrder(CreatureType.SHAPESHIFTER, CreatureType.BEAR);

        scenario.answer(Question.TARGETS, small);
        scenario.activate(ALICE, duplicant, EXILE_CREATURE);
        scenario.resolveStack();
        assertThat(view(duplicant).characteristics().power()).hasValue(1);
        assertThat(view(duplicant).characteristics().toughness()).hasValue(1);
    }

    @Test
    @Rule({"107.3c", "111.1", "707.2"})
    void aTokenIsACopyOfTheExiledCardAndXIsItsManaValue() {
        var x = new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(ManaSymbol.Special.X)))));
        var create = new Ability.Activated(
                x,
                Instructions.of(
                        new Effect.CreateTokens(YOU, Amount.of(1), new CreatedToken.CopyOf(EXILED)),
                        new Effect.XIs(new Amount.StatOf(Stat.MANA_VALUE, EXILED))),
                List.of());
        var foundry = scenario.permanent(ALICE, artifact(EXILE_FROM_HAND, create));

        scenario.setNumber(7);
        scenario.activate(ALICE, foundry, create);
        scenario.resolveStack();
        assertThat(scenario.battlefield(ALICE)).hasSize(1);

        exileFromHand(foundry, creature(2, 3));
        var forests = List.of(
                scenario.permanent(ALICE, basicLand(LandType.FOREST)),
                scenario.permanent(ALICE, basicLand(LandType.FOREST)),
                scenario.permanent(ALICE, basicLand(LandType.FOREST)));
        forests.forEach(this::tapForMana);
        scenario.activate(ALICE, foundry, create);
        assertThat(scenario.state().player(ALICE).mana()).containsExactly(Map.entry(ManaType.GREEN, 1));
        scenario.resolveStack();

        var token = scenario.battlefield(ALICE).stream()
                .filter(object -> object.object().nature().isToken())
                .toList();
        assertThat(token).hasSize(1);
        assertThat(token.getFirst().characteristics().power()).hasValue(2);
        assertThat(token.getFirst().characteristics().toughness()).hasValue(3);
        assertThat(token.getFirst().characteristics().types().subtypes()).containsExactly(CreatureType.BEAR);
        assertThat(token.getFirst().characteristics().cost()).isInstanceOf(PrintedCost.Mana.class);
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);
    }

    @Test
    @Rule({"607.2a", "608.2d", "707.12"})
    void withoutAnExiledCardNothingIsCopiedAndThePlayerIsNotAskedToCastACopy() {
        var copy = free(Instructions.of(new Effect.May(
                YOU,
                List.of(
                        new Effect.Copy(EXILED),
                        new Effect.May(
                                YOU,
                                List.of(new Effect.Cast(
                                        YOU, new Selection.TheCopy(), SpellPayment.WITHOUT_MANA_COST)))))));
        var scepter = scenario.permanent(ALICE, artifact(EXILE_FROM_HAND, copy));
        scenario.agree(Question.MAY);
        scenario.activate(ALICE, scepter, copy);
        scenario.resolveStack();
        assertThat(scenario.asked()).containsOnlyOnce(Question.MAY);
        assertThat(scenario.size(Zone.EXILE, ALICE)).isZero();
        assertThat(scenario.size(Zone.STACK, ALICE)).isZero();
    }

    @Test
    @Rule({"118.9", "608.2g", "704.5e", "707.12"})
    void aCopyOfTheExiledCardIsCastWithoutPayingItsManaCost() {
        var costly = Models.card(
                new PrintedCost.Mana(new ManaCost(List.of(new ManaSymbol.Generic(1), ManaType.BLUE))),
                new TypeLine(Set.of(), Set.of(CardType.INSTANT), Set.of()),
                new Stats.None(),
                new Ability.Spell(Instructions.of(GAIN)));
        var copy = free(Instructions.of(new Effect.May(
                YOU,
                List.of(
                        new Effect.Copy(EXILED),
                        new Effect.May(
                                YOU,
                                List.of(new Effect.Cast(
                                        YOU, new Selection.TheCopy(), SpellPayment.WITHOUT_MANA_COST)))))));
        var scepter = scenario.permanent(ALICE, artifact(EXILE_FROM_HAND, copy));
        var cast = new EventPattern.SpellCast(new ObjectFilter.Any(), new Selection.EachPlayer(PlayerGroup.ALL));
        scenario.permanent(
                BOB,
                enchantment(new Ability.Triggered(
                        cast,
                        new Condition.Always(),
                        Instructions.of(
                                new Effect.LoseLife(new Selection.FromEvent(EventRole.PLAYER), Amount.of(3))))));
        exileFromHand(scepter, costly);

        scenario.activate(ALICE, scepter, copy);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);

        scenario.agree(Question.MAY);
        scenario.activate(ALICE, scepter, copy);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(20 + 1 - 3);
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isZero();
        assertThat(scenario.size(Zone.STACK, ALICE)).isZero();
    }

    @Test
    @Rule({"106.12a", "201.2a", "605.4a"})
    void aLandWithTheNameOfTheExiledCardAddsOneMoreManaOfATypeThatItProduced() {
        var sameName = new ObjectFilter.AllOf(List.of(
                new ObjectFilter.OfType(CardType.LAND), new ObjectFilter.SharesWith(Characteristic.NAME, EXILED)));
        var more = new Ability.Triggered(
                new EventPattern.TappedForMana(sameName, new Selection.EachPlayer(PlayerGroup.ALL)),
                new Condition.Always(),
                Instructions.of(new Effect.AddMana(
                        new Selection.ControllerOf(new Selection.FromEvent(EventRole.OBJECT)),
                        new ProducedMana.AnyTypeProducedBy(Amount.of(1), new Selection.FromEvent(EventRole.OBJECT)))));
        var lens = scenario.permanent(ALICE, artifact(EXILE_FROM_HAND, more));
        var forest = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var other = scenario.permanent(ALICE, basicLand(LandType.FOREST));

        tapForMana(forest);
        assertThat(scenario.state().player(ALICE).mana()).containsExactly(Map.entry(ManaType.GREEN, 1));

        exileFromHand(lens, basicLand(LandType.FOREST));
        tapForMana(other);
        assertThat(scenario.state().player(ALICE).mana()).containsExactly(Map.entry(ManaType.GREEN, 3));
    }
}
