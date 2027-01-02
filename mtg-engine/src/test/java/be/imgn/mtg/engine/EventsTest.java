package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.land;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.self;
import static be.imgn.mtg.engine.Models.sorcery;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.state.GameObject;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Skipped;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.PhaseReference;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.Discarded;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What abilities can wait for, and how effects change the phases of a turn. */
class EventsTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.OfPlayers YOU = new Selection.You();
    private static final Selection.OfPlayers ALL = new Selection.EachPlayer(PlayerGroup.ALL);
    private static final Selection.OfPlayers OPPONENTS = new Selection.EachPlayer(PlayerGroup.OPPONENTS);

    private final Scenario scenario = new Scenario();

    private static Ability when(EventPattern event, Effect... effects) {
        return new Ability.Triggered(event, new Condition.Always(), Instructions.of(effects));
    }

    private static Effect gain(int life) {
        return new Effect.GainLife(YOU, Amount.of(life));
    }

    private static Ability.Activated tap(Effect... effects) {
        return new Ability.Activated(
                new Cost(List.of(new CostComponent.Tap(new Selection.This()))), Instructions.of(effects), List.of());
    }

    private void resolve(PlayerId player, Effect... effects) {
        scenario.resolve(player, scenario.hand(player, instant(effects)));
    }

    @Test
    @Rule({"120.9", "603.2c"})
    void aSourceDealsDamageOnceToEverything() {
        var gainThatMuch = when(
                new EventPattern.DealsDamage(self(), DamageRecipients.Anything.ANYTHING, DamageKind.ANY),
                new Effect.GainLife(YOU, new Amount.EventAmount()));
        var count = when(new EventPattern.LifeGain(YOU), new Effect.LoseLife(OPPONENTS, Amount.of(1)));
        var hit = tap(new Effect.DealDamage(
                new Selection.This(),
                Amount.of(2),
                permanents(type(CardType.CREATURE), new ObjectFilter.Other(new Selection.This()))));
        var source = scenario.permanent(ALICE, creature(2, 2, gainThatMuch, hit));
        scenario.permanent(ALICE, enchantment(count));
        scenario.permanent(BOB, creature(1, 1));
        scenario.permanent(BOB, creature(1, 1));
        scenario.activate(ALICE, source, hit);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(24);
        assertThat(scenario.life(BOB)).isEqualTo(19);
    }

    @Test
    @Rule({"702.15b", "702.15e"})
    void lifelinkIsOneGainForEachSource() {
        scenario.permanent(
                ALICE, enchantment(when(new EventPattern.LifeGain(YOU), new Effect.LoseLife(OPPONENTS, Amount.of(1)))));
        var hit = tap(new Effect.DealDamage(
                new Selection.This(),
                Amount.of(2),
                permanents(type(CardType.CREATURE), new ObjectFilter.Other(new Selection.This()))));
        var source = scenario.permanent(ALICE, creature(2, 2, KeywordAbility.Simple.LIFELINK, hit));
        scenario.permanent(BOB, creature(1, 1));
        scenario.permanent(BOB, creature(1, 1));
        scenario.activate(ALICE, source, hit);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(24);
        assertThat(scenario.life(BOB)).isEqualTo(19);
    }

    @Test
    @Rule({"113.6k", "603.2", "608.1"})
    void onlyADiscardThatAnOpponentCausesTriggers() {
        var card = when(
                new EventPattern.CausedBy(
                        new EventPattern.Discard(YOU, self()), new ObjectFilter.ControlledBy(OPPONENTS)),
                gain(4));
        scenario.hand(ALICE, creature(1, 1, card));
        resolve(ALICE, new Effect.Discard(YOU, new Discarded.CardsOfChoice(Amount.of(1))));
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(20);

        scenario.hand(ALICE, creature(1, 1, card));
        scenario.game().act(ALICE, new PlayerAction.Pass());
        resolve(BOB, new Effect.Discard(OPPONENTS, new Discarded.CardsOfChoice(Amount.of(1))));
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(24);
    }

    @Test
    @Rule({"110.2a", "603.2", "603.10a"})
    void aLandDestroyedByAnOpponentComesBack() {
        var lost = new EventPattern.ZoneChange(type(CardType.LAND), Zone.BATTLEFIELD, new PlayerZone.Graveyard(YOU));
        scenario.permanent(
                ALICE,
                enchantment(when(
                        new EventPattern.CausedBy(lost, new ObjectFilter.ControlledBy(OPPONENTS)),
                        new Effect.Move(new Selection.FromEvent(EventRole.OBJECT), new Destination.Battlefield()))));
        var destroy = new Effect.Destroy(permanents(type(CardType.LAND)));
        scenario.permanent(ALICE, basicLand(LandType.PLAINS));
        scenario.game().act(ALICE, new PlayerAction.Pass());
        resolve(BOB, destroy);
        scenario.resolveStack();
        assertThat(scenario.battlefield(ALICE)).hasSize(2);
        resolve(ALICE, destroy);
        scenario.resolveStack();
        assertThat(scenario.battlefield(ALICE)).hasSize(1);
    }

    @Test
    @Rule({"106.12a", "605.1b", "605.4a"})
    void aTriggeredManaAbilityDoesNotUseTheStack() {
        var tapped = new EventPattern.TappedForMana(new ObjectFilter.OfSubtype(LandType.FOREST), ALL);
        scenario.permanent(
                BOB,
                enchantment(
                        when(
                                tapped,
                                new Effect.AddMana(
                                        new Selection.ControllerOf(new Selection.FromEvent(EventRole.OBJECT)),
                                        new ProducedMana.Symbols(List.of(ManaType.GREEN)))),
                        when(tapped, gain(1))));
        var forest = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        tapForMana(forest);
        assertThat(scenario.state().player(ALICE).mana()).containsExactly(Map.entry(ManaType.GREEN, 2));
        // The other ability adds no mana, so it waits on the stack.
        assertThat(scenario.life(BOB)).isEqualTo(20);
        scenario.resolveStack();
        assertThat(scenario.life(BOB)).isEqualTo(21);
    }

    private void tapForMana(ObjectId permanent) {
        var ability = scenario.find(permanent)
                .orElseThrow()
                .characteristics()
                .abilitiesOf(Ability.Activated.class)
                .findFirst()
                .orElseThrow();
        scenario.activate(ALICE, permanent, ability);
    }

    @Test
    @Rule({"106.5", "106.7"})
    void onlyColorsThatLandsCouldProduceAreAdded() {
        var yourLands = new ObjectFilter.AllOf(List.of(type(CardType.LAND), new ObjectFilter.ControlledBy(YOU)));
        var compass = tap(new Effect.AddMana(YOU, new ProducedMana.AnyColorProducibleBy(Amount.of(1), yourLands)));
        var first = scenario.permanent(ALICE, artifact(compass));
        scenario.permanent(BOB, basicLand(LandType.SWAMP));
        scenario.permanent(ALICE, land(Set.of(), Set.of(), compass));
        tapForMana(first);
        assertThat(scenario.state().player(ALICE).mana()).isEmpty();

        var second = scenario.permanent(ALICE, artifact(compass));
        scenario.permanent(ALICE, basicLand(LandType.ISLAND));
        tapForMana(second);
        assertThat(scenario.state().player(ALICE).mana()).containsExactly(Map.entry(ManaType.BLUE, 1));
    }

    @Test
    @Rule({"500.8", "505.1a", "608.2i"})
    void anotherCombatPhaseFollowsTheMainPhase() {
        var attacker = scenario.permanent(ALICE, creature(3, 3));
        var resting = scenario.permanent(ALICE, creature(1, 1));
        scenario.attack(attacker, BOB);
        scenario.passUntil(TurnPart.POSTCOMBAT_MAIN);
        scenario.state().update(tapped(resting));
        var attacked = new ObjectFilter.Did(new EventPattern.Attack(new ObjectFilter.Any()), Period.THIS_TURN);
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        sorcery(
                                new Effect.Untap(permanents(attacked)),
                                new Effect.AddPhases(
                                        PhaseReference.THIS_MAIN_PHASE,
                                        List.of(Phase.COMBAT, Phase.POSTCOMBAT_MAIN)))));
        assertThat(scenario.find(attacker).orElseThrow().object().status().tapped())
                .isFalse();
        assertThat(scenario.find(resting).orElseThrow().object().status().tapped())
                .isTrue();
        scenario.passUntil(TurnPart.DECLARE_ATTACKERS);
        scenario.passUntil(TurnPart.POSTCOMBAT_MAIN);
        assertThat(scenario.life(BOB)).isEqualTo(14);
        assertThat(scenario.state().turn().number()).isEqualTo(3);
        scenario.passUntil(TurnPart.END);
        assertThat(scenario.state().turn().number()).isEqualTo(3);
    }

    private GameObject tapped(ObjectId id) {
        var object = scenario.state().object(id).orElseThrow();
        return object.withStatus(object.status().withTapped(true));
    }

    @Test
    @Rule({"500.11", "614.10a"})
    void aPlayerSkipsOneCombatPhaseForEachEffect() {
        var skip = new Effect.Skip(OPPONENTS, new Skipped.Next(new TurnPeriod.Phase(Phase.COMBAT)));
        resolve(ALICE, skip, skip);
        assertThat(isSkipped()).isFalse();
        assertThat(isSkipped()).isTrue();
        assertThat(isSkipped()).isFalse();
        assertThat(isSkipped()).isTrue();
        assertThat(isSkipped()).isFalse();
        assertThat(isSkipped()).isFalse();
    }

    /** Goes to the next turn and returns whether the current one had no combat phase. */
    private boolean isSkipped() {
        var number = scenario.state().turn().number();
        var combat = false;
        while (scenario.state().turn().number() == number) {
            combat |= scenario.state().turn().part().phase() == Phase.COMBAT;
            scenario.passAll();
        }
        return !combat;
    }
}
