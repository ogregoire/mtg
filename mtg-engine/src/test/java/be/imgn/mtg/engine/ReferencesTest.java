package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.always;
import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.card;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.sorcery;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Outcome;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.ability.TargetSpec;
import be.imgn.mtg.oracle.card.NameChoice;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.EntryStatus;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Quantity;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.ValueKind;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Words that refer to each of several objects or players, to a division, to a name or to other targets. */
class ReferencesTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final PlayerId CAROL = Scenario.CAROL;
    private static final Selection.OfPlayers YOU = new Selection.You();
    private static final Selection.OfObjects EACH_ONE = new Selection.Current();

    private final Scenario scenario = new Scenario();

    private static Nature shapeshifter(CreatureType... types) {
        return card(
                Models.FREE,
                new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(types)),
                new Stats.Creature(new PrintedNumber.Fixed(1), new PrintedNumber.Fixed(1)));
    }

    private int power(ObjectId id) {
        return scenario.find(id).orElseThrow().characteristics().power().orElseThrow();
    }

    @Test
    @Rule({"608.2f", "613.4c"})
    void eachCreatureGetsItsOwnBonus() {
        var elf = scenario.permanent(ALICE, shapeshifter(CreatureType.ELF));
        var warrior = scenario.permanent(ALICE, shapeshifter(CreatureType.WARRIOR));
        var both = scenario.permanent(BOB, shapeshifter(CreatureType.ELF, CreatureType.WARRIOR));
        var twin = scenario.permanent(BOB, shapeshifter(CreatureType.ELF, CreatureType.WARRIOR));
        var alone = scenario.permanent(BOB, shapeshifter(CreatureType.GOBLIN));
        var others = new Objects(
                Zone.BATTLEFIELD,
                new ObjectFilter.AllOf(List.of(
                        type(CardType.CREATURE),
                        new ObjectFilter.Not(new ObjectFilter.Among(EACH_ONE)),
                        new ObjectFilter.SharesWith(Characteristic.CREATURE_TYPE, EACH_ONE))));
        scenario.permanent(
                ALICE,
                artifact(always(
                        permanents(type(CardType.CREATURE)),
                        new Modification.ForEach(
                                new Amount.Count(others),
                                new Modification.AddPowerAndToughness(new Size.Each(Amount.of(1)))))));
        assertThat(List.of(power(elf), power(warrior), power(both), power(twin), power(alone)))
                .containsExactly(3, 3, 4, 4, 1);
    }

    @Test
    @Rule({"120.3a", "120.4c", "614.1a"})
    void damageLeavesOneLife() {
        scenario.permanent(
                BOB,
                enchantment(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.Replace(
                                new EventPattern.DamageLowersLife(YOU, 1),
                                new Replacement.LowerLifeTo(1),
                                Uses.ALWAYS))));
        var first = scenario.permanent(ALICE, creature(12, 1));
        var second = scenario.permanent(ALICE, creature(12, 1, KeywordAbility.Simple.LIFELINK));
        scenario.attack(first, BOB);
        scenario.attack(second, BOB);
        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(scenario.life(BOB)).isEqualTo(1);
        // The damage was dealt all the same.
        assertThat(scenario.life(ALICE)).isEqualTo(32);
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE, instant(new Effect.LoseLife(new Selection.Each(PlayerGroup.OPPONENTS), Amount.of(1)))));
        assertThat(scenario.game().outcome()).contains(new Outcome.Won(ALICE));
    }

    private static Nature divided(int damage) {
        return instant(new Instructions.Plain(
                List.of(new TargetSpec(new Quantity.AnyNumber(), new TargetKind.AnyTarget())),
                List.of(new Effect.DealDividedDamage(
                        new Selection.This(), Amount.of(damage), new Selection.Target(0)))));
    }

    @Test
    @Rule({"601.2d", "608.2b"})
    void damageIsDividedOnCasting() {
        var creature = scenario.permanent(BOB, creature(1, 1));
        scenario.answer(Question.TARGETS, BOB, creature);
        scenario.cast(ALICE, scenario.hand(ALICE, divided(4)));
        // The creature is no longer a legal target, and its damage is lost.
        scenario.state().remove(scenario.find(creature).orElseThrow());
        scenario.resolveStack();
        assertThat(scenario.life(BOB)).isEqualTo(17);
    }

    @Test
    @Rule("601.2d")
    void eachTargetGetsAtLeastOneDamage() {
        scenario.permanent(BOB, creature(1, 1));
        scenario.permanent(BOB, creature(1, 1));
        scenario.answer(Question.TARGETS, choice -> {
            assertThat(choice.maximum()).isEqualTo(2);
            return List.of(BOB);
        });
        scenario.resolve(ALICE, scenario.hand(ALICE, divided(2)));
        assertThat(scenario.life(BOB)).isEqualTo(18);
    }

    @Test
    @Rule({"101.4", "110.2a", "608.2d"})
    void eachPlayerPutsTheirOwnCard() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        three.hand(ALICE, creature(1, 1));
        three.hand(BOB, creature(2, 2));
        three.hand(CAROL, creature(3, 3));
        three.answer(Question.OBJECTS, choice -> choice.player().equals(BOB) ? choice.options() : List.of());
        var chosen = new Selection.Chosen(
                new Selection.Except(new Selection.You()),
                new Quantity.UpTo(Amount.of(1)),
                new Objects(new PlayerZone.Hand(new Selection.Current()), type(CardType.CREATURE)));
        three.resolve(
                ALICE,
                three.hand(
                        ALICE,
                        sorcery(new Effect.Move(
                                chosen,
                                new Destination.Battlefield(
                                        new Selection.OwnerOf(new Selection.Current()), EntryStatus.UNTAPPED)))));
        assertThat(three.battlefield(ALICE)).isEmpty();
        assertThat(three.battlefield(BOB)).hasSize(1);
        assertThat(three.battlefield(CAROL)).isEmpty();
    }

    @Test
    @Rule({"401.4", "608.2c"})
    void drawsAsManyCardsAsWereMoved() {
        var first = scenario.hand(ALICE, creature(1, 1));
        scenario.hand(ALICE, creature(1, 1));
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        sorcery(
                                new Effect.Move(
                                        new Selection.Every(
                                                new Objects(new PlayerZone.Hand(YOU), new ObjectFilter.Any())),
                                        new Destination.OnBottom(new PlayerZone.Library(
                                                new Selection.OwnerOf(new Selection.Current())))),
                                new Effect.Draw(YOU, new Amount.SizeOf(new Selection.Moved(Zone.LIBRARY))))));
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(2);
        assertThat(scenario.size(Zone.LIBRARY, ALICE)).isEqualTo(20);
        assertThat(scenario.find(first)).isEmpty();
    }

    @Test
    @Rule("201.4")
    void aCardCanHaveTheChosenName() {
        var top = new Selection.Top(Amount.of(1), new PlayerZone.Library(YOU));
        var guess = sorcery(
                new Effect.ChooseValue(YOU, ValueKind.CARD_NAME),
                new Effect.If(
                        new Condition.Matches(top, new ObjectFilter.WithName(new NameChoice.ChosenName())),
                        List.of(new Effect.GainLife(YOU, Amount.of(1))),
                        List.of(new Effect.LoseLife(YOU, Amount.of(1)))));
        scenario.name(scenario.game()
                .board()
                .known(scenario.state().zone(Zone.LIBRARY, ALICE).getFirst())
                .characteristics()
                .names()
                .iterator()
                .next());
        scenario.resolve(ALICE, scenario.hand(ALICE, guess));
        assertThat(scenario.life(ALICE)).isEqualTo(21);
        scenario.name(new Named("Another Name"));
        scenario.resolve(ALICE, scenario.hand(ALICE, guess));
        assertThat(scenario.life(ALICE)).isEqualTo(20);
    }

    @Test
    @Rule({"115.7", "115.7a", "115.7f"})
    void theTargetOfASpellChanges() {
        var deflection = instant(new Instructions.Plain(
                List.of(new TargetSpec(
                        Amount.of(1),
                        new Objects(
                                Zone.STACK,
                                new ObjectFilter.AllOf(
                                        List.of(ObjectFilter.State.SPELL, new ObjectFilter.WithSingleTarget()))))),
                List.of(new Effect.ChangeTarget(new Selection.Target(0)))));
        scenario.answer(Question.TARGETS, ALICE);
        scenario.cast(ALICE, scenario.hand(ALICE, divided(3)));
        scenario.answer(Question.TARGETS, choice -> choice.options().contains(BOB) ? List.of(BOB) : choice.options());
        scenario.resolve(ALICE, scenario.hand(ALICE, deflection));
        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(scenario.life(BOB)).isEqualTo(17);
    }

    @Test
    @Rule({"400.2", "701.20a"})
    void playersSeeOnlyRevealedHandsOfOthers() {
        var card = scenario.hand(BOB, creature(1, 1));
        var library = scenario.state().zone(Zone.LIBRARY, ALICE).getFirst();
        assertThat(scenario.game().canSee(BOB, card)).isTrue();
        assertThat(scenario.game().canSee(ALICE, card)).isFalse();
        assertThat(scenario.game().canSee(ALICE, library)).isFalse();
        var own = scenario.hand(ALICE, creature(1, 1));
        var telepathy = scenario.permanent(
                ALICE,
                enchantment(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.HandsRevealed(new Selection.Each(PlayerGroup.OPPONENTS)))));
        assertThat(scenario.game().canSee(ALICE, card)).isTrue();
        assertThat(scenario.game().canSee(BOB, own)).isFalse();
        assertThat(scenario.game().canSee(BOB, telepathy)).isTrue();
    }
}
