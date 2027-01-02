package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.land;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.self;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Counters;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Exiling;
import be.imgn.mtg.oracle.effect.Prevented;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ReplacementsTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.OfObjects CREATURES = permanents(type(CardType.CREATURE));
    private static final ObjectFilter ANY = new ObjectFilter.Any();

    private final Scenario scenario = new Scenario();

    private void resolve(Effect... effects) {
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(effects)));
    }

    private static Ability replace(EventPattern event, Replacement replacement) {
        return new Ability.Static(new Condition.Always(), new Continuous.Replace(event, replacement, Uses.ALWAYS));
    }

    private static Effect shield(EventPattern event, Replacement replacement) {
        return new Effect.Apply(
                new Continuous.Replace(event, replacement, Uses.ONCE), Duration.Fixed.UNTIL_END_OF_TURN);
    }

    private static Effect prevention(EventPattern damage, Prevented amount) {
        return new Effect.Apply(new Continuous.Prevent(damage, amount, Uses.ALWAYS), Duration.Fixed.UNTIL_END_OF_TURN);
    }

    private static Effect damage(int amount) {
        return new Effect.DealDamage(new Selection.This(), Amount.of(amount), CREATURES);
    }

    @Test
    @Rule({"614.1c", "614.1d", "614.12", "616.1f"})
    void aPermanentEntersTappedWithCounters() {
        var enters = EventPattern.enters(self());
        var land = scenario.hand(
                ALICE,
                land(
                        Set.of(),
                        Set.of(),
                        replace(enters, new Replacement.EnterTapped()),
                        replace(enters, new Replacement.EnterWithCounters(Amount.of(2), CounterKind.Marker.CHARGE))));
        scenario.play(ALICE, land);
        var object = scenario.battlefield(ALICE).getFirst().object();

        assertThat(object.status().tapped()).isTrue();
        assertThat(object.counters().get(CounterKind.Marker.CHARGE))
                .extracting(Counters::count)
                .isEqualTo(2);
        assertThat(scenario.asked()).contains(Question.REPLACEMENT);
    }

    @Test
    @Rule({"614.12", "614.1d"})
    void anotherPermanentChangesHowPermanentsEnter() {
        scenario.permanent(
                BOB,
                enchantment(replace(
                        EventPattern.enters(
                                new ObjectFilter.ControlledBy(new Selection.EachPlayer(PlayerGroup.OPPONENTS))),
                        new Replacement.EnterTapped())));
        scenario.play(ALICE, scenario.hand(ALICE, basicLand(LandType.FOREST)));
        assertThat(scenario.battlefield(ALICE).getFirst().object().status().tapped())
                .isTrue();
    }

    @Test
    @Rule({"614.1a", "614.6", "603.2"})
    void aCreatureThatIsExiledInsteadDoesNotDie() {
        var dies = EventPattern.dies(type(CardType.CREATURE));
        scenario.permanent(BOB, enchantment(replace(dies, exiledInstead())));
        scenario.permanent(
                BOB,
                enchantment(new Ability.Triggered(
                        dies,
                        new Condition.Always(),
                        Instructions.of(new Effect.GainLife(new Selection.You(), Amount.of(1))))));
        scenario.permanent(ALICE, creature(2, 2));
        resolve(new Effect.Destroy(CREATURES));

        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }

    @Test
    @Rule({"701.19a", "614.8", "704.5f"})
    void aRegenerationShieldReplacesOneDestruction() {
        var bear = scenario.permanent(ALICE, creature(2, 2));
        var shield = shield(new EventPattern.Destruction(type(CardType.CREATURE)), new Replacement.Regenerate());
        resolve(shield);
        resolve(damage(2));
        var status = scenario.find(bear).orElseThrow().object().status();
        assertThat(status.tapped()).isTrue();
        assertThat(status.damage()).isZero();

        resolve(damage(2));
        assertThat(scenario.isOnBattlefield(bear)).isFalse();
    }

    @Test
    @Rule("701.19c")
    void aRegenerationShieldIsNotAppliedToACreatureThatCannotBeRegenerated() {
        var bear = scenario.permanent(ALICE, creature(2, 2));
        resolve(shield(new EventPattern.Destruction(type(CardType.CREATURE)), new Replacement.Regenerate()));
        resolve(new Effect.Destroy(CREATURES), new Effect.CantBeRegenerated(CREATURES));
        assertThat(scenario.isOnBattlefield(bear)).isFalse();
        assertThat(scenario.state().rules()).hasSize(1);
    }

    @Test
    @Rule({"608.2c", "614.17a", "701.19c"})
    void aCreatureCanBeRegeneratedAgainOnceTheInstructionsAreFollowed() {
        var bear = scenario.permanent(ALICE, creature(2, 2));
        resolve(new Effect.CantBeRegenerated(CREATURES));
        resolve(shield(new EventPattern.Destruction(type(CardType.CREATURE)), new Replacement.Regenerate()));
        resolve(new Effect.Destroy(CREATURES));
        assertThat(scenario.isOnBattlefield(bear)).isTrue();
        assertThat(scenario.state().rules()).isEmpty();
    }

    @Test
    @Rule({"615.7", "615.6"})
    void aShieldPreventsACertainAmountOfDamage() {
        var bear = scenario.permanent(ALICE, creature(2, 9));
        resolve(prevention(
                new EventPattern.DealsDamage(
                        ANY, new Objects(Zone.BATTLEFIELD, type(CardType.CREATURE)), DamageKind.ANY),
                new Prevented.Total(Amount.of(3))));
        resolve(damage(2));
        assertThat(scenario.find(bear).orElseThrow().object().status().damage()).isZero();
        resolve(damage(2));
        assertThat(scenario.find(bear).orElseThrow().object().status().damage()).isEqualTo(1);
        assertThat(scenario.state().rules()).isEmpty();
    }

    @Test
    @Rule({"702.12b", "704.5g"})
    void anIndestructibleCreatureSurvives() {
        var bear = scenario.permanent(ALICE, creature(2, 2, KeywordAbility.Simple.INDESTRUCTIBLE));
        resolve(damage(5), new Effect.Destroy(CREATURES));
        assertThat(scenario.isOnBattlefield(bear)).isTrue();
    }

    @Test
    @Rule({"616.1", "614.5"})
    void theAffectedPlayerChoosesBetweenReplacements() {
        var dies = EventPattern.dies(type(CardType.CREATURE));
        scenario.permanent(BOB, enchantment(replace(dies, exiledInstead())));
        scenario.permanent(BOB, enchantment(replace(dies, exiledInstead(new Exiling.FaceDown()))));
        scenario.permanent(ALICE, creature(2, 2));
        scenario.answer(Question.REPLACEMENT, choice -> {
            assertThat(choice.player()).isEqualTo(ALICE);
            return List.of(choice.options().getLast());
        });
        resolve(new Effect.Destroy(CREATURES));
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);
        assertThat(scenario.find(scenario.state().zone(Zone.EXILE).getLast()))
                .get()
                .matches(card -> card.object().isFaceDown());
    }

    private static Replacement exiledInstead(Exiling... exiling) {
        return new Replacement.DoInstead(
                List.of(new Effect.Exile(new Selection.FromEvent(EventRole.OBJECT), List.of(exiling))));
    }

    @Test
    @Rule({"603.2", "615.7"})
    void aShieldProtectsAPlayer() {
        var players = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
        resolve(new Effect.Apply(
                new Continuous.Prevent(
                        new EventPattern.DealsDamage(
                                ANY,
                                new DamageRecipients.Either(List.of(
                                        new Objects(Zone.BATTLEFIELD, ANY), new DamageRecipients.Players(players))),
                                DamageKind.ANY),
                        new Prevented.Total(Amount.of(3)),
                        Uses.ALWAYS),
                Duration.Fixed.UNTIL_END_OF_TURN));
        var two = new Effect.DealDamage(new Selection.This(), Amount.of(2), players);
        resolve(two);
        assertThat(scenario.life(BOB)).isEqualTo(20);
        resolve(two);
        assertThat(scenario.life(BOB)).isEqualTo(19);
        resolve(two);
        assertThat(scenario.life(BOB)).isEqualTo(17);
    }

    @Test
    @Rule({"615.10", "616.1", "701.10g"})
    void damageIsDoubledAndPartlyPrevented() {
        var toBob =
                new EventPattern.DealsDamage(ANY, new DamageRecipients.Players(new Selection.You()), DamageKind.ANY);
        scenario.permanent(
                BOB,
                enchantment(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.Prevent(toBob, new Prevented.Part(Amount.of(1)), Uses.ALWAYS))));
        var one = new Effect.DealDamage(
                new Selection.This(), Amount.of(1), new Selection.EachPlayer(PlayerGroup.OPPONENTS));
        resolve(one);
        resolve(one);
        assertThat(scenario.life(BOB)).isEqualTo(20);

        scenario.permanent(BOB, enchantment(replace(toBob, new Replacement.MultiplyDamage(Amount.of(2)))));
        scenario.answer(Question.REPLACEMENT, choice -> List.of(choice.options().getLast()));
        resolve(one);
        assertThat(scenario.life(BOB)).isEqualTo(19);
    }
}
