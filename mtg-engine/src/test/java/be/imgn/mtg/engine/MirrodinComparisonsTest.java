package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.aura;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.card;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Status;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Entering;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Prevented;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.event.TurnPart;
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
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Extreme;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What is compared with everything else, what is remembered of earlier in the turn, and who is chosen by it. */
class MirrodinComparisonsTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final PlayerId CAROL = Scenario.CAROL;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.Subject TARGET = new Selection.Subject(0);
    private static final ObjectFilter CREATURE = type(CardType.CREATURE);
    private static final Target A_CREATURE = new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, CREATURE));
    private static final Selection.OfObjects THAT = new Selection.FromEvent(EventRole.OBJECT);

    private final Scenario scenario = new Scenario();

    private static Nature costing(int generic, CardType type, WrittenAbility... abilities) {
        return card(
                new PrintedCost.Mana(new ManaCost(List.of(new ManaSymbol.Generic(generic)))),
                new TypeLine(Set.of(), Set.of(type), Set.of()),
                type == CardType.CREATURE
                        ? new Stats.Creature(new PrintedNumber.Fixed(generic), new PrintedNumber.Fixed(generic))
                        : new Stats.None(),
                abilities);
    }

    private static Ability.Activated free(Instructions instructions) {
        return new Ability.Activated(new Cost(List.of()), instructions, List.of());
    }

    private void attach(ObjectId attachment, ObjectId to) {
        scenario.state()
                .update(scenario.state()
                        .object(attachment)
                        .orElseThrow()
                        .withStatus(Status.INITIAL.withAttachedTo(Optional.of(to))));
    }

    private PlayerId controller(ObjectId permanent) {
        return scenario.find(permanent).orElseThrow().controller();
    }

    /** "Destroy target nonland permanent with the lowest mana value." */
    private static Nature culling() {
        var lowest = new ObjectFilter.WithExtreme(
                Extreme.LOWEST, Stat.MANA_VALUE, new ObjectFilter.Not(type(CardType.LAND)));
        return instant(new Instructions.Plain(
                List.of(new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, lowest))),
                List.of(new Effect.Destroy(TARGET))));
    }

    @Test
    @Rule({"109.2", "115.1", "202.3"})
    void onlyThePermanentsThatAreTiedForTheLowestManaValueCanBeTargets() {
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var one = scenario.permanent(ALICE, costing(1, CardType.ARTIFACT));
        var other = scenario.permanent(BOB, costing(1, CardType.CREATURE));
        var three = scenario.permanent(BOB, costing(3, CardType.ARTIFACT));
        scenario.answer(Question.TARGETS, choice -> {
            assertThat(List.<Object>copyOf(choice.options())).containsExactlyInAnyOrder(one, other);
            return List.of(other);
        });

        scenario.resolve(ALICE, scenario.hand(ALICE, culling()));
        assertThat(scenario.isOnBattlefield(other)).isFalse();
        assertThat(scenario.isOnBattlefield(one)).isTrue();
        assertThat(scenario.isOnBattlefield(three)).isTrue();
    }

    @Test
    @Rule({"202.3", "608.2b"})
    void aTargetThatNoLongerHasTheLowestManaValueIsNotDestroyed() {
        var three = scenario.permanent(BOB, costing(3, CardType.ARTIFACT));
        scenario.cast(ALICE, scenario.hand(ALICE, culling()));
        // A cheaper permanent arrives before the spell resolves.
        scenario.permanent(BOB, costing(1, CardType.ARTIFACT));

        scenario.resolveStack();
        assertThat(scenario.isOnBattlefield(three)).isTrue();
    }

    @Test
    @Rule({"109.2", "208.1"})
    void theGreatestPowerIsComparedAmongTheCreaturesOnly() {
        var small = scenario.permanent(ALICE, creature(1, 1));
        var big = scenario.permanent(BOB, creature(4, 4));
        var tied = scenario.permanent(ALICE, creature(4, 1));
        var artifact = scenario.permanent(ALICE, costing(7, CardType.ARTIFACT));
        var greatest = new ObjectFilter.WithExtreme(Extreme.GREATEST, Stat.POWER, CREATURE);

        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(new Effect.Destroy(new Selection.Every(new Objects(Zone.BATTLEFIELD, greatest))))));
        assertThat(scenario.isOnBattlefield(big)).isFalse();
        assertThat(scenario.isOnBattlefield(tied)).isFalse();
        assertThat(scenario.isOnBattlefield(small)).isTrue();
        assertThat(scenario.isOnBattlefield(artifact)).isTrue();
    }

    /** "Destroy target artifact if its mana value is equal to the amount of unspent mana you have." */
    private static Ability.Activated sunseeking() {
        return free(new Instructions.Plain(
                List.of(new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, type(CardType.ARTIFACT)))),
                List.of(new Effect.If(
                        new Condition.Compare(
                                new Amount.StatOf(Stat.MANA_VALUE, TARGET),
                                Comparison.EQUAL,
                                new Amount.UnspentMana(YOU)),
                        List.of(new Effect.Destroy(TARGET)),
                        List.of()))));
    }

    private void addTwoGreen() {
        var mana = new ProducedMana.Symbols(List.of(ManaType.GREEN, ManaType.GREEN));
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.AddMana(YOU, mana))));
    }

    @Test
    @Rule({"106.4", "608.2h"})
    void unspentManaIsCountedAsTheAbilityResolves() {
        var ability = sunseeking();
        var glissa = scenario.permanent(ALICE, creature(3, 2, ability));
        var two = scenario.permanent(BOB, costing(2, CardType.ARTIFACT));
        var three = scenario.permanent(BOB, costing(3, CardType.ARTIFACT));
        addTwoGreen();

        scenario.answer(Question.TARGETS, three);
        scenario.activate(ALICE, glissa, ability);
        scenario.resolveStack();
        assertThat(scenario.isOnBattlefield(three)).isTrue();

        scenario.answer(Question.TARGETS, two);
        scenario.activate(ALICE, glissa, ability);
        scenario.resolveStack();
        assertThat(scenario.isOnBattlefield(two)).isFalse();
    }

    @Test
    @Rule("106.4")
    void withoutUnspentManaOnlyAnArtifactWithManaValueZeroIsDestroyed() {
        var ability = sunseeking();
        var glissa = scenario.permanent(ALICE, creature(3, 2, ability));
        var zero = scenario.permanent(BOB, artifact());

        scenario.answer(Question.TARGETS, zero);
        scenario.activate(ALICE, glissa, ability);
        scenario.resolveStack();
        assertThat(scenario.isOnBattlefield(zero)).isFalse();
    }

    /** "Draw a card if you had no cards in hand at the beginning of this turn. If you had a card in hand, ..." */
    private static Ability.Triggered crown() {
        var aCard = new Condition.Exists(new Objects(new PlayerZone.Hand(YOU), new ObjectFilter.Any()));
        return new Ability.Triggered(
                new EventPattern.StepBegins(TurnPart.UPKEEP, YOU),
                new Condition.Always(),
                Instructions.of(
                        new Effect.If(
                                new Condition.AtBeginningOfTurn(new Condition.Unless(aCard)),
                                List.of(new Effect.Draw(YOU, Amount.of(1))),
                                List.of()),
                        new Effect.If(
                                new Condition.AtBeginningOfTurn(aCard),
                                List.of(new Effect.DealDamage(THIS, Amount.of(1), YOU)),
                                List.of())));
    }

    private void toNextUpkeepOfAlice() {
        scenario.passUntil(TurnPart.UPKEEP);
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(ALICE);
    }

    @Test
    @Rule({"500.1", "608.2i"})
    void aPlayerWhoBeganTheTurnWithoutCardsInHandDraws() {
        scenario.permanent(ALICE, artifact(crown()));
        toNextUpkeepOfAlice();
        // A card that arrives after the turn began changes nothing.
        scenario.hand(ALICE, basicLand(LandType.FOREST));

        scenario.resolveStack();
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(2);
        assertThat(scenario.life(ALICE)).isEqualTo(20);
    }

    @Test
    @Rule({"500.1", "608.2i"})
    void aPlayerWhoBeganTheTurnWithACardInHandIsDealtDamage() {
        scenario.permanent(ALICE, artifact(crown()));
        scenario.hand(ALICE, creature(2, 2));
        toNextUpkeepOfAlice();

        scenario.resolveStack();
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(1);
        assertThat(scenario.life(ALICE)).isEqualTo(19);
    }

    private static Nature equipment(WrittenAbility... abilities) {
        return card(
                Models.FREE,
                new TypeLine(Set.of(), Set.of(CardType.ARTIFACT), Set.of(ArtifactType.EQUIPMENT)),
                new Stats.None(),
                abilities);
    }

    /**
     * "Whenever a creature dealt damage by equipped creature this turn dies, return that card to the battlefield under
     * your control. Attach this Equipment to that creature."
     */
    private static Nature scythe() {
        var dealt = new ObjectFilter.AllOf(
                List.of(CREATURE, new ObjectFilter.DealtDamageBy(new Selection.Equipped(), Period.THIS_TURN)));
        return equipment(new Ability.Triggered(
                EventPattern.dies(dealt),
                new Condition.Always(),
                Instructions.of(
                        new Effect.Move(THAT, new Destination.Battlefield(List.of(new Entering.UnderControlOf(YOU)))),
                        new Effect.Attach(THIS, THAT))));
    }

    /** "This creature deals 1 damage to target creature." */
    private static Ability.Activated pinging() {
        return free(new Instructions.Plain(
                List.of(A_CREATURE), List.of(new Effect.DealDamage(THIS, Amount.of(1), TARGET))));
    }

    @Test
    @Rule({"120.1", "400.7", "608.2i", "701.3a"})
    void aCreatureThatTheEquippedCreatureDealtDamageToReturnsWhenItDies() {
        var ping = pinging();
        var pinger = scenario.permanent(ALICE, creature(1, 3, ping));
        var scythe = scenario.permanent(ALICE, scythe());
        attach(scythe, pinger);
        var victim = scenario.permanent(BOB, creature(1, 1));
        var bystander = scenario.permanent(BOB, creature(2, 2));

        scenario.answer(Question.TARGETS, victim);
        scenario.activate(ALICE, pinger, ping);
        scenario.resolveStack();

        assertThat(scenario.size(Zone.GRAVEYARD, BOB)).isZero();
        assertThat(scenario.isOnBattlefield(bystander)).isTrue();
        var returned = scenario.battlefield(ALICE).stream()
                .filter(object ->
                        !object.id().equals(pinger) && object.characteristics().is(CardType.CREATURE))
                .findFirst()
                .orElseThrow();
        assertThat(scenario.find(scythe).orElseThrow().object().status().attachedTo())
                .contains((Subject) returned.id());
    }

    @Test
    @Rule({"120.1", "608.2i"})
    void aCreatureThatAnotherSourceDealtDamageToDoesNotReturn() {
        var ping = pinging();
        var pinger = scenario.permanent(ALICE, creature(1, 3, ping));
        var other = scenario.permanent(ALICE, creature(2, 2));
        attach(scenario.permanent(ALICE, scythe()), other);
        var victim = scenario.permanent(BOB, creature(1, 1));

        scenario.answer(Question.TARGETS, victim);
        scenario.activate(ALICE, pinger, ping);
        scenario.resolveStack();
        assertThat(scenario.size(Zone.GRAVEYARD, BOB)).isEqualTo(1);
    }

    /**
     * "Whenever enchanted creature becomes the target of a spell or ability, that spell or ability's controller ..."
     */
    private static Nature loyalty() {
        var controller = new Selection.ControllerOf(new Selection.FromEvent(EventRole.SPELL_OR_ABILITY));
        return aura(
                CREATURE,
                new Ability.Triggered(
                        new EventPattern.BecomesTarget(new Selection.Enchanted()),
                        new Condition.Always(),
                        Instructions.of(new Effect.Apply(
                                new Continuous.Modify(THAT, List.of(new Modification.ChangeController(controller))),
                                Duration.Fixed.INDEFINITE))));
    }

    @Test
    @Rule({"115.1", "603.2", "611.2a"})
    void theControllerOfTheSpellThatTargetsTheCreatureGainsControlOfIt() {
        var bear = scenario.permanent(ALICE, creature(2, 2));
        attach(scenario.permanent(ALICE, loyalty()), bear);
        var tap = instant(new Instructions.Plain(List.of(A_CREATURE), List.of(new Effect.Tap(TARGET))));

        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.answer(Question.TARGETS, bear);
        scenario.resolve(BOB, scenario.hand(BOB, tap));
        assertThat(controller(bear)).isEqualTo(BOB);
    }

    @Test
    @Rule({"115.1", "603.2"})
    void theControllerOfTheAbilityThatTargetsTheCreatureGainsControlOfIt() {
        var ping = pinging();
        var bear = scenario.permanent(ALICE, creature(2, 2));
        attach(scenario.permanent(ALICE, loyalty()), bear);
        var pinger = scenario.permanent(BOB, creature(1, 1, ping));

        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.answer(Question.TARGETS, bear);
        scenario.activate(BOB, pinger, ping);
        scenario.resolveStack();
        assertThat(controller(bear)).isEqualTo(BOB);
        assertThat(scenario.isOnBattlefield(bear)).isTrue();
    }

    /** "The next time target creature would deal damage this turn, prevent that damage. You gain life equal to ..." */
    private static Nature aweStrike() {
        var damage = new EventPattern.DealsDamage(TARGET, DamageRecipients.Anything.ANYTHING, DamageKind.ANY);
        var gain = new Effect.GainLife(YOU, new Amount.PreventedDamage());
        return instant(new Instructions.Plain(
                List.of(A_CREATURE),
                List.of(new Effect.Apply(
                        new Continuous.Prevent(damage, new Prevented.All(), Uses.ONCE, List.of(gain)),
                        Duration.Fixed.UNTIL_END_OF_TURN))));
    }

    @Test
    @Rule({"615.5", "615.8"})
    void allTheDamageThatTheCreatureWouldDealAtThatTimeIsPreventedAndGainedAsLife() {
        var attacker = scenario.permanent(ALICE, creature(5, 5));
        var first = scenario.permanent(BOB, creature(2, 2));
        var second = scenario.permanent(BOB, creature(2, 2));
        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.answer(Question.TARGETS, attacker);
        scenario.resolve(BOB, scenario.hand(BOB, aweStrike()));

        scenario.attack(attacker, BOB);
        scenario.block(first, attacker);
        scenario.block(second, attacker);
        scenario.assign(attacker, Map.of(first, 2, second, 3));
        scenario.passUntil(TurnPart.END_OF_COMBAT);

        assertThat(scenario.isOnBattlefield(first)).isTrue();
        assertThat(scenario.isOnBattlefield(second)).isTrue();
        assertThat(scenario.life(BOB)).isEqualTo(25);
        assertThat(scenario.state().history().stream().filter(past -> past.event() instanceof GameEvent.LifeGain))
                .hasSize(1);
    }

    @Test
    @Rule("615.8")
    void theDamageThatTheCreatureDealsLaterIsNotPrevented() {
        var ping = pinging();
        var pinger = scenario.permanent(ALICE, creature(1, 1, ping));
        var victim = scenario.permanent(BOB, creature(1, 1));
        var other = scenario.permanent(BOB, creature(1, 1));
        scenario.answer(Question.TARGETS, pinger);
        scenario.resolve(ALICE, scenario.hand(ALICE, aweStrike()));

        scenario.answer(Question.TARGETS, victim);
        scenario.activate(ALICE, pinger, ping);
        scenario.resolveStack();
        assertThat(scenario.isOnBattlefield(victim)).isTrue();
        assertThat(scenario.life(ALICE)).isEqualTo(21);

        scenario.answer(Question.TARGETS, other);
        scenario.activate(ALICE, pinger, ping);
        scenario.resolveStack();
        assertThat(scenario.isOnBattlefield(other)).isFalse();
        assertThat(scenario.life(ALICE)).isEqualTo(21);
    }

    /** "At the beginning of your upkeep, the player with the lowest life total gains control of this creature." */
    private static Ability.Triggered peacekeeping() {
        return peacekeeping(Extreme.LOWEST);
    }

    private static Ability.Triggered peacekeeping(Extreme extreme) {
        var lowest = new Selection.WithLifeTotal(extreme, YOU);
        return new Ability.Triggered(
                new EventPattern.StepBegins(TurnPart.UPKEEP, YOU),
                new Condition.Always(),
                Instructions.of(new Effect.Apply(
                        new Continuous.Modify(THIS, List.of(new Modification.ChangeController(lowest))),
                        Duration.Fixed.INDEFINITE)));
    }

    @Test
    @Rule({"119.1", "611.2a"})
    void thePlayerWithTheLowestLifeTotalGainsControl() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        var keeper = three.permanent(ALICE, creature(4, 4, peacekeeping()));
        three.state().updatePlayer(CAROL, player -> player.withLife(7));
        three.passUntil(TurnPart.UPKEEP);
        three.passUntil(TurnPart.UPKEEP);
        three.passUntil(TurnPart.UPKEEP);
        assertThat(three.state().turn().activePlayer()).isEqualTo(ALICE);

        three.resolveStack();
        assertThat(three.find(keeper).orElseThrow().controller()).isEqualTo(CAROL);
        assertThat(three.asked()).doesNotContain(Question.PLAYER);
    }

    @Test
    @Rule({"119.1", "611.2a"})
    void thePlayerWithTheGreatestLifeTotalGainsControl() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        var keeper = three.permanent(ALICE, creature(4, 4, peacekeeping(Extreme.GREATEST)));
        three.state().updatePlayer(BOB, player -> player.withLife(27));
        three.passUntil(TurnPart.UPKEEP);
        three.passUntil(TurnPart.UPKEEP);
        three.passUntil(TurnPart.UPKEEP);

        three.resolveStack();
        assertThat(three.find(keeper).orElseThrow().controller()).isEqualTo(BOB);
    }

    @Test
    @Rule({"119.1", "608.2d"})
    void theControllerChoosesAmongThePlayersThatAreTied() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        var keeper = three.permanent(ALICE, creature(4, 4, peacekeeping()));
        three.state().updatePlayer(ALICE, player -> player.withLife(30));
        three.answer(Question.PLAYER, choice -> {
            assertThat(List.<Object>copyOf(choice.options())).containsExactlyInAnyOrder(BOB, CAROL);
            return List.of(CAROL);
        });
        three.passUntil(TurnPart.UPKEEP);
        three.passUntil(TurnPart.UPKEEP);
        three.passUntil(TurnPart.UPKEEP);

        three.resolveStack();
        assertThat(three.find(keeper).orElseThrow().controller()).isEqualTo(CAROL);
    }

    /** "Each noncreature artifact is an artifact creature with power and toughness each equal to its mana value." */
    private static Nature march() {
        var noncreatureArtifacts =
                new ObjectFilter.AllOf(List.of(new ObjectFilter.Not(CREATURE), type(CardType.ARTIFACT)));
        return enchantment(new Ability.Static(
                new Condition.Always(),
                new Continuous.Modify(
                        new Selection.Each(new Objects(Zone.BATTLEFIELD, noncreatureArtifacts)),
                        List.of(
                                new Modification.AddTypes(
                                        new TypeLine(Set.of(), Set.of(CardType.ARTIFACT, CardType.CREATURE), Set.of())),
                                new Modification.SetPowerAndToughness(
                                        new Size.Each(new Amount.StatOf(Stat.MANA_VALUE, new Selection.Each.It())))))));
    }

    @Test
    @Rule({"205.1b", "613.4b", "613.6", "704.5f"})
    void eachNoncreatureArtifactIsACreatureAsLargeAsItsManaValue() {
        var three = scenario.permanent(ALICE, costing(3, CardType.ARTIFACT));
        var five = scenario.permanent(BOB, costing(5, CardType.ARTIFACT));
        var zero = scenario.permanent(BOB, artifact());
        var bear = scenario.permanent(BOB, creature(2, 2));
        scenario.permanent(ALICE, march());
        scenario.game();

        var animated = scenario.find(three).orElseThrow().characteristics();
        assertThat(animated.is(CardType.CREATURE)).isTrue();
        assertThat(animated.is(CardType.ARTIFACT)).isTrue();
        assertThat(animated.power()).hasValue(3);
        assertThat(animated.toughness()).hasValue(3);
        assertThat(scenario.find(five).orElseThrow().characteristics().power()).hasValue(5);
        assertThat(scenario.find(bear).orElseThrow().characteristics().power()).hasValue(2);
        // A 0/0 creature is put into its owner's graveyard the next time state-based actions are checked.
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.GainLife(YOU, Amount.of(1)))));
        assertThat(scenario.isOnBattlefield(zero)).isFalse();
    }

    /**
     * "Search your library for a card and reveal it. Each opponent who cast a spell this turn with the same name ..."
     */
    private static Nature reminder(ObjectFilter cards) {
        var sameName = new ObjectFilter.SharesWith(Characteristic.NAME, new Selection.Found());
        var casters = new Selection.Who(
                new EventPattern.SpellCast(sameName, new Selection.EachPlayer(PlayerGroup.OPPONENTS)),
                Period.THIS_TURN);
        return instant(
                new Effect.Search(YOU, new PlayerZone.Library(YOU), Amount.of(1), cards),
                new Effect.Reveal(YOU, new Selection.Found()),
                new Effect.LoseLife(casters, Amount.of(6)),
                new Effect.Shuffle(YOU));
    }

    @Test
    @Rule({"201.2", "608.2i"})
    void onlyTheOpponentsWhoCastASpellWithThatNameThisTurnLoseLife() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        three.answer(Question.SEARCH, choice -> List.of(choice.options().getFirst()));
        three.resolve(ALICE, three.hand(ALICE, instant(new Effect.GainLife(YOU, Amount.of(1)))));
        three.game().act(ALICE, new PlayerAction.Pass());
        three.resolve(BOB, three.hand(BOB, instant(new Effect.GainLife(YOU, Amount.of(1)))));

        three.resolve(ALICE, three.hand(ALICE, reminder(new ObjectFilter.Any())));
        // Every card of these tests has the same name. Alice cast one too, but she is not an opponent.
        assertThat(three.life(ALICE)).isEqualTo(21);
        assertThat(three.life(BOB)).isEqualTo(15);
        assertThat(three.life(CAROL)).isEqualTo(20);
    }

    @Test
    @Rule({"608.2c", "608.2i"})
    void withoutACardThatWasFoundNoSpellHasItsName() {
        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.resolve(BOB, scenario.hand(BOB, instant(new Effect.GainLife(YOU, Amount.of(1)))));

        // The library has only lands.
        scenario.resolve(ALICE, scenario.hand(ALICE, reminder(CREATURE)));
        assertThat(scenario.life(BOB)).isEqualTo(21);
    }
}
