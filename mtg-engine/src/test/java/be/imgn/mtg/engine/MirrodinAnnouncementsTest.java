package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.card;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.ManaUse;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What a player announces while casting or activating: the mana for X, targets on the stack, and a distribution. */
class MirrodinAnnouncementsTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.Subject TARGET = new Selection.Subject(0);
    private static final CounterKind PLUS_ONE = new CounterKind.PowerToughness(1, 1);
    private static final Effect GAIN = new Effect.GainLife(YOU, Amount.of(1));

    private final Scenario scenario = new Scenario();

    private static Ability.Activated free(Instructions instructions) {
        return new Ability.Activated(new Cost(List.of()), instructions, List.of());
    }

    /** "Spend only black mana on X. You gain X life.", for {X}{1}{B}. */
    private static Nature consuming() {
        var cost = new ManaCost(List.of(ManaSymbol.Special.X, new ManaSymbol.Generic(1), ManaType.BLACK));
        return card(
                new PrintedCost.Mana(cost),
                new TypeLine(Set.of(), Set.of(CardType.SORCERY), Set.of()),
                new Stats.None(),
                new Ability.Static(
                        new Condition.Always(), new Continuous.SpendOnly(Set.of(ManaType.BLACK), new ManaUse.X())),
                new Ability.Spell(Instructions.of(new Effect.GainLife(YOU, new Amount.X()))));
    }

    private void lands(LandType type, int count) {
        for (var i = 0; i < count; i++) {
            scenario.permanent(ALICE, basicLand(type));
        }
    }

    @Test
    @Rule({"107.3a", "601.2h"})
    void onlyBlackManaPaysForX() {
        lands(LandType.SWAMP, 3);
        lands(LandType.FOREST, 1);
        scenario.setNumber(2);

        scenario.resolve(ALICE, scenario.hand(ALICE, consuming()));
        assertThat(scenario.life(ALICE)).isEqualTo(22);
    }

    @Test
    @Rule({"107.3a", "118.3", "601.2h"})
    void otherManaDoesNotPayForX() {
        lands(LandType.SWAMP, 2);
        lands(LandType.FOREST, 2);
        scenario.setNumber(2);
        var spell = scenario.hand(ALICE, consuming());

        // Four mana are enough for {2}{1}{B}, but the two for X and the {B} need three black mana.
        assertThatThrownBy(() -> scenario.cast(ALICE, spell)).isInstanceOf(IllegalActionException.class);
        assertThat(scenario.life(ALICE)).isEqualTo(20);
    }

    @Test
    @Rule({"107.3a", "601.2h"})
    void theRestOfTheCostIsPaidWithAnyMana() {
        lands(LandType.SWAMP, 1);
        lands(LandType.FOREST, 1);
        scenario.setNumber(0);

        scenario.resolve(ALICE, scenario.hand(ALICE, consuming()));
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(1);
    }

    /** "Counter target activated ability from an artifact source." */
    private static Ability.Activated ouphe() {
        var ability = new ObjectFilter.AllOf(
                List.of(ObjectFilter.State.ACTIVATED_ABILITY, new ObjectFilter.FromSource(type(CardType.ARTIFACT))));
        return free(new Instructions.Plain(
                List.of(new Target(Amount.of(1), new Objects(Zone.STACK, ability))),
                List.of(new Effect.Counter(TARGET))));
    }

    @Test
    @Rule({"113.7", "113.9", "701.6a"})
    void anActivatedAbilityFromAnArtifactIsCountered() {
        var gain = free(Instructions.of(GAIN));
        var trinket = scenario.permanent(ALICE, artifact(gain));
        var counter = ouphe();
        var ouphe = scenario.permanent(BOB, creature(1, 1, counter));

        scenario.activate(ALICE, trinket, gain);
        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.answer(Question.TARGETS, choice -> {
            assertThat(choice.options()).hasSize(1);
            return List.of(choice.options().getFirst());
        });
        scenario.activate(BOB, ouphe, counter);
        scenario.resolveStack();

        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(scenario.state().zone(Zone.STACK)).isEmpty();
    }

    @Test
    @Rule({"113.3b", "113.7", "115.1"})
    void anAbilityFromACreatureAndASpellAreNotTargets() {
        var gain = free(Instructions.of(GAIN));
        var bear = scenario.permanent(ALICE, creature(2, 2, gain));
        var counter = ouphe();
        var ouphe = scenario.permanent(BOB, creature(1, 1, counter));

        scenario.activate(ALICE, bear, gain);
        scenario.cast(ALICE, scenario.hand(ALICE, instant(GAIN)));
        scenario.game().act(ALICE, new PlayerAction.Pass());
        assertThatThrownBy(() -> scenario.activate(BOB, ouphe, counter)).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule({"113.3c", "115.1"})
    void aTriggeredAbilityFromAnArtifactIsNotATarget() {
        var trigger = new Ability.Triggered(
                new EventPattern.StepBegins(TurnPart.UPKEEP, YOU), new Condition.Always(), Instructions.of(GAIN));
        scenario.permanent(ALICE, artifact(trigger));
        var counter = ouphe();
        var ouphe = scenario.permanent(BOB, creature(1, 1, counter));
        scenario.passUntil(TurnPart.UPKEEP);
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().zone(Zone.STACK)).hasSize(1);

        scenario.game().act(ALICE, new PlayerAction.Pass());
        assertThatThrownBy(() -> scenario.activate(BOB, ouphe, counter)).isInstanceOf(IllegalActionException.class);
    }

    /** "Distribute three +1/+1 counters among one, two, or three target creatures." */
    private static Nature forging(Quantity quantity) {
        return instant(new Instructions.Plain(
                List.of(new Target(quantity, new Objects(Zone.BATTLEFIELD, type(CardType.CREATURE)))),
                List.of(new Effect.DistributeCounters(Amount.of(3), PLUS_ONE, TARGET))));
    }

    private static Quantity oneToThree() {
        return new Quantity.OneOf(List.of(Amount.of(1), Amount.of(2), Amount.of(3)));
    }

    private int power(ObjectId creature) {
        return scenario.find(creature).orElseThrow().characteristics().power().orElseThrow();
    }

    @Test
    @Rule({"122.6", "601.2d"})
    void countersAreDistributedAmongTheTargetsAsAnnounced() {
        var first = scenario.permanent(ALICE, creature(1, 1));
        var second = scenario.permanent(ALICE, creature(1, 1));
        var third = scenario.permanent(ALICE, creature(1, 1));
        scenario.answer(Question.TARGETS, first, second);

        scenario.resolve(ALICE, scenario.hand(ALICE, forging(oneToThree())));
        // The scenario gives every target one, and the rest to the first.
        assertThat(power(first)).isEqualTo(3);
        assertThat(power(second)).isEqualTo(2);
        assertThat(power(third)).isEqualTo(1);
    }

    @Test
    @Rule({"107.1c", "601.2c"})
    void atLeastOneAndAtMostThreeTargetsAreChosen() {
        var creatures = List.of(
                scenario.permanent(ALICE, creature(1, 1)),
                scenario.permanent(ALICE, creature(1, 1)),
                scenario.permanent(ALICE, creature(1, 1)),
                scenario.permanent(ALICE, creature(1, 1)));
        scenario.answer(Question.TARGETS, choice -> {
            assertThat(choice.minimum()).isEqualTo(1);
            assertThat(choice.maximum()).isEqualTo(3);
            return creatures.subList(0, 3);
        });

        scenario.resolve(ALICE, scenario.hand(ALICE, forging(oneToThree())));
        assertThat(creatures.stream().map(this::power)).containsExactly(2, 2, 2, 1);
    }

    @Test
    @Rule({"601.2d", "608.2b"})
    void aTargetThatBecameIllegalGetsNoCounters() {
        var first = scenario.permanent(ALICE, creature(1, 1));
        var second = scenario.permanent(ALICE, creature(1, 1));
        scenario.answer(Question.TARGETS, first, second);
        scenario.cast(ALICE, scenario.hand(ALICE, forging(oneToThree())));
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(new Effect.Destroy(new Selection.Every(
                                new Objects(Zone.BATTLEFIELD, new ObjectFilter.Other(new Selection.This())))))));
        scenario.resolveStack();
        assertThat(scenario.isOnBattlefield(first)).isFalse();
    }

    @Test
    @Rule("107.1c")
    void numbersThatDoNotFollowEachOtherAreNotSupported() {
        scenario.permanent(ALICE, creature(1, 1));
        var gapped = new Quantity.OneOf(List.of(Amount.of(1), Amount.of(3)));
        var spell = scenario.hand(ALICE, forging(gapped));

        assertThatThrownBy(() -> scenario.cast(ALICE, spell)).isInstanceOf(UnsupportedElementException.class);
    }
}
