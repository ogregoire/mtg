package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.self;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Counters;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CostChange;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Stat;
import java.util.LinkedHashMap;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Costs for each of something, costs to attack and to block, and damage that players are dealt. */
class MirrodinCostsTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final CounterKind PLUS = new CounterKind.PowerToughness(1, 1);
    private static final CostComponent ONE = new CostComponent.Mana(new ManaCost(List.of(new ManaSymbol.Generic(1))));
    private static final Amount YOUR_ARTIFACTS = new Amount.Count(new Objects(
            Zone.BATTLEFIELD,
            new ObjectFilter.AllOf(List.of(type(CardType.ARTIFACT), new ObjectFilter.ControlledBy(YOU)))));
    private static final EventPattern OPPONENT_IS_DEALT_DAMAGE = new EventPattern.IsDealtDamage(
            new DamageRecipients.Players(new Selection.EachPlayer(PlayerGroup.OPPONENTS)));

    private final Scenario scenario = new Scenario();

    private void counters(ObjectId object, int count) {
        var counters = new LinkedHashMap<CounterKind, Counters>();
        counters.put(PLUS, new Counters(count, scenario.state().nextTimestamp()));
        scenario.state().update(scenario.state().object(object).orElseThrow().withCounters(counters));
    }

    private int counters(ObjectId object, CounterKind kind) {
        var counters = scenario.state().object(object).orElseThrow().counters().get(kind);
        return counters == null ? 0 : counters.count();
    }

    private boolean isTapped(ObjectId object) {
        return scenario.find(object).orElseThrow().object().status().tapped();
    }

    private static Ability.Static costly() {
        var unpaid = new Condition.Unless(new Condition.Pays(
                YOU, new Cost(List.of(new CostComponent.ForEach(new Amount.CountersOn(THIS, PLUS), ONE)))));
        return new Ability.Static(
                new Condition.Always(),
                List.of(new Continuous.CantAttack(self(), unpaid), new Continuous.CantBlock(self(), unpaid)));
    }

    private static Ability.Triggered countingDamage() {
        return new Ability.Triggered(
                OPPONENT_IS_DEALT_DAMAGE,
                new Condition.Always(),
                Instructions.of(new Effect.PutCounters(THIS, new Amount.EventAmount(), CounterKind.Marker.CHARGE)));
    }

    @Test
    @Rule({"120.1", "603.2c"})
    void aPlayerIsDealtDamageOnceByAllSourcesTogether() {
        var artifact = scenario.permanent(ALICE, artifact(countingDamage()));
        scenario.attack(scenario.permanent(ALICE, creature(2, 2)), BOB);
        scenario.attack(scenario.permanent(ALICE, creature(1, 1)), BOB);

        scenario.passUntil(TurnPart.COMBAT_DAMAGE);
        assertThat(scenario.state().zone(Zone.STACK)).hasSize(1);
        scenario.resolveStack();
        assertThat(scenario.life(BOB)).isEqualTo(17);
        assertThat(counters(artifact, CounterKind.Marker.CHARGE)).isEqualTo(3);
    }

    @Test
    @Rule({"120.1", "603.2c"})
    void damageToThePlayerWithTheAbilityIsNotDamageToAnOpponent() {
        var artifact = scenario.permanent(ALICE, artifact(countingDamage()));

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.DealDamage(THIS, Amount.of(2), YOU))));
        assertThat(scenario.life(ALICE)).isEqualTo(18);
        assertThat(counters(artifact, CounterKind.Marker.CHARGE)).isZero();
    }

    @Test
    @Rule("608.2i")
    void somethingHappenedThisTurnOnlyOnceItDid() {
        var unlessDamaged = new Effect.If(
                new Condition.Unless(new Condition.Happened(OPPONENT_IS_DEALT_DAMAGE, Period.THIS_TURN)),
                List.of(new Effect.LoseLife(YOU, Amount.of(1))),
                List.of());

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(unlessDamaged)));
        assertThat(scenario.life(ALICE)).isEqualTo(19);

        var bob = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.DealDamage(THIS, Amount.of(1), bob))));
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(unlessDamaged)));
        assertThat(scenario.life(ALICE)).isEqualTo(19);
    }

    @Test
    @Rule({"118.1", "118.12a", "608.2h"})
    void aCostForEachIsCountedWhenItIsPaid() {
        var unlessPaid = new Effect.If(
                new Condition.Unless(
                        new Condition.Pays(YOU, new Cost(List.of(new CostComponent.ForEach(YOUR_ARTIFACTS, ONE))))),
                List.of(new Effect.LoseLife(YOU, Amount.of(5))),
                List.of());
        scenario.permanent(ALICE, artifact());
        scenario.permanent(ALICE, artifact());
        var first = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var second = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.agree(Question.PAY);

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(unlessPaid)));
        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(isTapped(first)).isTrue();
        assertThat(isTapped(second)).isTrue();

        // With the lands tapped, the player can no longer pay {2}, and saying yes is refused.
        scenario.cast(ALICE, scenario.hand(ALICE, instant(unlessPaid)));
        assertThatThrownBy(scenario::resolveStack).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule({"601.2f", "608.2h"})
    void aSpellCostsMoreForEachPermanentOfItsController() {
        var count = new Amount.Count(new Objects(
                Zone.BATTLEFIELD,
                new ObjectFilter.AllOf(List.of(
                        type(CardType.ARTIFACT),
                        new ObjectFilter.ControlledBy(new Selection.ControllerOf(new Selection.Each.It()))))));
        var more = new Continuous.CostMore(
                new Selection.Each(new Objects(Zone.STACK, ObjectFilter.State.SPELL)),
                new CostChange.ForEach(count, new ManaCost(List.of(new ManaSymbol.Generic(1)))));
        scenario.permanent(BOB, enchantment(new Ability.Static(new Condition.Always(), more)));
        scenario.permanent(ALICE, artifact());
        scenario.permanent(BOB, artifact());
        scenario.permanent(BOB, artifact());
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var bear = scenario.hand(ALICE, creature(2, 2));

        // {1}{G} and {1} more for the one artifact of its controller.
        assertThatThrownBy(() -> scenario.cast(ALICE, bear)).isInstanceOf(IllegalActionException.class);
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.resolve(ALICE, bear);
        assertThat(scenario.battlefield(ALICE)).hasSize(5);
    }

    @Test
    @Rule({"106.4", "608.2h"})
    void anAmountOfManaIsAsMuchAsSomethingIsWorth() {
        var ability = new Ability.Activated(
                new Cost(List.of(new CostComponent.Tap(THIS))),
                Instructions.of(new Effect.AddMana(
                        YOU,
                        new ProducedMana.AmountOf(
                                new Amount.StatOf(Stat.POWER, THIS),
                                new ProducedMana.Symbols(List.of(ManaType.GREEN))))),
                List.of());
        var elf = scenario.permanent(ALICE, creature(3, 1, ability));

        scenario.activate(ALICE, elf, ability);
        assertThat(scenario.state().player(ALICE).mana()).containsEntry(ManaType.GREEN, 3);
    }

    @Test
    @Rule({"508.1h", "508.1i", "508.1j"})
    void aCostToAttackIsPaidAsTheCreatureIsDeclared() {
        var myr = scenario.permanent(ALICE, creature(2, 2, costly()));
        counters(myr, 1);
        var land = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.attack(myr, BOB);

        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(isTapped(land)).isTrue();
        assertThat(scenario.life(BOB)).isEqualTo(17);
    }

    @Test
    @Rule({"508.1h", "508.1j"})
    void aCreatureCannotAttackWhenItsCostIsNotPaid() {
        var myr = scenario.permanent(ALICE, creature(2, 2, costly()));
        counters(myr, 2);
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.attack(myr, BOB);

        assertThatThrownBy(() -> scenario.passUntil(TurnPart.END_OF_COMBAT)).isInstanceOf(IllegalActionException.class);
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }

    @Test
    @Rule("508.1d")
    void aPlayerIsNotRequiredToPayForACreatureThatMustAttack() {
        var must = new Ability.Static(new Condition.Always(), new Continuous.MustAttack(self()));
        var myr = scenario.permanent(ALICE, creature(2, 2, costly(), must));
        counters(myr, 1);
        scenario.permanent(ALICE, basicLand(LandType.FOREST));

        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }

    @Test
    @Rule({"509.1d", "509.1e", "509.1f"})
    void aCostToBlockIsPaidAsTheCreatureIsDeclared() {
        var attacker = scenario.permanent(ALICE, creature(2, 2));
        var myr = scenario.permanent(BOB, creature(1, 3, costly()));
        counters(myr, 1);
        var land = scenario.permanent(BOB, basicLand(LandType.FOREST));
        scenario.attack(attacker, BOB);
        scenario.block(myr, attacker);

        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(isTapped(land)).isTrue();
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }

    @Test
    @Rule({"509.1c", "509.1d"})
    void aCreatureWithoutCountersBlocksForNothing() {
        var attacker = scenario.permanent(ALICE, creature(2, 2));
        var myr = scenario.permanent(BOB, creature(1, 3, costly()));
        scenario.attack(attacker, BOB);
        scenario.block(myr, attacker);

        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }
}
