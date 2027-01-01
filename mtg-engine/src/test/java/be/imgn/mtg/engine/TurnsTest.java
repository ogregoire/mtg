package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Outcome;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Turn;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Size;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TurnsTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;

    private final Scenario scenario = new Scenario();

    private static List<CardDefinition> deck(int size) {
        var land = (Nature.Card) basicLand(LandType.FOREST);
        return Collections.nCopies(size, land.definition());
    }

    @Test
    @Rule({"103.5", "103.8a", "500.1", "504.1", "508.8", "502.4"})
    void aTurnGoesThroughAllStepsWithPriority() {
        var game = Scenario.start(List.of(deck(20), deck(20)), 7, scenario);
        var state = game.board().state();
        var parts = new ArrayList<TurnPart>();
        while (state.turn().number() == 1) {
            parts.add(state.turn().part());
            game.act(ALICE, new PlayerAction.Pass());
            game.act(BOB, new PlayerAction.Pass());
        }

        assertThat(parts)
                .containsExactly(
                        TurnPart.UPKEEP,
                        TurnPart.DRAW,
                        TurnPart.PRECOMBAT_MAIN,
                        TurnPart.BEGINNING_OF_COMBAT,
                        TurnPart.DECLARE_ATTACKERS,
                        TurnPart.END_OF_COMBAT,
                        TurnPart.POSTCOMBAT_MAIN,
                        TurnPart.END);
        assertThat(state.zone(Zone.HAND, ALICE)).hasSize(7);
        assertThat(state.turn()).isEqualTo(new Turn(2, BOB, TurnPart.UPKEEP));

        game.act(BOB, new PlayerAction.Pass());
        game.act(ALICE, new PlayerAction.Pass());
        assertThat(state.zone(Zone.HAND, BOB)).hasSize(8);
    }

    @Test
    @Rule({"103.5", "103.5c"})
    void everyMulliganCostsACardExceptTheFirstOfAMultiplayerGame() {
        scenario.agree(Question.MULLIGAN);
        var two =
                Scenario.start(List.of(deck(20), deck(20)), 7, scenario).board().state();
        assertThat(two.zone(Zone.HAND, ALICE)).isEmpty();
        assertThat(two.zone(Zone.LIBRARY, ALICE)).hasSize(20);
        assertThat(scenario.asked().stream().filter(Question.MULLIGAN::equals)).hasSize(14);

        scenario.asked().clear();
        Scenario.start(List.of(deck(20), deck(20), deck(20)), 7, scenario);
        assertThat(scenario.asked().stream().filter(Question.MULLIGAN::equals)).hasSize(24);
    }

    @Test
    @Rule({"104.2a", "104.3c", "704.5b"})
    void drawingFromAnEmptyLibraryLoses() {
        var game = Scenario.start(List.of(deck(20), deck(7)), 7, scenario);
        while (game.outcome().isEmpty()) {
            game.act(game.priority().orElseThrow(), new PlayerAction.Pass());
        }

        assertThat(game.outcome()).contains(new Outcome.Won(ALICE));
        assertThat(game.board().state().turn().part()).isEqualTo(TurnPart.DRAW);
        assertThat(game.actions()).isEmpty();
    }

    @Test
    @Rule({"514.1", "514.2"})
    void theCleanupStepDiscardsAndEndsEffects() {
        var bear = scenario.permanent(ALICE, creature(2, 2));
        for (var i = 0; i < 9; i++) {
            scenario.hand(ALICE, basicLand(LandType.ISLAND));
        }
        var growth = scenario.hand(
                ALICE,
                instant(
                        new Effect.Apply(
                                new Continuous.Modify(
                                        permanents(type(CardType.CREATURE)),
                                        List.of(new Modification.AddPowerAndToughness(new Size.Each(Amount.of(3))))),
                                Duration.Fixed.UNTIL_END_OF_TURN),
                        new Effect.DealDamage(
                                new Selection.This(), Amount.of(4), permanents(type(CardType.CREATURE)))));
        scenario.resolve(ALICE, growth);
        assertThat(scenario.find(bear).orElseThrow().characteristics().power()).hasValue(5);

        scenario.passUntil(TurnPart.UPKEEP);
        var after = scenario.find(bear).orElseThrow();
        assertThat(after.characteristics().power()).hasValue(2);
        assertThat(after.object().status().damage()).isZero();
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(7);
    }

    @Test
    @Rule({"305.2", "305.3", "116.2a"})
    void aPlayerPlaysOneLandInTheirOwnMainPhase() {
        var first = scenario.hand(ALICE, basicLand(LandType.ISLAND));
        var second = scenario.hand(ALICE, basicLand(LandType.ISLAND));
        var third = scenario.hand(BOB, basicLand(LandType.ISLAND));
        scenario.play(ALICE, first);

        assertThat(scenario.battlefield(ALICE)).hasSize(1);
        assertThatThrownBy(() -> scenario.play(ALICE, second)).isInstanceOf(IllegalActionException.class);
        assertThatThrownBy(() -> scenario.play(BOB, third)).isInstanceOf(IllegalActionException.class);

        scenario.permanent(
                ALICE,
                enchantment(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.AdditionalLandPlays(new Selection.You(), Amount.of(1)))));
        scenario.play(ALICE, second);
        assertThat(scenario.battlefield(ALICE)).hasSize(3);
    }

    @Test
    @Rule({"106.4", "305.6", "500.5"})
    void unspentManaEmpties() {
        var forest = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var tap = (Ability.Activated) scenario.find(forest)
                .orElseThrow()
                .characteristics()
                .abilities()
                .getFirst()
                .written();
        scenario.activate(ALICE, forest, tap);
        assertThat(scenario.state().player(ALICE).mana()).containsExactly(Map.entry(ManaType.GREEN, 1));
        assertThat(scenario.state().zone(Zone.STACK)).isEmpty();

        scenario.passAll();
        assertThat(scenario.state().player(ALICE).mana()).isEmpty();
        assertThatThrownBy(() -> scenario.activate(ALICE, forest, tap)).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule({"502.3", "603.2b", "117.3a"})
    void permanentsUntapAndAbilitiesTriggerInTheUpkeep() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        scenario.state()
                .object(bear)
                .ifPresent(object -> scenario.state()
                        .update(object.withStatus(object.status().withTapped(true))));
        scenario.permanent(
                BOB,
                enchantment(new Ability.Triggered(
                        new EventPattern.StepBegins(TurnPart.UPKEEP, new Selection.You()),
                        new Condition.Always(),
                        Instructions.of(new Effect.GainLife(new Selection.You(), Amount.of(1))))));
        scenario.passUntil(TurnPart.UPKEEP);

        assertThat(scenario.find(bear).orElseThrow().object().status().tapped()).isFalse();
        assertThat(scenario.state().zone(Zone.STACK)).hasSize(1);
        assertThat(scenario.active()).isEqualTo(BOB);
        scenario.passAll();
        assertThat(scenario.life(BOB)).isEqualTo(21);
        assertThat(scenario.state().turn().part()).isEqualTo(TurnPart.UPKEEP);
    }

    @Test
    @Rule("514.3a")
    void anAbilityThatTriggersDuringCleanupGivesPriorityAndAnotherCleanupStep() {
        scenario.permanent(
                ALICE,
                enchantment(new Ability.Triggered(
                        new EventPattern.ZoneChange(new ObjectFilter.Any(), Zone.HAND, Zone.GRAVEYARD),
                        new Condition.Always(),
                        Instructions.of(new Effect.LoseLife(new Selection.You(), Amount.of(1))))));
        for (var i = 0; i < 8; i++) {
            scenario.hand(ALICE, basicLand(LandType.ISLAND));
        }
        scenario.passUntil(TurnPart.CLEANUP);
        assertThat(scenario.state().zone(Zone.STACK)).hasSize(1);
        scenario.passAll();
        assertThat(scenario.life(ALICE)).isEqualTo(19);
        assertThat(scenario.state().turn().part()).isEqualTo(TurnPart.CLEANUP);
        scenario.passAll();
        assertThat(scenario.state().turn()).isEqualTo(new Turn(4, BOB, TurnPart.UPKEEP));
    }

    @Test
    @Rule({"500.1", "603.2b"})
    void aPhaseBeginsOnceWithItsFirstStep() {
        scenario.permanent(
                ALICE,
                enchantment(new Ability.Triggered(
                        new EventPattern.PhaseBegins(Phase.COMBAT, new Selection.You()),
                        new Condition.Always(),
                        Instructions.of(new Effect.GainLife(new Selection.You(), Amount.of(1))))));
        scenario.passUntil(TurnPart.BEGINNING_OF_COMBAT);
        assertThat(scenario.state().zone(Zone.STACK)).hasSize(1);
        scenario.passAll();
        assertThat(scenario.life(ALICE)).isEqualTo(21);

        scenario.passUntil(TurnPart.POSTCOMBAT_MAIN);
        assertThat(scenario.state().zone(Zone.STACK)).isEmpty();
        assertThat(scenario.life(ALICE)).isEqualTo(21);
    }

    @Test
    @Rule("500.1")
    void aConditionHoldsDuringEveryStepOfAPhase() {
        var bear = scenario.permanent(ALICE, creature(2, 2));
        scenario.permanent(
                ALICE,
                enchantment(new Ability.Static(
                        new Condition.During(new TurnPeriod.Phase(Phase.COMBAT), new Selection.You()),
                        new Continuous.Modify(
                                permanents(type(CardType.CREATURE)),
                                List.of(new Modification.AddPowerAndToughness(new Size.Each(Amount.of(1))))))));
        assertThat(scenario.find(bear).orElseThrow().characteristics().power()).hasValue(2);

        scenario.passUntil(TurnPart.BEGINNING_OF_COMBAT);
        assertThat(scenario.find(bear).orElseThrow().characteristics().power()).hasValue(3);
        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(scenario.find(bear).orElseThrow().characteristics().power()).hasValue(3);
        scenario.passUntil(TurnPart.POSTCOMBAT_MAIN);
        assertThat(scenario.find(bear).orElseThrow().characteristics().power()).hasValue(2);
    }

    @Test
    @Rule("502.3")
    void aPermanentThatNeverUntapsIsNotImplemented() {
        var land = scenario.permanent(BOB, basicLand(LandType.ISLAND));
        scenario.permanent(
                ALICE,
                enchantment(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.DoesntUntap(
                                new ObjectFilter.OfSubtype(LandType.ISLAND), new Condition.Always()))));
        var object = scenario.state().object(land).orElseThrow();
        scenario.state().update(object.withStatus(object.status().withTapped(true)));

        assertThatThrownBy(() -> scenario.passUntil(TurnPart.UPKEEP)).isInstanceOf(UnsupportedElementException.class);
    }

    @Test
    @Rule("502.3")
    void somePermanentsDoNotUntap() {
        var kept = scenario.permanent(BOB, basicLand(LandType.ISLAND));
        var other = scenario.permanent(BOB, basicLand(LandType.FOREST));
        scenario.permanent(
                ALICE,
                enchantment(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.DoesntUntap(
                                new ObjectFilter.OfSubtype(LandType.ISLAND),
                                new Condition.During(
                                        new TurnPeriod.Step(TurnPart.UNTAP),
                                        new Selection.ControllerOf(new Selection.Each.It()))))));
        for (var land : List.of(kept, other)) {
            var object = scenario.state().object(land).orElseThrow();
            scenario.state().update(object.withStatus(object.status().withTapped(true)));
        }
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.find(kept).orElseThrow().object().status().tapped()).isTrue();
        assertThat(scenario.find(other).orElseThrow().object().status().tapped())
                .isFalse();
    }

    @Test
    @Rule({"402.2", "514.1"})
    void aPlayerWithoutMaximumHandSizeKeepsEverything() {
        scenario.permanent(
                ALICE,
                enchantment(new Ability.Static(
                        new Condition.Always(), new Continuous.RemoveMaximumHandSize(new Selection.You()))));
        for (var i = 0; i < 9; i++) {
            scenario.hand(ALICE, basicLand(LandType.ISLAND));
        }
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(9);
    }
}
