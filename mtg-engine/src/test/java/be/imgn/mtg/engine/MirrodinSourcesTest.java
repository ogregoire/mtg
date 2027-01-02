package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.card;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.self;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Entering;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Sacrificable;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What an ability still knows about its source after the source moved, and what the source knows of its spell. */
class MirrodinSourcesTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.Subject TARGET = new Selection.Subject(0);
    private static final CounterKind CHARGE = CounterKind.Marker.CHARGE;
    private static final Selection.OfObjects THIS_IN_GRAVEYARD = new Selection.In(new PlayerZone.Graveyard(YOU), THIS);

    private static final Selection.OfObjects ARTIFACT_CREATURES = new Selection.Every(new Objects(
            Zone.BATTLEFIELD, new ObjectFilter.AllOf(List.of(type(CardType.ARTIFACT), type(CardType.CREATURE)))));

    private final Scenario scenario = new Scenario();

    private int counters(ObjectId object) {
        var counters = scenario.state().object(object).orElseThrow().counters().get(CHARGE);
        return counters == null ? 0 : counters.count();
    }

    /** "Return this card from your graveyard to the battlefield, then sacrifice a creature." */
    private static Ability.Activated returning() {
        return new Ability.Activated(
                new Cost(List.of()),
                Instructions.of(
                        new Effect.Move(THIS_IN_GRAVEYARD, new Destination.Battlefield()),
                        new Effect.Sacrifice(
                                YOU, new Sacrificable.PermanentsOfChoice(Amount.of(1), type(CardType.CREATURE)))),
                List.of());
    }

    @Test
    @Rule({"113.6b", "400.7", "608.2b"})
    void aCardReturnsItselfFromItsGraveyardToTheBattlefield() {
        var ability = returning();
        var card = scenario.put(Zone.GRAVEYARD, ALICE, creature(4, 1, ability));

        scenario.activate(ALICE, card, ability);
        scenario.resolveStack();
        // It returned, and was then the only creature to sacrifice.
        assertThat(scenario.battlefield(ALICE)).isEmpty();
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(1);
    }

    @Test
    @Rule({"400.7", "608.2h", "609.3"})
    void aCardThatLeftItsGraveyardDoesNotReturnButTheRestHappens() {
        var ability = returning();
        var card = scenario.put(Zone.GRAVEYARD, ALICE, creature(4, 1, ability));
        var bear = scenario.permanent(ALICE, creature(2, 2));

        scenario.activate(ALICE, card, ability);
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(new Effect.Move(
                                new Selection.Every(new Objects(Zone.GRAVEYARD, new ObjectFilter.Any())),
                                new Destination.Exile()))));
        scenario.resolveStack();

        assertThat(scenario.isOnBattlefield(bear)).isFalse();
        assertThat(scenario.battlefield(ALICE)).isEmpty();
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);
    }

    /** "When this creature dies, return another target artifact card from your graveyard to your hand." */
    private static Ability.Triggered retrieving() {
        var other = new ObjectFilter.AllOf(List.of(type(CardType.ARTIFACT), new ObjectFilter.Other(THIS)));
        return new Ability.Triggered(
                EventPattern.dies(self()),
                new Condition.Always(),
                new Instructions.Plain(
                        List.of(new Target(Amount.of(1), new Objects(new PlayerZone.Graveyard(YOU), other))),
                        List.of(new Effect.Move(TARGET, new PlayerZone.Hand(YOU)))));
    }

    private static Nature artifactCreature(Ability... abilities) {
        return card(
                Models.FREE,
                new TypeLine(Set.of(), Set.of(CardType.ARTIFACT, CardType.CREATURE), Set.of()),
                new Stats.Creature(new PrintedNumber.Fixed(1), new PrintedNumber.Fixed(1)),
                abilities);
    }

    @Test
    @Rule({"400.7", "603.3d", "603.10a"})
    void theCardThatACreatureBecameWhenItDiedIsNotAnotherCard() {
        scenario.permanent(ALICE, artifactCreature(retrieving()));

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.Destroy(ARTIFACT_CREATURES))));
        scenario.resolveStack();
        // The only artifact card in the graveyard is the creature itself, so the ability had no target.
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(2);
        assertThat(scenario.size(Zone.HAND, ALICE)).isZero();
    }

    @Test
    @Rule({"400.7", "603.10a"})
    void anotherCardIsStillALegalTarget() {
        scenario.permanent(ALICE, artifactCreature(retrieving()));
        scenario.put(Zone.GRAVEYARD, ALICE, artifact());

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.Destroy(ARTIFACT_CREATURES))));
        scenario.resolveStack();
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(1);
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(2);
    }

    @Test
    @Rule({"107.3m", "614.1c"})
    void aPermanentEntersWithAsManyCountersAsTheXOfItsSpell() {
        var entering = new Ability.Static(
                new Condition.Always(),
                new Continuous.Replace(
                        EventPattern.enters(self()),
                        new Replacement.EnterWithCounters(new Amount.X(), CHARGE),
                        Uses.ALWAYS));
        var chalice = scenario.hand(
                ALICE,
                card(
                        new PrintedCost.Mana(new ManaCost(List.of(ManaSymbol.Special.X, ManaSymbol.Special.X))),
                        new TypeLine(Set.of(), Set.of(CardType.ARTIFACT), Set.of()),
                        new Stats.None(),
                        entering));
        for (var i = 0; i < 4; i++) {
            scenario.permanent(ALICE, basicLand(LandType.FOREST));
        }
        scenario.setNumber(2);

        scenario.resolve(ALICE, chalice);
        var permanent = scenario.battlefield(ALICE).stream()
                .filter(object -> object.characteristics().is(CardType.ARTIFACT))
                .findFirst()
                .orElseThrow();
        assertThat(counters(permanent.id())).isEqualTo(2);
    }

    @Test
    @Rule({"608.2d", "122.1"})
    void aCounterCanOnlyBeRemovedWhereThereIsOne() {
        var put = new Effect.PutCounters(THIS, Amount.of(1), CHARGE);
        var remove = new Effect.RemoveCounters(THIS, Amount.of(1), CHARGE);
        var ability = new Ability.Activated(
                new Cost(List.of()),
                Instructions.of(new Effect.ChooseOne(YOU, List.of(List.of(put), List.of(remove)))),
                List.of());
        var choker = scenario.permanent(ALICE, artifact(ability));
        // The player takes the last option that is offered: removing, when that is possible.
        scenario.answer(Question.OPTION, choice -> List.of(choice.options().getLast()));

        scenario.activate(ALICE, choker, ability);
        scenario.resolveStack();
        assertThat(counters(choker)).isEqualTo(1);

        scenario.activate(ALICE, choker, ability);
        scenario.resolveStack();
        assertThat(counters(choker)).isZero();
    }

    @Test
    @Rule({"400.7", "607.2a", "608.2h"})
    void anAbilityStillFindsTheCardsThatItsSacrificedSourceExiled() {
        var exiling = new Ability.Activated(
                new Cost(List.of()),
                new Instructions.Plain(
                        List.of(new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, type(CardType.CREATURE)))),
                        List.of(new Effect.Move(TARGET, new Destination.Exile()))),
                List.of());
        var returning = new Ability.Activated(
                new Cost(List.of(new CostComponent.Sacrifice(THIS))),
                Instructions.of(new Effect.Move(
                        new Selection.ExiledWith(THIS),
                        new Destination.Battlefield(List.of(new Entering.UnderControlOf(YOU))))),
                List.of());
        var sanctum = scenario.permanent(ALICE, artifact(exiling, returning));
        scenario.permanent(ALICE, creature(2, 2));

        scenario.activate(ALICE, sanctum, exiling);
        scenario.resolveStack();
        assertThat(scenario.battlefield(ALICE)).hasSize(1);

        scenario.activate(ALICE, sanctum, returning);
        scenario.resolveStack();
        assertThat(scenario.isOnBattlefield(sanctum)).isFalse();
        assertThat(scenario.battlefield(ALICE)).hasSize(1);
        assertThat(scenario.battlefield(ALICE).getFirst().characteristics().is(CardType.CREATURE))
                .isTrue();
        assertThat(scenario.size(Zone.EXILE, ALICE)).isZero();
    }

    /** "Whenever a permanent becomes untapped, that permanent's controller mills a card." */
    @Test
    @Rule({"603.2e", "701.26b"})
    void onlyATappedPermanentBecomesUntapped() {
        var controller = new Selection.ControllerOf(new Selection.FromEvent(EventRole.OBJECT));
        scenario.permanent(
                ALICE,
                artifact(new Ability.Triggered(
                        new EventPattern.BecomesUntapped(new ObjectFilter.Any()),
                        new Condition.Always(),
                        Instructions.of(new Effect.Mill(controller, Amount.of(1))))));
        scenario.permanent(Scenario.BOB, creature(2, 2));
        var creatures = new Selection.Every(new Objects(Zone.BATTLEFIELD, type(CardType.CREATURE)));
        var library = scenario.size(Zone.LIBRARY, Scenario.BOB);

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.Untap(creatures))));
        scenario.resolveStack();
        assertThat(scenario.size(Zone.LIBRARY, Scenario.BOB)).isEqualTo(library);

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.Tap(creatures), new Effect.Untap(creatures))));
        scenario.resolveStack();
        assertThat(scenario.size(Zone.LIBRARY, Scenario.BOB)).isEqualTo(library - 1);
    }
}
