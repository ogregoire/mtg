package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.always;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PastEvent;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.SubtypeChoice;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What players choose and look at, and what the game remembers about it. */
class ChoicesTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.OfPlayers YOU = new Selection.You();
    private static final Selection.OfPlayers OPPONENTS = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
    private static final Selection.OfObjects CREATURES = permanents(type(CardType.CREATURE));
    private static final Selection.OfObjects ONE_CREATURE =
            new Selection.Chosen(YOU, Amount.of(1), new Objects(Zone.BATTLEFIELD, type(CardType.CREATURE)));
    private static final ObjectFilter ANY = new ObjectFilter.Any();

    private final Scenario scenario = new Scenario();

    private void resolve(PlayerId player, Effect... effects) {
        scenario.resolve(player, scenario.hand(player, sorcery(effects)));
    }

    private static Ability.Static replace(EventPattern event, Replacement replacement) {
        return new Ability.Static(new Condition.Always(), new Continuous.Replace(event, replacement, Uses.ALWAYS));
    }

    private static Ability.Static choosing(Effect choice) {
        return replace(EventPattern.enters(self()), new Replacement.DoAlso(List.of(choice)));
    }

    private static Ability.Activated ability(CostComponent cost, Effect effect) {
        return new Ability.Activated(new Cost(List.of(cost)), Instructions.of(effect), List.of());
    }

    private static Effect chosenDamage(EventPattern event, Replacement replacement) {
        return new Effect.Apply(
                new Continuous.Replace(event, replacement, Uses.ONCE), Duration.Fixed.UNTIL_END_OF_TURN);
    }

    private ObjectView view(ObjectId id) {
        return scenario.find(id).orElseThrow();
    }

    @Test
    @Rule({"105.3", "607.2d", "614.12"})
    void aPermanentRemembersTheColorChosenAsItEntered() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        scenario.answer(Question.COLOR, Color.BLUE);
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        artifact(
                                choosing(new Effect.ChooseColor(new Selection.You())),
                                always(CREATURES, new Modification.SetColors(Set.of(new ColorChoice.ChosenColor()))))));
        assertThat(view(bear).characteristics().colors()).containsExactly(Color.BLUE);
    }

    /** As in the ruling of Blood Moon about the first ability of Cavern of Souls. */
    @Test
    @Rule({"614.12", "305.7"})
    void aLandThatWillLoseItsAbilitiesChoosesNothingAsItEnters() {
        scenario.answer(Question.CREATURE_TYPE, CreatureType.GOBLIN);
        var cavern = land(Set.of(), Set.of(), choosing(new Effect.ChooseCreatureType(new Selection.You())));
        scenario.play(ALICE, scenario.hand(ALICE, cavern));
        assertThat(scenario.asked()).containsOnlyOnce(Question.CREATURE_TYPE);
        var nonbasic = new ObjectFilter.AllOf(
                List.of(type(CardType.LAND), new ObjectFilter.Not(new ObjectFilter.OfSupertype(Supertype.BASIC))));
        scenario.permanent(
                BOB,
                enchantment(
                        always(permanents(nonbasic), new Modification.SetBasicLandTypes(Set.of(LandType.MOUNTAIN)))));
        scenario.passUntil(TurnPart.PRECOMBAT_MAIN);
        scenario.play(BOB, scenario.hand(BOB, cavern));
        assertThat(scenario.asked()).containsOnlyOnce(Question.CREATURE_TYPE);
    }

    @Test
    @Rule({"205.3m", "607.2d"})
    void aPermanentRemembersTheChosenCreatureType() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        var bonus = always(
                permanents(new ObjectFilter.OfSubtype(new SubtypeChoice.ChosenCreatureType())),
                new Modification.AddPowerAndToughness(new Size.Each(Amount.of(1))));
        scenario.answer(Question.CREATURE_TYPE, CreatureType.GOBLIN);
        scenario.resolve(
                ALICE,
                scenario.hand(ALICE, artifact(choosing(new Effect.ChooseCreatureType(new Selection.You())), bonus)));
        assertThat(view(bear).characteristics().power()).hasValue(2);
        scenario.answer(Question.CREATURE_TYPE, CreatureType.BEAR);
        scenario.resolve(
                ALICE,
                scenario.hand(ALICE, artifact(choosing(new Effect.ChooseCreatureType(new Selection.You())), bonus)));
        assertThat(view(bear).characteristics().power()).hasValue(3);
    }

    @Test
    @Rule({"609.7a", "615.9"})
    void onlyDamageFromTheChosenSourceIsPrevented() {
        var chosen = scenario.permanent(BOB, artifact());
        var other = scenario.permanent(BOB, artifact());
        scenario.answer(Question.SOURCE, choice -> {
            assertThat(choice.options())
                    .extracting(source -> ((ObjectView) source).id())
                    .contains(chosen, other);
            return List.of(view(chosen));
        });
        resolve(
                ALICE,
                new Effect.ChooseSource(YOU, ANY),
                chosenDamage(
                        new EventPattern.DealsDamage(
                                new ObjectFilter.Among(new Selection.ChosenSource()),
                                new DamageRecipients.Players(YOU),
                                DamageKind.ANY),
                        new Replacement.PreventDamage()));
        resolve(ALICE, new Effect.DealDamage(new Selection.This(), Amount.of(3), YOU));
        assertThat(scenario.life(ALICE)).isEqualTo(17);
    }

    @Test
    @Rule("609.7a")
    void aChosenSpellIsStillTheSourceOnceItIsAPermanent() {
        var pinger = scenario.hand(
                ALICE,
                artifact(new Ability.Triggered(
                        EventPattern.enters(self()),
                        new Condition.Always(),
                        Instructions.of(new Effect.DealDamage(new Selection.This(), Amount.of(3), YOU)))));
        var shield = scenario.hand(
                ALICE,
                instant(
                        new Effect.ChooseSource(YOU, type(CardType.ARTIFACT)),
                        chosenDamage(
                                new EventPattern.DealsDamage(
                                        new ObjectFilter.Among(new Selection.ChosenSource()),
                                        new DamageRecipients.Players(YOU),
                                        DamageKind.ANY),
                                new Replacement.PreventDamage())));
        scenario.cast(ALICE, pinger);
        scenario.resolve(ALICE, shield);
        assertThat(scenario.battlefield(ALICE)).hasSize(1);
        assertThat(scenario.life(ALICE)).isEqualTo(20);
    }

    @Test
    @Rule("614.9")
    void damageIsRedirectedOnlyToACreatureOnTheBattlefield() {
        var bear = scenario.permanent(ALICE, creature(2, 5));
        var other = scenario.permanent(BOB, creature(2, 5));
        var redirect = replace(
                new EventPattern.DealsDamage(
                        ANY, new Objects(Zone.BATTLEFIELD, new ObjectFilter.ControlledBy(OPPONENTS)), DamageKind.ANY),
                new Replacement.RedirectDamage(new Selection.This()));
        var guard = scenario.permanent(ALICE, creature(1, 7, redirect));
        resolve(ALICE, new Effect.DealDamage(new Selection.This(), Amount.of(2), CREATURES));
        assertThat(view(bear).object().status().damage()).isEqualTo(2);
        assertThat(view(other).object().status().damage()).isZero();
        assertThat(view(guard).object().status().damage()).isEqualTo(4);
    }

    @Test
    @Rule({"608.2d", "701.9a", "701.20a"})
    void aPlayerDiscardsTheChosenCard() {
        var land = scenario.hand(BOB, basicLand(LandType.ISLAND));
        var bear = scenario.hand(BOB, creature(2, 2));
        var hand = new Selection.Every(new Objects(new PlayerZone.Hand(OPPONENTS), new ObjectFilter.Any()));
        resolve(
                ALICE,
                new Effect.Reveal(new Selection.You(), hand),
                new Effect.ChooseCards(YOU, Amount.of(1), type(CardType.CREATURE), new Selection.Revealed()),
                new Effect.Discard(OPPONENTS, new Selection.ChosenCards()));
        assertThat(scenario.state().zone(Zone.HAND, BOB)).contains(land).doesNotContain(bear);
        assertThat(scenario.size(Zone.GRAVEYARD, BOB)).isEqualTo(1);
    }

    @Test
    @Rule({"401.4", "701.20e"})
    void aPlayerLooksAtTheTopCardsAndArrangesThem() {
        var top = scenario.state().zone(Zone.LIBRARY, BOB).subList(0, 2);
        resolve(
                ALICE,
                new Effect.Look(YOU, new Selection.Top(Amount.of(2), new PlayerZone.Library(OPPONENTS))),
                new Effect.Move(
                        new Selection.LookedAt(),
                        new Destination.OnTop(new PlayerZone.Library(new Selection.OwnerOf(new Selection.Each.It())))));
        assertThat(scenario.state().history())
                .extracting(PastEvent::event)
                .filteredOn(GameEvent.Look.class::isInstance)
                .extracting(GameEvent::subject)
                .containsExactlyElementsOf(List.copyOf(top));
        assertThat(scenario.size(Zone.LIBRARY, BOB)).isEqualTo(20);
    }

    @Test
    @Rule({"608.2h", "608.2k", "701.21a"})
    void theSacrificedCreatureIsRemembered() {
        var damage = new Effect.DealDamage(
                new Selection.This(), new Amount.StatOf(Stat.POWER, new Selection.Sacrificed()), OPPONENTS);
        var thrower = ability(new CostComponent.Sacrifice(ONE_CREATURE), damage);
        var source = scenario.permanent(ALICE, artifact(thrower));
        scenario.permanent(ALICE, creature(4, 4));
        scenario.activate(ALICE, source, thrower);
        scenario.resolveStack();
        assertThat(scenario.life(BOB)).isEqualTo(16);
    }

    @Test
    @Rule("701.26a")
    void onlyUntappedPermanentsPay() {
        var gain = ability(new CostComponent.Tap(ONE_CREATURE), new Effect.GainLife(YOU, Amount.of(1)));
        var source = scenario.permanent(ALICE, artifact(gain));
        var bear = scenario.permanent(ALICE, creature(2, 2));
        scenario.activate(ALICE, source, gain);
        assertThat(view(bear).object().status().tapped()).isTrue();
        assertThatThrownBy(() -> scenario.activate(ALICE, source, gain)).isInstanceOf(RuntimeException.class);
    }

    @Test
    @Rule("603.8")
    void aStateTriggersOnceUntilTheAbilityLeavesTheStack() {
        var others = new ObjectFilter.AllOf(List.of(
                type(CardType.CREATURE),
                new ObjectFilter.ControlledBy(YOU),
                new ObjectFilter.Other(new Selection.This())));
        var alone = new Condition.Compare(
                new Amount.Count(new Objects(Zone.BATTLEFIELD, others)), Comparison.EQUAL, Amount.of(0));
        var other = scenario.permanent(ALICE, creature(2, 2));
        var lonely = scenario.permanent(
                ALICE,
                creature(
                        5,
                        5,
                        new Ability.Triggered(
                                new EventPattern.StateHolds(alone),
                                new Condition.Always(),
                                Instructions.of(new Effect.Sacrifice(YOU, new Selection.This())))));
        var small = permanents(new ObjectFilter.WithStat(Stat.POWER, Comparison.EQUAL, Amount.of(2)));
        scenario.cast(ALICE, scenario.hand(ALICE, sorcery(new Effect.Destroy(small))));
        assertThat(scenario.state().zone(Zone.STACK)).hasSize(1);
        scenario.passAll();
        assertThat(scenario.isOnBattlefield(other)).isFalse();
        assertThat(scenario.state().zone(Zone.STACK)).hasSize(1);
        scenario.cast(ALICE, scenario.hand(ALICE, instant(new Effect.GainLife(YOU, Amount.of(1)))));
        assertThat(scenario.state().zone(Zone.STACK)).hasSize(2);
        scenario.resolveStack();
        assertThat(scenario.isOnBattlefield(lonely)).isFalse();
    }

    @Test
    @Rule({"115.1", "601.2c"})
    void becomingATargetTriggers() {
        var target = new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, type(CardType.CREATURE)));
        scenario.permanent(
                BOB,
                enchantment(new Ability.Triggered(
                        new EventPattern.BecomesTarget(type(CardType.CREATURE)),
                        new Condition.Always(),
                        Instructions.of(new Effect.Move(
                                new Selection.FromEvent(EventRole.OBJECT),
                                new PlayerZone.Hand(new Selection.OwnerOf(new Selection.Each.It())))))));
        scenario.permanent(ALICE, creature(2, 2));
        var spell = new Instructions.Plain(List.of(target), List.of(new Effect.GainLife(YOU, Amount.of(1))));
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(spell)));
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(1);
        // The creature is gone, so the spell did not resolve.
        assertThat(scenario.life(ALICE)).isEqualTo(20);
    }

    @Test
    @Rule({"115.4", "702.18a"})
    void aPlayerWithShroudIsNotATarget() {
        var target = new Target(Amount.of(1), new TargetKind.Players(PlayerGroup.ALL));
        scenario.permanent(
                ALICE,
                enchantment(new Ability.Static(
                        new Condition.Always(), new Continuous.PlayersHave(YOU, KeywordAbility.Simple.SHROUD))));
        var damage = new Effect.DealDamage(new Selection.This(), Amount.of(3), new Selection.Subject(0));
        scenario.resolve(
                ALICE, scenario.hand(ALICE, instant(new Instructions.Plain(List.of(target), List.of(damage)))));
        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(scenario.life(BOB)).isEqualTo(17);
    }

    @Test
    @Rule({"208.2a", "604.3", "613.4a"})
    void aDefinedPowerLeavesThePrintedToughness() {
        var cards = new Amount.Count(new Objects(new PlayerZone.Library(YOU), new ObjectFilter.Any()));
        var defining = always(new Selection.This(), new Modification.SetPowerAndToughness(new Size.Power(cards)));
        var rat = scenario.permanent(ALICE, creature(0, 3, defining));
        assertThat(view(rat).characteristics().power()).hasValue(20);
        assertThat(view(rat).characteristics().toughness()).hasValue(3);
    }
}
