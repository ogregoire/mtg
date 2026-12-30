package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.always;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.land;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.starCreature;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.inject.Injector;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.layer.Layers;
import be.imgn.mtg.engine.layer.Printed;
import be.imgn.mtg.engine.state.Change;
import be.imgn.mtg.engine.state.Counters;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.HeldAbility;
import be.imgn.mtg.engine.state.Layer;
import be.imgn.mtg.engine.state.Lifetime;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.ResolvedEffect;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Size;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LayersTest {
    private static final PlayerId ALICE = new PlayerId(1);
    private static final PlayerId BOB = new PlayerId(2);
    private static final ObjectFilter CREATURES = type(CardType.CREATURE);
    private static final ObjectFilter NONBASIC_LANDS = new ObjectFilter.AllOf(
            List.of(type(CardType.LAND), new ObjectFilter.Not(new ObjectFilter.OfSupertype(Supertype.BASIC))));

    private final Layers layers = Injector.create().getInstance(Layers.class);
    private final GameState state = new GameState(List.of(ALICE, BOB), 0);

    @Test
    void anObjectWithoutEffectsIsAsPrinted() {
        var bear = permanent(creature(2, 2));

        assertThat(powerToughness(bear)).isEqualTo("2/2");
        assertThat(view(bear).characteristics().colors()).containsExactly(Color.GREEN);
        assertThat(view(bear).controller()).isEqualTo(ALICE);
    }

    @Test
    @Rule("613.4")
    void settingAppliesBeforeModifyingAndSwitchingLast() {
        var bear = permanent(creature(2, 2));
        resolved(bear, new Change.SwitchPowerToughness());
        resolved(bear, new Change.AddPowerToughness(3, 0));
        permanent(enchantment(always(permanents(CREATURES), setPowerToughness(1, 1))));
        counters(bear, new CounterKind.PowerToughness(1, 1), 2);

        assertThat(powerToughness(bear)).isEqualTo("3/6");
    }

    @Test
    @Rule({"613.3", "613.4a", "604.3"})
    void aDefinedPowerAppliesInEveryZoneBeforeOtherEffects() {
        var defined =
                always(new Selection.This(), new Modification.SetPowerAndToughness(new Size.Each(countOf(CREATURES))));
        var onBattlefield = permanent(starCreature(defined));
        var inHand =
                state.create(starCreature(defined), ALICE, ALICE, Zone.HAND).id();
        permanent(creature(2, 2));

        assertThat(powerToughness(onBattlefield)).isEqualTo("2/2");
        assertThat(powerToughness(inHand)).isEqualTo("2/2");

        resolved(onBattlefield, new Change.SetPowerToughness(Layer.SET_POWER_TOUGHNESS, 0, 1));
        assertThat(powerToughness(onBattlefield)).isEqualTo("0/1");
    }

    @Test
    @Rule("613.7")
    void theLaterOfTwoEffectsWins() {
        var bear = permanent(creature(2, 2));
        permanent(enchantment(always(permanents(CREATURES), setPowerToughness(1, 1))));
        permanent(enchantment(always(permanents(CREATURES), setPowerToughness(5, 5))));

        assertThat(powerToughness(bear)).isEqualTo("5/5");
    }

    @Test
    @Rule({"613.7", "113.10c"})
    void anAbilityGainedAfterLosingAllStays() {
        var bear = permanent(creature(2, 2, KeywordAbility.Simple.TRAMPLE));
        permanent(enchantment(always(permanents(CREATURES), new Modification.LoseAllAbilities())));
        resolved(bear, gain(KeywordAbility.Simple.FLYING));

        assertThat(view(bear).characteristics().has(KeywordAbility.Simple.TRAMPLE))
                .isFalse();
        assertThat(view(bear).characteristics().has(KeywordAbility.Simple.FLYING))
                .isTrue();
    }

    @Test
    @Rule("613.6")
    void anEffectThatStartedToApplyContinuesWithoutItsAbility() {
        var animated = new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of());
        var enchantment = permanent(enchantment(always(
                permanents(type(CardType.ENCHANTMENT)), new Modification.AddTypes(animated), setPowerToughness(4, 4))));
        permanent(enchantment(always(permanents(CREATURES), new Modification.LoseAllAbilities())));

        assertThat(view(enchantment).characteristics().abilities()).isEmpty();
        assertThat(powerToughness(enchantment)).isEqualTo("4/4");
    }

    @Test
    @Rule({"613.1f", "613.6"})
    void anEffectWhoseAbilityIsLostBeforeItStartsDoesNotApply() {
        var bear = permanent(creature(2, 2));
        permanent(creature(1, 1, always(permanents(CREATURES), addPowerToughness(1, 1))));
        permanent(enchantment(always(permanents(CREATURES), new Modification.LoseAllAbilities())));

        assertThat(powerToughness(bear)).isEqualTo("2/2");
    }

    @Test
    @Rule("613.8")
    void anEffectWaitsForTheOneItDependsOn() {
        // The first land would make every land a Swamp too, but the later enchantment takes that ability away.
        var swamps = permanent(land(
                Set.of(),
                Set.of(),
                always(
                        permanents(type(CardType.LAND)),
                        new Modification.AddTypes(
                                new TypeLine(Set.of(), Set.of(CardType.LAND), Set.of(LandType.SWAMP))))));
        var forest = permanent(basicLand(LandType.FOREST));
        permanent(enchantment(
                always(permanents(NONBASIC_LANDS), new Modification.SetBasicLandTypes(Set.of(LandType.MOUNTAIN)))));

        assertThat(view(swamps).characteristics().types().subtypes()).containsExactly(LandType.MOUNTAIN);
        assertThat(view(forest).characteristics().types().subtypes()).containsExactly(LandType.FOREST);
    }

    @Test
    @Rule("613.8b")
    void effectsInADependencyLoopApplyInTimestampOrder() {
        var artifact = new TypeLine(Set.of(), Set.of(CardType.ARTIFACT), Set.of());
        var creature = new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of());
        var first = permanent(
                enchantment(always(permanents(new ObjectFilter.Not(CREATURES)), new Modification.SetTypes(artifact))));
        var second = permanent(enchantment(always(
                permanents(new ObjectFilter.Not(type(CardType.ARTIFACT))), new Modification.SetTypes(creature))));

        assertThat(view(first).characteristics().types().cardTypes()).containsExactly(CardType.ARTIFACT);
        assertThat(view(second).characteristics().types().cardTypes()).containsExactly(CardType.ARTIFACT);
    }

    @Test
    @Rule("305.7")
    void aLandWithNewBasicTypesHasOnlyTheirAbilities() {
        var land = permanent(land(Set.of(), Set.of(LandType.LAIR), KeywordAbility.Simple.INDESTRUCTIBLE));
        resolved(land, new Change.SetBasicLandTypes(Set.of(LandType.ISLAND)));

        assertThat(view(land).characteristics().types().subtypes()).containsExactly(LandType.ISLAND);
        assertThat(view(land).characteristics().abilities())
                .singleElement()
                .satisfies(held -> assertThat(held.written()).isInstanceOf(Ability.Activated.class));
    }

    @Test
    @Rule("205.1a")
    void newTypesKeepTheSubtypesThatStillBelong() {
        var dryad = permanent(creature(1, 1));
        resolved(dryad, new Change.AddTypes(new TypeLine(Set.of(), Set.of(CardType.LAND), Set.of(LandType.FOREST))));
        resolved(dryad, new Change.SetTypes(new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of())));

        assertThat(view(dryad).characteristics().types().subtypes()).containsExactly(CreatureType.BEAR);
    }

    @Test
    @Rule({"208.3", "208.3a"})
    void onlyCreaturesOnTheBattlefieldHavePower() {
        var land = permanent(basicLand(LandType.FOREST));
        resolved(land, new Change.AddPowerToughness(1, 1));
        assertThat(view(land).characteristics().power()).isEmpty();

        resolved(land, new Change.AddTypes(new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of())));
        assertThat(powerToughness(land)).isEqualTo("1/1");
    }

    @Test
    @Rule({"613.1b", "109.5"})
    void anAbilityFollowsTheNewControllerOfItsObject() {
        var yours = new ObjectFilter.ControlledBy(new Selection.You());
        var lord = permanent(creature(1, 1, always(permanents(CREATURES, yours), addPowerToughness(1, 1))));
        var alices = permanent(creature(2, 2));
        resolved(lord, new Change.SetController(BOB));

        assertThat(view(lord).controller()).isEqualTo(BOB);
        assertThat(powerToughness(lord)).isEqualTo("2/2");
        assertThat(powerToughness(alices)).isEqualTo("2/2");
    }

    @Test
    @Rule({"707.2", "613.2c"})
    void aCopyHasOnlyTheCopiableValues() {
        var bear = permanent(creature(2, 2, KeywordAbility.Simple.FLYING));
        resolved(bear, new Change.AddPowerToughness(3, 3));
        var other = permanent(creature(1, 1));
        resolved(other, new Change.Copy(view(bear).copiable()));

        assertThat(powerToughness(other)).isEqualTo("2/2");
        assertThat(view(other).characteristics().has(KeywordAbility.Simple.FLYING))
                .isTrue();
    }

    @Test
    @Rule("122.1b")
    void aKeywordCounterGivesTheKeyword() {
        var bear = permanent(creature(2, 2));
        counters(bear, new CounterKind.Keyword(KeywordAbility.Simple.LIFELINK), 1);

        assertThat(view(bear).characteristics().has(KeywordAbility.Simple.LIFELINK))
                .isTrue();
    }

    @Test
    @Rule("604.1")
    void aConditionIsCheckedContinuously() {
        var threeCreatures = new Condition.Compare(countOf(CREATURES), Comparison.AT_LEAST, Amount.of(3));
        var bear = permanent(creature(
                2,
                2,
                new Ability.Static(
                        threeCreatures,
                        new Continuous.Modify(new Selection.This(), List.of(addPowerToughness(2, 2))))));
        permanent(creature(1, 1));
        assertThat(powerToughness(bear)).isEqualTo("2/2");

        permanent(creature(1, 1));
        assertThat(powerToughness(bear)).isEqualTo("4/4");
    }

    @Test
    @Rule("707.2c")
    void aStaticCopyEffectIsRejected() {
        permanent(enchantment(always(new Selection.This(), new Modification.BecomeCopy(new Selection.This()))));

        assertThatThrownBy(() -> layers.apply(state, new Printed())).isInstanceOf(UnsupportedElementException.class);
    }

    private ObjectId permanent(Nature nature) {
        return state.create(nature, ALICE, ALICE, Zone.BATTLEFIELD).id();
    }

    private void resolved(ObjectId object, Change change) {
        state.start(new ResolvedEffect(
                state.nextTimestamp(),
                Set.of(object),
                List.of(change),
                new Lifetime(Duration.Fixed.INDEFINITE, Frame.of(view(object)))));
    }

    private Change gain(WrittenAbility ability) {
        return new Change.GainAbility(new HeldAbility(ability, state.nextTimestamp()));
    }

    private void counters(ObjectId object, CounterKind kind, int count) {
        state.update(state.object(object)
                .orElseThrow()
                .withCounters(Map.of(kind, new Counters(count, state.nextTimestamp()))));
    }

    private ObjectView view(ObjectId object) {
        return layers.apply(state, new Printed()).known(object);
    }

    private String powerToughness(ObjectId object) {
        var characteristics = view(object).characteristics();
        return characteristics.power().orElseThrow() + "/"
                + characteristics.toughness().orElseThrow();
    }

    private static Amount countOf(ObjectFilter filter) {
        return new Amount.Count(new Objects(Zone.BATTLEFIELD, filter));
    }

    private static Modification setPowerToughness(int power, int toughness) {
        return new Modification.SetPowerAndToughness(Size.of(Amount.of(power), Amount.of(toughness)));
    }

    private static Modification addPowerToughness(int power, int toughness) {
        return new Modification.AddPowerAndToughness(Size.of(Amount.of(power), Amount.of(toughness)));
    }
}
