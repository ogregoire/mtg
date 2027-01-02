package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.card;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.self;
import static be.imgn.mtg.engine.Models.sorcery;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Coin;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Status;
import be.imgn.mtg.engine.state.Toss;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.SpellPayment;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.effect.TokenName;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnReference;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.select.Discarded;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.CoinSide;
import be.imgn.mtg.oracle.value.Condition;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What the review of the Mirrodin cards settled in the engine. */
class MirrodinReviewTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.OfPlayers YOU = new Selection.You();
    private static final Selection.OfPlayers OPPONENTS = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
    private static final ObjectFilter CREATURE = type(CardType.CREATURE);
    private static final CostComponent ONE = new CostComponent.Mana(new ManaCost(List.of(new ManaSymbol.Generic(1))));
    private static final Selection.OfObjects YOUR_HAND =
            new Selection.Every(new Objects(new PlayerZone.Hand(YOU), new ObjectFilter.Any()));

    private final Scenario scenario = new Scenario();

    private static Nature token() {
        return new Nature.Token(sized(new PrintedNumber.Fixed(1)));
    }

    private static TokenDefinition sized(PrintedNumber size) {
        return new TokenDefinition(
                new TokenName.FromSubtypes(),
                Set.of(),
                new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(CreatureType.SOLDIER)),
                new Stats.Creature(size, size),
                List.of());
    }

    private boolean isTapped(ObjectId object) {
        return scenario.find(object).orElseThrow().object().status().tapped();
    }

    /** "This creature can't attack unless you pay {1}", which a creature can have twice. */
    private static Ability.Static tax() {
        return new Ability.Static(
                new Condition.Always(),
                List.of(new Continuous.CantAttack(
                        self(), new Condition.Unless(new Condition.Pays(YOU, new Cost(List.of(ONE)))))));
    }

    @Test
    @Rule({"508.1h", "508.1i", "508.1j"})
    void twoCostsToAttackAreOnePaymentOfMana() {
        var first = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var second = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.attack(scenario.permanent(ALICE, creature(2, 2, tax(), tax())), BOB);

        scenario.passUntil(TurnPart.COMBAT_DAMAGE);
        scenario.resolveStack();
        assertThat(scenario.asked()).doesNotContain(Question.COST_ORDER);
        assertThat(isTapped(first)).isTrue();
        assertThat(isTapped(second)).isTrue();
        assertThat(scenario.life(BOB)).isEqualTo(18);
    }

    @Test
    @Rule({"118.3", "118.12a"})
    void theManaOfACostThatIsPaidOnResolutionIsOnePayment() {
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.agree(Question.PAY);

        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(new Effect.If(
                                new Condition.Pays(YOU, new Cost(List.of(ONE, ONE))),
                                List.of(new Effect.GainLife(YOU, Amount.of(3))),
                                List.of()))));
        assertThat(scenario.asked()).doesNotContain(Question.COST_ORDER);
        assertThat(scenario.life(ALICE)).isEqualTo(23);
    }

    @Test
    @Rule({"705.1", "734.1"})
    void aReturnToAnEarlierStateTakesBackTheCoinsOfAnEffect() {
        var state = scenario.state();
        state.toss(List.of(new Toss.One(new Coin(ALICE, CoinSide.HEADS, Optional.empty()))));
        var snapshot = state.snapshot();
        state.toss(List.of(new Toss.One(new Coin(ALICE, CoinSide.TAILS, Optional.empty()))));
        assertThat(state.tossedCount()).isEqualTo(2);

        snapshot.restore();
        assertThat(state.tossedCount()).isEqualTo(1);
        assertThat(state.takeTossedAfter(0))
                .containsExactly(new Toss.One(new Coin(ALICE, CoinSide.HEADS, Optional.empty())));
    }

    @Test
    @Rule({"108.2b", "111.7", "701.9a"})
    void aTokenInAHandIsNotACardThatIsDiscarded() {
        var token = scenario.permanent(BOB, token());
        scenario.hand(BOB, basicLand(LandType.FOREST));
        scenario.hand(BOB, basicLand(LandType.ISLAND));
        var offered = new ArrayList<Integer>();
        scenario.answer(Question.DISCARD, choice -> {
            offered.add(choice.options().size());
            return choice.options().subList(0, 1);
        });
        var target = new Selection.Subject(0);
        var spell = instant(new Instructions.Plain(
                List.of(new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, CREATURE))),
                List.of(
                        new Effect.Move(target, new PlayerZone.Hand(new Selection.OwnerOf(target))),
                        new Effect.Discard(OPPONENTS, new Discarded.CardsOfChoice(Amount.of(1))))));

        scenario.resolve(ALICE, scenario.hand(ALICE, spell));
        assertThat(offered).containsExactly(2);
        assertThat(scenario.size(Zone.GRAVEYARD, BOB)).isEqualTo(1);
        assertThat(scenario.size(Zone.HAND, BOB)).isEqualTo(1);
        assertThat(scenario.find(token)).isEmpty();
    }

    @Test
    @Rule({"108.2", "707.10a", "707.12"})
    void aCopyOfACardIsNotACardOfItsZone() {
        scenario.hand(ALICE, basicLand(LandType.FOREST));

        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(
                                new Effect.Copy(YOUR_HAND),
                                new Effect.GainLife(
                                        YOU,
                                        new Amount.Count(
                                                new Objects(new PlayerZone.Hand(YOU), new ObjectFilter.Any()))),
                                new Effect.Discard(YOU, new Discarded.CardsOfChoice(Amount.of(2))))));
        assertThat(scenario.life(ALICE)).isEqualTo(21);
        assertThat(scenario.size(Zone.HAND, ALICE)).isZero();
        // The spell and the one card that was discarded: the copy ceased to exist.
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(2);
    }

    @Test
    @Rule("707.12a")
    void aChoiceForEachOfSeveralCopiesIsNotImplemented() {
        scenario.hand(ALICE, basicLand(LandType.FOREST));
        scenario.hand(ALICE, basicLand(LandType.ISLAND));
        scenario.agree(Question.MAY);
        var card = scenario.hand(
                ALICE,
                instant(
                        new Effect.Copy(YOUR_HAND),
                        new Effect.May(
                                YOU,
                                List.of(new Effect.Cast(
                                        YOU, new Selection.TheCopy(), SpellPayment.WITHOUT_MANA_COST)))));

        assertThatThrownBy(() -> scenario.resolve(ALICE, card)).isInstanceOf(UnsupportedElementException.class);
    }

    @Test
    @Rule("724.1")
    void controlOfAPlayerDuringTheTurnOfAnotherPlayerIsNotImplemented() {
        var card = scenario.hand(
                ALICE, sorcery(new Effect.ControlPlayer(YOU, OPPONENTS, new TurnReference.NextTurnOf(YOU))));

        assertThatThrownBy(() -> scenario.resolve(ALICE, card)).isInstanceOf(UnsupportedElementException.class);
    }

    @Test
    @Rule({"107.3c", "111.3", "608.2d"})
    void whatXIsStandsAfterTheInstructionThatUsesItAlsoInsideAChoice() {
        scenario.hand(ALICE, basicLand(LandType.FOREST));
        scenario.hand(ALICE, basicLand(LandType.ISLAND));
        scenario.hand(ALICE, basicLand(LandType.PLAINS));
        scenario.agree(Question.MAY);
        var hand = new Amount.Count(new Objects(new PlayerZone.Hand(YOU), new ObjectFilter.Any()));

        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(new Effect.May(
                                YOU,
                                List.of(
                                        new Effect.CreateTokens(YOU, Amount.of(1), sized(new PrintedNumber.X())),
                                        new Effect.XIs(hand))))));
        assertThat(scenario.battlefield(ALICE))
                .singleElement()
                .satisfies(
                        created -> assertThat(created.characteristics().power()).hasValue(3));
    }

    /** "Whenever equipped creature blocks or becomes blocked by a creature, destroy both creatures." */
    private static Nature sledge() {
        var equipped = new Selection.Equipped();
        return card(
                Models.FREE,
                new TypeLine(Set.of(), Set.of(CardType.ARTIFACT), Set.of(ArtifactType.EQUIPMENT)),
                new Stats.None(),
                new Ability.Triggered(
                        new EventPattern.AnyOf(List.of(
                                new EventPattern.Block(equipped, CREATURE),
                                new EventPattern.Block(CREATURE, equipped))),
                        new Condition.Always(),
                        Instructions.of(new Effect.Destroy(new Selection.Together(List.of(
                                new Selection.FromEvent(EventRole.OBJECT),
                                new Selection.FromEvent(EventRole.OTHER_CREATURE)))))));
    }

    private void attach(ObjectId attachment, ObjectId to) {
        scenario.state()
                .update(scenario.state()
                        .object(attachment)
                        .orElseThrow()
                        .withStatus(Status.INITIAL.withAttachedTo(Optional.of(to))));
    }

    @Test
    @Rule({"113.7a", "603.2", "608.2h"})
    void bothCreaturesOfABlockAreThoseOfTheEventAfterTheEquipmentMoved() {
        var sledge = scenario.permanent(ALICE, sledge());
        var attacker = scenario.permanent(ALICE, creature(2, 2));
        var newlyEquipped = scenario.permanent(ALICE, creature(1, 1));
        var blocker = scenario.permanent(BOB, creature(6, 4));
        attach(sledge, attacker);
        scenario.attack(attacker, BOB);
        scenario.block(blocker, attacker);

        scenario.passUntil(TurnPart.DECLARE_BLOCKERS);
        assertThat(scenario.state().zone(Zone.STACK)).hasSize(1);
        attach(sledge, newlyEquipped);
        scenario.resolveStack();
        assertThat(scenario.isOnBattlefield(attacker)).isFalse();
        assertThat(scenario.isOnBattlefield(blocker)).isFalse();
        assertThat(scenario.isOnBattlefield(newlyEquipped)).isTrue();
        assertThat(scenario.isOnBattlefield(sledge)).isTrue();
    }

    @Test
    @Rule({"509.3b", "603.2"})
    void theEquippedCreatureOfTheEventIsTheBlockerWhenItBlocks() {
        var sledge = scenario.permanent(BOB, sledge());
        var attacker = scenario.permanent(ALICE, creature(2, 2));
        var blocker = scenario.permanent(BOB, creature(0, 5));
        var newlyEquipped = scenario.permanent(BOB, creature(1, 1));
        attach(sledge, blocker);
        scenario.attack(attacker, BOB);
        scenario.block(blocker, attacker);

        scenario.passUntil(TurnPart.DECLARE_BLOCKERS);
        attach(sledge, newlyEquipped);
        scenario.resolveStack();
        assertThat(scenario.isOnBattlefield(attacker)).isFalse();
        assertThat(scenario.isOnBattlefield(blocker)).isFalse();
        assertThat(scenario.isOnBattlefield(newlyEquipped)).isTrue();
    }
}
