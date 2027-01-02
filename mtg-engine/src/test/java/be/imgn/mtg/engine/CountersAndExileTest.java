package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.permanents;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Counters;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Removed;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Counters that are counted and removed, and the cards that the abilities of an object exiled. */
class CountersAndExileTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final CounterKind PLUS = new CounterKind.PowerToughness(1, 1);
    private static final CounterKind CHARGE = CounterKind.Marker.CHARGE;
    private static final CounterKind FATE = CounterKind.Marker.FATE;
    private static final Effect GAIN = new Effect.GainLife(YOU, Amount.of(1));

    private final Scenario scenario = new Scenario();

    private void counters(ObjectId object, Map<CounterKind, Integer> kinds) {
        var counters = new LinkedHashMap<CounterKind, Counters>();
        kinds.forEach((kind, count) ->
                counters.put(kind, new Counters(count, scenario.state().nextTimestamp())));
        scenario.state().update(scenario.state().object(object).orElseThrow().withCounters(counters));
    }

    private int counters(ObjectId object, CounterKind kind) {
        var counters = scenario.state().object(object).orElseThrow().counters().get(kind);
        return counters == null ? 0 : counters.count();
    }

    private static Ability.Activated removing(Selection.OfObjects objects, Removed amount, CounterKind kind) {
        return new Ability.Activated(
                new Cost(List.of(new CostComponent.RemoveCounters(objects, amount, kind))),
                Instructions.of(GAIN),
                List.of());
    }

    private void resolve(Effect... effects) {
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(effects)));
    }

    @Test
    @Rule({"118.3", "122.1"})
    void aCounterIsRemovedToPayACost() {
        var ability = removing(THIS, Amount.of(1), PLUS);
        var creature = scenario.permanent(ALICE, creature(1, 1, ability));
        counters(creature, Map.of(PLUS, 2));

        scenario.activate(ALICE, creature, ability);
        scenario.resolveStack();
        assertThat(counters(creature, PLUS)).isEqualTo(1);
        assertThat(scenario.life(ALICE)).isEqualTo(21);
        assertThat(scenario.find(creature).orElseThrow().characteristics().power())
                .hasValue(2);

        scenario.activate(ALICE, creature, ability);
        assertThat(counters(creature, PLUS)).isZero();
    }

    @Test
    @Rule("118.3")
    void aCostThatRemovesACounterCannotBePaidWithoutOne() {
        var ability = removing(THIS, Amount.of(1), CHARGE);
        var artifact = scenario.permanent(ALICE, artifact(ability));
        counters(artifact, Map.of(FATE, 3));

        assertThatThrownBy(() -> scenario.activate(ALICE, artifact, ability))
                .isInstanceOf(IllegalActionException.class);
        assertThat(counters(artifact, FATE)).isEqualTo(3);
    }

    @Test
    @Rule({"118.3", "122.1"})
    void thePlayerChoosesThePermanentAndTheKindWhenTheCostNamesNoKind() {
        var yours = new Selection.Chosen(
                YOU, Amount.of(1), new Objects(Zone.BATTLEFIELD, new ObjectFilter.ControlledBy(YOU)));
        var ability = removing(yours, Amount.of(1), new CounterKind.AnyKind());
        var conduit = scenario.permanent(ALICE, artifact(ability));
        var bear = scenario.permanent(ALICE, creature(2, 2));
        var theirs = scenario.permanent(BOB, creature(2, 2));
        counters(bear, Map.of(PLUS, 1, CHARGE, 2));
        counters(theirs, Map.of(PLUS, 1));
        scenario.answer(Question.COUNTER_KIND, CHARGE);

        scenario.activate(ALICE, conduit, ability);
        assertThat(counters(bear, CHARGE)).isEqualTo(1);
        assertThat(counters(bear, PLUS)).isEqualTo(1);
        assertThat(counters(theirs, PLUS)).isEqualTo(1);
        assertThat(scenario.asked()).contains(Question.COUNTER_KIND).doesNotContain(Question.REMOVE_COUNTERS);
    }

    @Test
    @Rule("122.1")
    void anEffectRemovesAnAmountOrAllCounters() {
        var first = scenario.permanent(ALICE, creature(1, 1));
        var second = scenario.permanent(BOB, creature(1, 1));
        counters(first, Map.of(FATE, 3, CHARGE, 1));
        counters(second, Map.of(FATE, 1));

        resolve(new Effect.RemoveCounters(permanents(), Amount.of(2), FATE));
        assertThat(counters(first, FATE)).isEqualTo(1);
        assertThat(counters(second, FATE)).isZero();

        counters(second, Map.of(FATE, 4));
        resolve(new Effect.RemoveCounters(permanents(), new Removed.All(), FATE));
        assertThat(counters(first, FATE)).isZero();
        assertThat(counters(second, FATE)).isZero();
        assertThat(counters(first, CHARGE)).isEqualTo(1);
    }

    @Test
    @Rule("122.1")
    void anEffectThatRemovesACounterOfNoNamedKindIsNotImplemented() {
        var creature = scenario.permanent(ALICE, creature(1, 1));
        counters(creature, Map.of(FATE, 1));
        var spell = scenario.hand(
                ALICE, instant(new Effect.RemoveCounters(permanents(), Amount.of(1), new CounterKind.AnyKind())));
        scenario.cast(ALICE, spell);

        assertThatThrownBy(scenario::resolveStack).isInstanceOf(UnsupportedElementException.class);
    }

    @Test
    @Rule({"122.1", "608.2h"})
    void countersOfAKindAreCounted() {
        var ability = free(Instructions.of(new Effect.GainLife(YOU, new Amount.CountersOn(THIS, CHARGE))));
        var artifact = scenario.permanent(ALICE, artifact(ability));
        counters(artifact, Map.of(CHARGE, 3, FATE, 5));

        scenario.activate(ALICE, artifact, ability);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(23);

        resolve(new Effect.If(
                new Condition.Compare(
                        new Amount.CountersOn(permanents(), new CounterKind.AnyKind()),
                        Comparison.AT_LEAST,
                        Amount.of(8)),
                List.of(GAIN),
                List.of()));
        assertThat(scenario.life(ALICE)).isEqualTo(24);
    }

    @Test
    @Rule("122.1")
    void aFilterMatchesThePermanentsWithACounterOfAKind() {
        var marked = scenario.permanent(ALICE, creature(1, 1));
        var other = scenario.permanent(ALICE, creature(1, 1));
        var charged = scenario.permanent(BOB, creature(1, 1));
        counters(marked, Map.of(FATE, 1));
        counters(charged, Map.of(CHARGE, 1));

        resolve(new Effect.Destroy(permanents(new ObjectFilter.Not(new ObjectFilter.WithCounter(FATE)))));
        assertThat(scenario.isOnBattlefield(marked)).isTrue();
        assertThat(scenario.isOnBattlefield(other)).isFalse();
        assertThat(scenario.isOnBattlefield(charged)).isFalse();
    }

    private static Ability.Activated free(Instructions instructions) {
        return new Ability.Activated(new Cost(List.of()), instructions, List.of());
    }

    @Test
    @Rule({"607.2a", "400.7"})
    void anAbilityFindsTheCardsThatAnotherAbilityOfItsObjectExiled() {
        var creatures =
                new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.CREATURE)));
        var exile = free(new Instructions.Plain(
                List.of(creatures), List.of(new Effect.Move(new Selection.Subject(0), new Destination.Exile()))));
        var back =
                free(Instructions.of(new Effect.Move(new Selection.ExiledWith(THIS), new Destination.Battlefield())));
        var count = free(Instructions.of(new Effect.GainLife(YOU, new Amount.Count(new Selection.Exiled()))));
        var sanctum = scenario.permanent(ALICE, artifact(exile, back, count));
        var other = scenario.permanent(ALICE, artifact(exile, back, count));
        var first = scenario.permanent(ALICE, creature(1, 1));
        var second = scenario.permanent(ALICE, creature(2, 2));
        var third = scenario.permanent(ALICE, creature(3, 3));

        scenario.answer(Question.TARGETS, first);
        scenario.activate(ALICE, sanctum, exile);
        scenario.resolveStack();
        scenario.answer(Question.TARGETS, second);
        scenario.activate(ALICE, sanctum, exile);
        scenario.resolveStack();
        scenario.answer(Question.TARGETS, third);
        scenario.activate(ALICE, other, exile);
        scenario.resolveStack();
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(3);

        scenario.activate(ALICE, sanctum, count);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(22);

        scenario.activate(ALICE, sanctum, back);
        scenario.resolveStack();
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);
        assertThat(scenario.battlefield(ALICE)).hasSize(4);

        scenario.activate(ALICE, sanctum, count);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(22);
    }

    @Test
    @Rule({"400.7", "607.2a", "608.2h"})
    void anObjectThatBecomesANewObjectForgetsTheCardsThatItExiled() {
        var exile = free(Instructions.of(new Effect.Move(
                new Selection.Top(Amount.of(1), new PlayerZone.Library(YOU)), new Destination.Exile())));
        var source = scenario.permanent(ALICE, artifact(exile));
        scenario.activate(ALICE, source, exile);
        scenario.resolveStack();
        assertThat(scenario.state().exiledWith(source)).hasSize(1);

        resolve(
                new Effect.Move(permanents(), new PlayerZone.Hand(YOU)),
                new Effect.Move(
                        new Selection.Every(new Objects(new PlayerZone.Hand(YOU), new ObjectFilter.Any())),
                        new Destination.Battlefield()));
        assertThat(scenario.battlefield(ALICE)).hasSize(1);
        var again = scenario.battlefield(ALICE).getFirst().id();
        assertThat(again).isNotEqualTo(source);
        // The new object exiled nothing. What the old one exiled is still known, for its abilities on the stack.
        assertThat(scenario.state().exiledWith(again)).isEmpty();
        assertThat(scenario.state().exiledWith(source)).hasSize(1);
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);
    }

    @Test
    @Rule({"106.4", "122.1", "608.2h"})
    void manaIsAddedForEachCounter() {
        var adding = new Ability.Activated(
                new Cost(List.of()),
                Instructions.of(new Effect.AddMana(
                        YOU,
                        new ProducedMana.ForEach(
                                new Amount.CountersOn(THIS, CHARGE),
                                new ProducedMana.Symbols(List.of(ManaType.BLACK))))),
                List.of());
        var altar = scenario.permanent(ALICE, artifact(adding));
        counters(altar, Map.of(CHARGE, 3));

        scenario.activate(ALICE, altar, adding);

        assertThat(scenario.state().player(ALICE).mana()).containsEntry(ManaType.BLACK, 3);
    }
}
