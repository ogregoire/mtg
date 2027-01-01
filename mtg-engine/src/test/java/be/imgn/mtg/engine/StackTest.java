package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.always;
import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.aura;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.card;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.self;
import static be.imgn.mtg.engine.Models.sorcery;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.ActivationLimit;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Entering;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StackTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Target CREATURE =
            new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.CREATURE)));
    private static final Selection.Subject TARGET = new Selection.Subject(0);
    private static final Nature MURDER =
            instant(new Instructions.Plain(List.of(CREATURE), List.of(new Effect.Destroy(TARGET))));

    private final Scenario scenario = new Scenario();

    @Test
    @Rule({"405.5", "608.1", "701.6a", "117.3c"})
    void theLastSpellResolvesFirst() {
        var gain = scenario.hand(ALICE, instant(new Effect.GainLife(new Selection.You(), Amount.of(5))));
        var counter = scenario.hand(
                BOB,
                instant(new Instructions.Plain(
                        List.of(new Target(Amount.of(1), new Objects(Zone.STACK, ObjectFilter.State.SPELL))),
                        List.of(new Effect.Counter(TARGET)))));
        scenario.cast(ALICE, gain);
        assertThat(scenario.active()).isEqualTo(ALICE);
        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.cast(BOB, counter);
        scenario.resolveStack();

        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(1);
        assertThat(scenario.size(Zone.GRAVEYARD, BOB)).isEqualTo(1);
    }

    @Test
    @Rule({"307.1", "302.1", "304.1", "702.8a"})
    void onlyInstantsAndFlashIgnoreTheTiming() {
        var sorcery = scenario.hand(BOB, sorcery(new Effect.GainLife(new Selection.You(), Amount.of(1))));
        var instant = scenario.hand(BOB, instant(new Effect.GainLife(new Selection.You(), Amount.of(1))));
        scenario.game().act(ALICE, new PlayerAction.Pass());

        assertThatThrownBy(() -> scenario.cast(BOB, sorcery)).isInstanceOf(IllegalActionException.class);
        scenario.resolve(BOB, instant);
        assertThat(scenario.life(BOB)).isEqualTo(21);
    }

    @Test
    @Rule({"608.3a", "601.2g", "601.2h", "302.6"})
    void aCreatureSpellIsPaidWithLandsAndEnters() {
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var bear = scenario.hand(ALICE, creature(2, 2));
        assertThatThrownBy(() -> scenario.cast(ALICE, bear)).isInstanceOf(IllegalActionException.class);
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(1);
        assertThat(scenario.battlefield(ALICE).getFirst().object().status().tapped())
                .isFalse();

        scenario.permanent(ALICE, basicLand(LandType.SWAMP));
        scenario.resolve(ALICE, bear);
        assertThat(scenario.battlefield(ALICE)).hasSize(3);
        assertThat(scenario.state().player(ALICE).mana()).isEmpty();
    }

    @Test
    @Rule({"601.2c", "734.1"})
    void aSpellWithoutLegalTargetCannotBeCast() {
        var murder = scenario.hand(ALICE, MURDER);
        assertThatThrownBy(() -> scenario.cast(ALICE, murder)).isInstanceOf(IllegalActionException.class);
        assertThat(scenario.find(murder).orElseThrow().object().zone()).isEqualTo(Zone.HAND);
        assertThat(scenario.state().zone(Zone.STACK)).isEmpty();
    }

    @Test
    @Rule({"608.2b", "400.7"})
    void aSpellWithoutLegalTargetsLeftDoesNothing() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        var drain = scenario.hand(
                ALICE,
                instant(new Instructions.Plain(
                        List.of(CREATURE),
                        List.of(new Effect.Destroy(TARGET), new Effect.GainLife(new Selection.You(), Amount.of(3))))));
        var murder = scenario.hand(BOB, MURDER);
        scenario.cast(ALICE, drain);
        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.cast(BOB, murder);
        scenario.resolveStack();

        assertThat(scenario.isOnBattlefield(bear)).isFalse();
        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(1);
    }

    @Test
    @Rule({"702.11b", "702.18a", "702.16b"})
    void hexproofStopsOnlyOpponents() {
        scenario.permanent(BOB, creature(2, 2, KeywordAbility.Simple.HEXPROOF));
        var alices = scenario.hand(ALICE, MURDER);
        var bobs = scenario.hand(BOB, MURDER);
        assertThatThrownBy(() -> scenario.cast(ALICE, alices)).isInstanceOf(IllegalActionException.class);
        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.resolve(BOB, bobs);
        assertThat(scenario.battlefield(BOB)).isEmpty();

        scenario.permanent(ALICE, creature(2, 2, KeywordAbility.Simple.SHROUD));
        assertThatThrownBy(() -> scenario.cast(ALICE, alices)).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule({"107.3a", "601.2b", "115.4"})
    void xIsChosenAndPaid() {
        for (var i = 0; i < 4; i++) {
            scenario.permanent(ALICE, basicLand(LandType.MOUNTAIN));
        }
        var cost = new PrintedCost.Mana(new ManaCost(List.of(ManaSymbol.Special.X, ManaType.RED)));
        var blaze = scenario.hand(
                ALICE,
                Models.card(
                        cost,
                        new TypeLine(Set.of(), Set.of(CardType.SORCERY), Set.of()),
                        new Stats.None(),
                        new Ability.Spell(new Instructions.Plain(
                                List.of(new Target(Amount.of(1), new TargetKind.AnyTarget())),
                                List.of(new Effect.DealDamage(new Selection.This(), new Amount.X(), TARGET))))));
        scenario.answer(Question.TARGETS, BOB);
        scenario.setNumber(4);
        assertThatThrownBy(() -> scenario.cast(ALICE, blaze)).isInstanceOf(IllegalActionException.class);
        scenario.setNumber(3);
        scenario.resolve(ALICE, blaze);
        assertThat(scenario.life(BOB)).isEqualTo(17);
    }

    @Test
    @Rule({"700.2a", "601.2b"})
    void onlyAPossibleModeCanBeChosen() {
        var charm = instant(new Instructions.Modal(
                Amount.of(1),
                List.of(
                        new Instructions.Plain(List.of(CREATURE), List.of(new Effect.Destroy(TARGET))),
                        new Instructions.Plain(
                                List.of(), List.of(new Effect.GainLife(new Selection.You(), Amount.of(2)))))));
        scenario.resolve(ALICE, scenario.hand(ALICE, charm));
        assertThat(scenario.life(ALICE)).isEqualTo(22);

        var bear = scenario.permanent(BOB, creature(2, 2));
        scenario.resolve(ALICE, scenario.hand(ALICE, charm));
        assertThat(scenario.isOnBattlefield(bear)).isFalse();
        assertThat(scenario.life(ALICE)).isEqualTo(22);
    }

    @Test
    @Rule({"303.4a", "303.4c", "608.3c", "704.5m"})
    void anAuraEntersAttachedAndFallsOffWithItsCreature() {
        var bear = scenario.permanent(ALICE, creature(2, 2));
        var strength = aura(
                type(CardType.CREATURE),
                always(
                        new Selection.Enchanted(),
                        new Modification.AddPowerAndToughness(Size.of(Amount.of(2), Amount.of(1)))));
        scenario.resolve(ALICE, scenario.hand(ALICE, strength));
        assertThat(scenario.find(bear).orElseThrow().characteristics().power()).hasValue(4);

        scenario.resolve(ALICE, scenario.hand(ALICE, MURDER));
        assertThat(scenario.battlefield(ALICE)).isEmpty();
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(3);
    }

    @Test
    @Rule({"602.2", "602.5b", "118.3"})
    void anActivatedAbilityHasCostsAndLimits() {
        var ability = new Ability.Activated(
                new Cost(List.of(new CostComponent.PayLife(Amount.of(2)))),
                Instructions.of(new Effect.Draw(new Selection.You(), Amount.of(1))),
                List.of(new ActivationLimit.TimesEachTurn(1)));
        var tower = scenario.permanent(ALICE, artifact(ability));
        assertThatThrownBy(() -> scenario.activate(BOB, tower, ability)).isInstanceOf(IllegalActionException.class);
        scenario.activate(ALICE, tower, ability);
        assertThat(scenario.life(ALICE)).isEqualTo(18);
        assertThat(scenario.size(Zone.HAND, ALICE)).isZero();
        scenario.resolveStack();
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(1);
        assertThatThrownBy(() -> scenario.activate(ALICE, tower, ability)).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule({"113.6j", "602.2"})
    void anAbilityThatDiscardsItsCardFunctionsOnlyInTheHand() {
        var cycling = new Ability.Activated(
                new Cost(List.of(new CostComponent.Discard(new Selection.This()))),
                Instructions.of(new Effect.Draw(new Selection.You(), Amount.of(1))),
                List.of());
        var onBattlefield = scenario.permanent(ALICE, creature(2, 2, cycling));
        var inHand = scenario.hand(ALICE, creature(2, 2, cycling));
        assertThatThrownBy(() -> scenario.activate(ALICE, onBattlefield, cycling))
                .isInstanceOf(IllegalActionException.class);
        scenario.activate(ALICE, inHand, cycling);
        scenario.resolveStack();

        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(1);
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(1);
    }

    @Test
    @Rule({"113.7a", "400.7j", "701.21a"})
    void anAbilityExistsWithoutItsSourceAndFindsWhatItsCostMoved() {
        var ability = new Ability.Activated(
                new Cost(List.of(new CostComponent.Sacrifice(new Selection.This()))),
                Instructions.of(
                        new Effect.DealDamage(
                                new Selection.This(),
                                new Amount.StatOf(Stat.POWER, new Selection.This()),
                                new Selection.EachPlayer(PlayerGroup.OPPONENTS)),
                        new Effect.Move(
                                new Selection.This(),
                                new PlayerZone.Hand(new Selection.OwnerOf(new Selection.Each.It())))),
                List.of());
        var bear = scenario.permanent(ALICE, creature(2, 2, ability));
        scenario.activate(ALICE, bear, ability);
        assertThat(scenario.battlefield(ALICE)).isEmpty();
        scenario.resolveStack();

        assertThat(scenario.life(BOB)).isEqualTo(18);
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(1);
    }

    @Test
    @Rule({"603.3b", "101.4"})
    void triggeredAbilitiesOfTheActivePlayerResolveLast() {
        var gain = new Ability.Triggered(
                new EventPattern.SpellCast(new ObjectFilter.Any(), new Selection.EachPlayer(PlayerGroup.ALL)),
                new Condition.Always(),
                Instructions.of(new Effect.GainLife(new Selection.You(), Amount.of(1))));
        scenario.permanent(BOB, enchantment(gain));
        scenario.permanent(ALICE, enchantment(gain));
        scenario.cast(ALICE, scenario.hand(ALICE, instant(new Effect.Draw(new Selection.You(), Amount.of(1)))));

        assertThat(scenario.state().zone(Zone.STACK)).hasSize(3);
        scenario.passAll();
        assertThat(scenario.life(BOB)).isEqualTo(21);
        assertThat(scenario.life(ALICE)).isEqualTo(20);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(21);
    }

    @Test
    @Rule({"603.4", "608.2a"})
    void anAbilityChecksItsConditionTwice() {
        var condition = new Condition.Compare(
                new Amount.Count(new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.CREATURE))),
                Comparison.AT_LEAST,
                Amount.of(1));
        scenario.permanent(
                ALICE,
                enchantment(new Ability.Triggered(
                        new EventPattern.StepBegins(TurnPart.BEGINNING_OF_COMBAT, new Selection.You()),
                        condition,
                        Instructions.of(new Effect.GainLife(new Selection.You(), Amount.of(1))))));
        scenario.permanent(BOB, creature(2, 2));
        scenario.passAll();
        assertThat(scenario.state().zone(Zone.STACK)).hasSize(1);
        scenario.resolve(ALICE, scenario.hand(ALICE, MURDER));
        assertThat(scenario.life(ALICE)).isEqualTo(20);

        scenario.passUntil(TurnPart.UPKEEP);
        scenario.passUntil(TurnPart.UPKEEP);
        scenario.passUntil(TurnPart.BEGINNING_OF_COMBAT);
        assertThat(scenario.state().zone(Zone.STACK)).isEmpty();
    }

    @Test
    @Rule({"603.6c", "603.10a", "400.7e"})
    void aDyingCreatureTriggersAndIsFoundInTheGraveyard() {
        scenario.permanent(
                BOB,
                creature(
                        3,
                        2,
                        new Ability.Triggered(
                                EventPattern.dies(self()),
                                new Condition.Always(),
                                Instructions.of(
                                        new Effect.GainLife(
                                                new Selection.You(),
                                                new Amount.StatOf(
                                                        Stat.POWER, new Selection.FromEvent(EventRole.OBJECT))),
                                        new Effect.Move(
                                                new Selection.This(),
                                                new PlayerZone.Hand(
                                                        new Selection.OwnerOf(new Selection.Each.It())))))));
        scenario.resolve(ALICE, scenario.hand(ALICE, MURDER));

        assertThat(scenario.life(BOB)).isEqualTo(23);
        assertThat(scenario.size(Zone.HAND, BOB)).isEqualTo(1);
    }

    @Test
    @Rule({"603.7a", "603.7b", "400.7j"})
    void aDelayedAbilityReturnsWhatWasExiled() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        var flicker = instant(new Instructions.Plain(
                List.of(CREATURE),
                List.of(
                        new Effect.Move(TARGET, new Destination.Exile()),
                        new Effect.Delay(
                                new Ability.Triggered(
                                        new EventPattern.StepBegins(
                                                TurnPart.END, new Selection.EachPlayer(PlayerGroup.ALL)),
                                        new Condition.Always(),
                                        Instructions.of(new Effect.Move(
                                                TARGET,
                                                new Destination.Battlefield(List.of(
                                                        new Entering.Tapped(),
                                                        new Entering.UnderControlOf(new Selection.OwnerOf(TARGET))))))),
                                new Duration.None()))));
        scenario.resolve(ALICE, scenario.hand(ALICE, flicker));
        assertThat(scenario.size(Zone.EXILE, BOB)).isEqualTo(1);
        scenario.passUntil(TurnPart.END);
        scenario.resolveStack();

        assertThat(scenario.isOnBattlefield(bear)).isFalse();
        assertThat(scenario.battlefield(BOB)).hasSize(1);
        assertThat(scenario.battlefield(BOB).getFirst().object().status().tapped())
                .isTrue();
        assertThat(scenario.state().delayed()).isEmpty();
    }

    @Test
    @Rule({"118.12a", "605.3a"})
    void aPlayerCanPayToAvoidAnEffect() {
        scenario.permanent(BOB, basicLand(LandType.ISLAND));
        var tax = instant(new Effect.If(
                new Condition.Unless(new Condition.Pays(
                        new Selection.EachPlayer(PlayerGroup.OPPONENTS),
                        new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(new ManaSymbol.Generic(1)))))))),
                List.of(new Effect.LoseLife(new Selection.EachPlayer(PlayerGroup.OPPONENTS), Amount.of(3))),
                List.of()));
        scenario.agree(Question.PAY);
        scenario.resolve(ALICE, scenario.hand(ALICE, tax));
        assertThat(scenario.life(BOB)).isEqualTo(20);
        assertThat(scenario.battlefield(BOB).getFirst().object().status().tapped())
                .isTrue();

        var again = scenario.hand(ALICE, tax);
        scenario.cast(ALICE, again);
        assertThatThrownBy(scenario::resolveStack).isInstanceOf(IllegalActionException.class);
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }

    @Test
    @Rule("118.12a")
    void aPlayerWhoDoesNotPayDoesNotAvoidTheEffect() {
        var tax = instant(new Effect.If(
                new Condition.Unless(new Condition.Pays(
                        new Selection.EachPlayer(PlayerGroup.OPPONENTS),
                        new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(new ManaSymbol.Generic(1)))))))),
                List.of(new Effect.LoseLife(new Selection.EachPlayer(PlayerGroup.OPPONENTS), Amount.of(3))),
                List.of()));
        scenario.resolve(ALICE, scenario.hand(ALICE, tax));
        assertThat(scenario.life(BOB)).isEqualTo(17);
    }

    @Test
    @Rule("118.12")
    void somethingHappensIfAPlayerPays() {
        scenario.permanent(ALICE, basicLand(LandType.ISLAND));
        var offer = instant(new Effect.If(
                new Condition.Pays(
                        new Selection.You(),
                        new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(new ManaSymbol.Generic(1))))))),
                List.of(new Effect.GainLife(new Selection.You(), Amount.of(3))),
                List.of()));
        scenario.agree(Question.PAY);
        scenario.resolve(ALICE, scenario.hand(ALICE, offer));
        assertThat(scenario.life(ALICE)).isEqualTo(23);

        var again = scenario.hand(ALICE, offer);
        scenario.cast(ALICE, again);
        assertThatThrownBy(scenario::resolveStack).isInstanceOf(IllegalActionException.class);
        assertThat(scenario.life(ALICE)).isEqualTo(23);
        assertThat(scenario.state().zone(Zone.STACK)).hasSize(1);
    }

    @Test
    @Rule({"118.3", "118.3c", "605.3a"})
    void aPlayerWithAnEmptyPoolCanSayYesAndThenProduceTheMana() {
        scenario.permanent(ALICE, basicLand(LandType.ISLAND));
        var offer = instant(new Effect.If(
                new Condition.Pays(
                        new Selection.You(),
                        new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(new ManaSymbol.Generic(1))))))),
                List.of(new Effect.GainLife(new Selection.You(), Amount.of(3))),
                List.of()));
        scenario.agree(Question.PAY);
        assertThat(scenario.state().player(ALICE).mana().values().stream()
                        .mapToInt(Integer::intValue)
                        .sum())
                .isZero();
        scenario.resolve(ALICE, scenario.hand(ALICE, offer));
        assertThat(scenario.life(ALICE)).isEqualTo(23);
        assertThat(scenario.asked()).contains(Question.PAY, Question.MANA_ABILITY);
    }

    @Test
    @Rule("118.3")
    void aPlayerWhoLacksWhatACostAsksForBesidesManaIsNotAsked() {
        var offer = instant(new Effect.If(
                new Condition.Pays(new Selection.You(), new Cost(List.of(new CostComponent.PayLife(Amount.of(25))))),
                List.of(new Effect.Draw(new Selection.You(), Amount.of(1))),
                List.of()));
        scenario.agree(Question.PAY);
        scenario.resolve(ALICE, scenario.hand(ALICE, offer));
        assertThat(scenario.asked()).doesNotContain(Question.PAY);
        assertThat(scenario.size(Zone.HAND, ALICE)).isZero();
    }

    @Test
    @Rule("118.3")
    void aPlayerWhoSaysNoPaysNothing() {
        scenario.permanent(ALICE, basicLand(LandType.ISLAND));
        var offer = instant(new Effect.If(
                new Condition.Pays(
                        new Selection.You(),
                        new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(new ManaSymbol.Generic(1))))))),
                List.of(new Effect.GainLife(new Selection.You(), Amount.of(3))),
                List.of()));
        scenario.resolve(ALICE, scenario.hand(ALICE, offer));
        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(scenario.asked()).contains(Question.PAY);
    }

    @Test
    @Rule({"101.2", "113.6g", "701.6a"})
    void aSpellThatCannotBeCounteredResolves() {
        for (var i = 0; i < 4; i++) {
            scenario.permanent(ALICE, basicLand(LandType.FOREST));
        }
        var spells = new Selection.Every(new Objects(Zone.STACK, type(CardType.CREATURE)));
        var counter = instant(new Effect.Counter(spells));
        var protectedSpell = creature(
                2, 2, new Ability.Static(new Condition.Always(), new Continuous.CantBeCountered(ObjectFilter.self())));
        scenario.cast(ALICE, scenario.hand(ALICE, protectedSpell));
        scenario.resolve(ALICE, scenario.hand(ALICE, counter));
        assertThat(scenario.battlefield(ALICE)).hasSize(5);

        scenario.cast(ALICE, scenario.hand(ALICE, creature(2, 2)));
        scenario.resolve(ALICE, scenario.hand(ALICE, counter));
        assertThat(scenario.state().zone(Zone.STACK)).isEmpty();
        assertThat(scenario.battlefield(ALICE)).hasSize(5);
    }

    @Test
    @Rule({"118.7", "118.7a", "601.2f"})
    void effectsChangeWhatASpellCosts() {
        var three = new ManaCost(List.of(new ManaSymbol.Generic(3)));
        scenario.permanent(
                BOB,
                artifact(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.CostMore(
                                new Selection.Each(new Objects(Zone.STACK, ObjectFilter.State.SPELL)),
                                three,
                                new Condition.Unless(new Condition.DuringTurnOf(
                                        new Selection.ControllerOf(new Selection.Each.It())))))));
        var gain = new Ability.Spell(Instructions.of(new Effect.GainLife(new Selection.You(), Amount.of(1))));
        var types = new TypeLine(Set.of(), Set.of(CardType.INSTANT), Set.of());
        var cheaper = new Ability.Static(
                new Condition.Compare(new Amount.LifeTotal(new Selection.You()), Comparison.AT_MOST, Amount.of(20)),
                new Continuous.CostLess(new Selection.This(), three));
        var cost = new PrintedCost.Mana(new ManaCost(List.of(new ManaSymbol.Generic(2))));
        scenario.resolve(ALICE, scenario.hand(ALICE, card(cost, types, new Stats.None(), gain, cheaper)));
        assertThat(scenario.life(ALICE)).isEqualTo(21);

        scenario.game().act(ALICE, new PlayerAction.Pass());
        var free = scenario.hand(BOB, instant(new Effect.GainLife(new Selection.You(), Amount.of(1))));
        assertThatThrownBy(() -> scenario.cast(BOB, free)).isInstanceOf(IllegalActionException.class);
    }
}
