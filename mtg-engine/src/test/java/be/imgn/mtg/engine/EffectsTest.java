package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.legend;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Choice;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PastEvent;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Damage;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.LibraryOrder;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.effect.TokenName;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.select.Discarded;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Sacrificable;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Rounding;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EffectsTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.OfPlayers EVERYONE = new Selection.EachPlayer(PlayerGroup.ALL);
    private static final Selection.OfObjects CREATURES = permanents(type(CardType.CREATURE));

    private final Scenario scenario = new Scenario();

    private void resolve(Effect... effects) {
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(effects)));
    }

    @Test
    @Rule({"701.9a", "701.21a", "121.2"})
    void playersDiscardSacrificeAndDraw() {
        scenario.permanent(ALICE, creature(1, 1));
        var kept = scenario.permanent(BOB, creature(1, 1));
        var sacrificed = scenario.permanent(BOB, creature(2, 2));
        scenario.hand(BOB, basicLand(LandType.ISLAND));
        scenario.answer(
                Question.SACRIFICE, _ -> List.of(scenario.find(sacrificed).orElseThrow()));
        resolve(
                new Effect.Sacrifice(
                        EVERYONE, new Sacrificable.PermanentsOfChoice(Amount.of(1), type(CardType.CREATURE))),
                new Effect.Discard(EVERYONE, new Discarded.CardsAtRandom(Amount.of(2))),
                new Effect.Draw(EVERYONE, Amount.of(3)));

        assertThat(scenario.battlefield(ALICE)).isEmpty();
        assertThat(scenario.battlefield(BOB)).extracting(ObjectView::id).containsExactly(kept);
        assertThat(scenario.size(Zone.HAND, BOB)).isEqualTo(3);
        assertThat(scenario.size(Zone.GRAVEYARD, BOB)).isEqualTo(2);
    }

    @Test
    @Rule({"111.2", "111.8", "704.5d"})
    void tokensCeaseToExistOutsideTheBattlefield() {
        var token = new TokenDefinition(
                new TokenName.FromSubtypes(),
                Set.of(Color.GREEN),
                new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(CreatureType.BEAR)),
                new Stats.Creature(new PrintedNumber.Fixed(2), new PrintedNumber.Fixed(2)),
                List.of());
        resolve(new Effect.CreateTokens(EVERYONE, Amount.of(2), token));
        assertThat(scenario.battlefield(ALICE)).hasSize(2);
        assertThat(scenario.battlefield(BOB)).hasSize(2);

        resolve(new Effect.Move(CREATURES, new PlayerZone.Hand(new Selection.OwnerOf(new Selection.Each.It()))));
        assertThat(scenario.battlefield(BOB)).isEmpty();
        assertThat(scenario.size(Zone.HAND, BOB)).isZero();
    }

    @Test
    @Rule("400.3")
    void aCardGoesToItsOwnersZoneWhicheverPlayerTheEffectNames() {
        scenario.permanent(BOB, creature(2, 2));
        resolve(new Effect.Move(CREATURES, new PlayerZone.Hand(new Selection.You())));
        assertThat(scenario.size(Zone.HAND, ALICE)).isZero();
        assertThat(scenario.size(Zone.HAND, BOB)).isEqualTo(1);
    }

    @Test
    @Rule({"122.1a", "704.5f", "704.5q"})
    void oppositeCountersCancelAndZeroToughnessKills() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        resolve(new Effect.PutCounters(CREATURES, Amount.of(2), new CounterKind.PowerToughness(1, 1)));
        resolve(new Effect.PutCounters(CREATURES, Amount.of(1), new CounterKind.PowerToughness(-1, -1)));
        assertThat(scenario.find(bear).orElseThrow().characteristics().power()).hasValue(3);
        assertThat(scenario.state().object(bear).orElseThrow().counters()).hasSize(1);

        resolve(new Effect.PutCounters(CREATURES, Amount.of(3), new CounterKind.PowerToughness(-1, -1)));
        assertThat(scenario.isOnBattlefield(bear)).isFalse();
    }

    @Test
    @Rule("704.5j")
    void aPlayerKeepsOneLegend() {
        scenario.permanent(ALICE, legend(1, 1));
        scenario.permanent(BOB, legend(3, 3));
        scenario.resolve(ALICE, scenario.hand(ALICE, legend(2, 2)));

        assertThat(scenario.battlefield(ALICE)).hasSize(1);
        assertThat(scenario.battlefield(BOB)).hasSize(1);
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(1);
    }

    @Test
    @Rule({"611.2a", "611.2c", "514.2", "302.6"})
    void aStolenCreatureReturnsAtTheEndOfTurn() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        resolve(new Effect.Apply(
                new Continuous.Modify(CREATURES, List.of(new Modification.ChangeController(new Selection.You()))),
                Duration.Fixed.UNTIL_END_OF_TURN));
        assertThat(scenario.battlefield(ALICE)).extracting(ObjectView::id).containsExactly(bear);
        assertThat(scenario.state().isSteady(bear)).isFalse();
        var later = scenario.permanent(BOB, creature(1, 1));
        assertThat(scenario.battlefield(BOB)).extracting(ObjectView::id).containsExactly(later);

        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.battlefield(BOB)).hasSize(2);
    }

    @Test
    @Rule("611.2b")
    void anEffectEndsWithItsCondition() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        var island = scenario.permanent(ALICE, basicLand(LandType.ISLAND));
        var hasLand = new Condition.Compare(
                new Amount.Count(new Objects(Zone.BATTLEFIELD, type(CardType.LAND))),
                Comparison.AT_LEAST,
                Amount.of(1));
        resolve(new Effect.Apply(
                new Continuous.Modify(CREATURES, List.of(new Modification.ChangeController(new Selection.You()))),
                new Duration.AsLongAs(hasLand)));
        assertThat(scenario.battlefield(ALICE)).hasSize(2);

        resolve(new Effect.Destroy(permanents(type(CardType.LAND))));
        assertThat(scenario.isOnBattlefield(island)).isFalse();
        assertThat(scenario.battlefield(BOB)).extracting(ObjectView::id).containsExactly(bear);
        assertThat(scenario.state().effects()).isEmpty();
    }

    @Test
    @Rule({"608.2c", "608.2d"})
    void choicesAndConditionsDecideWhatHappens() {
        var gain = List.<Effect>of(new Effect.GainLife(new Selection.You(), Amount.of(1)));
        resolve(new Effect.May(new Selection.You(), gain));
        assertThat(scenario.life(ALICE)).isEqualTo(20);
        scenario.agree(Question.MAY);
        resolve(new Effect.May(new Selection.You(), gain));
        assertThat(scenario.life(ALICE)).isEqualTo(21);

        resolve(new Effect.If(
                new Condition.Unless(new Condition.Always()),
                gain,
                List.of(new Effect.LoseLife(new Selection.You(), Amount.of(5)))));
        assertThat(scenario.life(ALICE)).isEqualTo(16);
    }

    @Test
    @Rule("401.4")
    void nobodyArrangesCardsThatGoToALibraryInARandomOrder() {
        var first = scenario.permanent(BOB, creature(1, 1));
        var second = scenario.permanent(BOB, creature(2, 2));
        scenario.answer(Question.OBJECT_ORDER, choice -> {
            throw new AssertionError("nobody chooses a random order");
        });
        var library = scenario.size(Zone.LIBRARY, BOB);
        resolve(new Effect.Move(
                CREATURES,
                new Destination.OnBottom(
                        new PlayerZone.Library(new Selection.OwnerOf(new Selection.Each.It())), LibraryOrder.RANDOM)));

        assertThat(List.of(first, second)).noneMatch(scenario::isOnBattlefield);
        assertThat(scenario.size(Zone.LIBRARY, BOB)).isEqualTo(library + 2);
    }

    @Test
    @Rule({"401.4", "400.3"})
    void theOwnerArrangesCardsOnTopOfTheLibrary() {
        var first = scenario.permanent(BOB, creature(1, 1));
        var second = scenario.permanent(BOB, creature(2, 2));
        scenario.answer(Question.OBJECT_ORDER, choice -> choice.options().reversed());
        resolve(new Effect.Move(
                CREATURES,
                new Destination.OnTop(new PlayerZone.Library(new Selection.OwnerOf(new Selection.Each.It())))));

        assertThat(List.of(first, second)).noneMatch(scenario::isOnBattlefield);
        var powers = scenario.state().zone(Zone.LIBRARY, BOB).stream()
                .limit(2)
                .map(id -> scenario.find(id)
                        .orElseThrow()
                        .characteristics()
                        .power()
                        .orElseThrow());
        assertThat(powers).containsExactly(2, 1);
    }

    @Test
    @Rule({"608.2i", "608.2h"})
    void anEffectLooksBackAtTheTurn() {
        resolve(new Effect.GainLife(new Selection.You(), Amount.of(2)));
        resolve(new Effect.GainLife(new Selection.You(), Amount.of(2)));
        resolve(new Effect.LoseLife(
                new Selection.EachPlayer(PlayerGroup.OPPONENTS),
                new Amount.Occurrences(new EventPattern.LifeGain(new Selection.You()), Period.THIS_TURN)));
        assertThat(scenario.life(BOB)).isEqualTo(18);
    }

    @Test
    @Rule({"701.17a", "701.17b"})
    void playersMillAsManyCardsAsTheyHave() {
        var library = scenario.size(Zone.LIBRARY, BOB);
        resolve(new Effect.Mill(new Selection.EachPlayer(PlayerGroup.OPPONENTS), Amount.of(2)));
        assertThat(scenario.size(Zone.GRAVEYARD, BOB)).isEqualTo(2);
        assertThat(scenario.size(Zone.LIBRARY, BOB)).isEqualTo(library - 2);

        resolve(new Effect.Mill(new Selection.EachPlayer(PlayerGroup.OPPONENTS), Amount.of(100)));
        assertThat(scenario.size(Zone.LIBRARY, BOB)).isZero();
        assertThat(scenario.game().outcome()).isEmpty();
    }

    @Test
    @Rule("120.1")
    void damageToSeveralGroupsIsDealtAtOnce() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        resolve(new Effect.DealDamage(
                new Selection.This(),
                new Damage.AllOf(List.of(
                        new Damage.To(Amount.of(2), permanents(type(CardType.CREATURE))),
                        new Damage.To(Amount.of(3), new Selection.You())))));
        assertThat(scenario.isOnBattlefield(bear)).isFalse();
        assertThat(scenario.life(ALICE)).isEqualTo(17);
    }

    @Test
    @Rule({"701.23a", "701.23b", "701.24a"})
    void aSearchForAKindOfCardMayFail() {
        var bear = scenario.put(Zone.LIBRARY, BOB, creature(2, 2));
        var search = new Effect.Search(
                new Selection.You(),
                new PlayerZone.Library(new Selection.EachPlayer(PlayerGroup.OPPONENTS)),
                Amount.of(1),
                type(CardType.CREATURE));
        var enter = new Effect.Move(new Selection.Found(), new Destination.Battlefield());
        var shuffle = new Effect.Shuffle(new Selection.EachPlayer(PlayerGroup.OPPONENTS));
        scenario.answer(Question.SEARCH, _ -> List.of());
        resolve(search, enter, shuffle);
        assertThat(scenario.battlefield(ALICE)).isEmpty();

        scenario.answer(Question.SEARCH, Choice::options);
        resolve(search, enter, shuffle);
        assertThat(scenario.battlefield(ALICE)).hasSize(1);
        assertThat(scenario.find(bear)).isEmpty();
    }

    @Test
    @Rule({"701.20a", "701.23d", "701.23e"})
    void aSearchForAnyCardFindsOne() {
        var hand = scenario.size(Zone.HAND, ALICE);
        scenario.answer(Question.SEARCH, choice -> {
            assertThat(choice.minimum()).isEqualTo(1);
            return List.of(choice.options().getFirst());
        });
        resolve(
                new Effect.Search(
                        new Selection.You(),
                        new PlayerZone.Library(new Selection.You()),
                        Amount.of(1),
                        new ObjectFilter.Any()),
                new Effect.Reveal(new Selection.You(), new Selection.Found()),
                new Effect.Move(
                        new Selection.Found(), new PlayerZone.Hand(new Selection.OwnerOf(new Selection.Each.It()))));
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(hand + 1);
        assertThat(scenario.state().history())
                .extracting(PastEvent::event)
                .hasAtLeastOneElementOfType(GameEvent.Reveal.class);
    }

    @Test
    @Rule({"608.2d", "701.26a"})
    void aPlayerCannotChooseToTapWhatIsTapped() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        var either = new Effect.ChooseOne(
                new Selection.You(), List.of(List.of(new Effect.Tap(CREATURES)), List.of(new Effect.Untap(CREATURES))));
        resolve(either);
        assertThat(scenario.find(bear).orElseThrow().object().status().tapped()).isTrue();
        resolve(either);
        assertThat(scenario.find(bear).orElseThrow().object().status().tapped()).isFalse();
        assertThat(scenario.asked()).doesNotContain(Question.OPTION);
    }

    @Test
    @Rule("701.9a")
    void discardingTriggers() {
        scenario.permanent(
                ALICE,
                enchantment(new Ability.Triggered(
                        new EventPattern.Discard(
                                new Selection.EachPlayer(PlayerGroup.OPPONENTS), new ObjectFilter.Any()),
                        new Condition.Always(),
                        Instructions.of(new Effect.DealDamage(
                                new Selection.This(),
                                Amount.of(2),
                                new Selection.OwnerOf(new Selection.FromEvent(EventRole.OBJECT)))))));
        scenario.hand(ALICE, basicLand(LandType.ISLAND));
        scenario.hand(BOB, basicLand(LandType.ISLAND));
        resolve(new Effect.Discard(EVERYONE, new Discarded.CardsOfChoice(Amount.of(1))));
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(scenario.life(BOB)).isEqualTo(18);
    }

    @Test
    @Rule({"107.1a", "119.1"})
    void halfOfALifeTotalIsRounded() {
        var life = new Amount.LifeTotal(new Selection.You());
        resolve(new Effect.LoseLife(new Selection.You(), Amount.of(1)));
        resolve(new Effect.LoseLife(new Selection.You(), new Amount.Half(life, Rounding.UP)));
        assertThat(scenario.life(ALICE)).isEqualTo(9);
        resolve(new Effect.LoseLife(new Selection.You(), new Amount.Half(life, Rounding.DOWN)));
        assertThat(scenario.life(ALICE)).isEqualTo(5);
    }

    @Test
    @Rule("608.2c")
    void aSubjectIsTheSameObjectsFromItsFirstUse() {
        scenario.permanent(ALICE, creature(1, 1));
        var they = new Selection.Subject(0);
        var bear = new Effect.CreateTokens(
                new Selection.You(),
                Amount.of(1),
                new TokenDefinition(
                        new TokenName.FromSubtypes(),
                        Set.of(),
                        new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(CreatureType.BEAR)),
                        new Stats.Creature(new PrintedNumber.Fixed(2), new PrintedNumber.Fixed(2)),
                        List.of()));
        var spell = instant(new Instructions.Plain(
                List.of(CREATURES), List.of(new Effect.Tap(they), bear, new Effect.Destroy(they))));

        scenario.resolve(ALICE, scenario.hand(ALICE, spell));

        assertThat(scenario.battlefield(ALICE))
                .singleElement()
                .satisfies(token -> assertThat(token.object().status().tapped()).isFalse());
    }

    @Test
    @Rule({"603.2", "603.7a", "603.7c"})
    void aDelayedAbilityRemembersTheEarlierEvent() {
        var died = new Selection.FromEvent(EventRole.OBJECT);
        var bury = new Effect.Move(new Selection.Subject(0), new Destination.Exile());
        scenario.permanent(
                ALICE,
                enchantment(new Ability.Triggered(
                        new EventPattern.AnyOf(List.of(
                                new EventPattern.Destruction(type(CardType.LAND)),
                                EventPattern.enters(type(CardType.CREATURE)))),
                        new Condition.Always(),
                        new Instructions.Plain(
                                List.of(died),
                                List.of(new Effect.Delay(
                                        new Ability.Triggered(
                                                new EventPattern.TurnPartBegins(TurnPart.END, EVERYONE),
                                                new Condition.Always(),
                                                Instructions.of(bury)),
                                        new Duration.None()))))));
        var other = scenario.permanent(BOB, creature(1, 1));
        resolve(new Effect.CreateTokens(
                new Selection.You(),
                Amount.of(1),
                new TokenDefinition(
                        new TokenName.FromSubtypes(),
                        Set.of(),
                        new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(CreatureType.BEAR)),
                        new Stats.Creature(new PrintedNumber.Fixed(2), new PrintedNumber.Fixed(2)),
                        List.of())));
        scenario.resolveStack();
        assertThat(scenario.battlefield(ALICE)).hasSize(2);

        scenario.passUntil(TurnPart.END);
        scenario.resolveStack();
        assertThat(scenario.battlefield(ALICE)).hasSize(1);
        assertThat(scenario.isOnBattlefield(other)).isTrue();
    }
}
