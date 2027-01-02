package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.always;
import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.aura;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.card;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Status;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.AdditionalCost;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.Stat;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Equipment, and the costs that a card adds, reduces or lets a player choose. */
class EquipmentAndCostsTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final ObjectFilter CREATURE = type(CardType.CREATURE);
    private static final ObjectFilter EQUIPMENT = new ObjectFilter.OfSubtype(ArtifactType.EQUIPMENT);
    private static final Selection.Subject TARGET = new Selection.Subject(0);
    private static final Target A_CREATURE = new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, CREATURE));
    private static final Modification.AddPowerAndToughness PLUS_TWO =
            new Modification.AddPowerAndToughness(Size.of(Amount.of(2), Amount.of(0)));

    private final Scenario scenario = new Scenario();

    private static Cost mana(int generic) {
        return new Cost(List.of(mana(new ManaSymbol.Generic(generic))));
    }

    private static CostComponent mana(ManaSymbol... symbols) {
        return new CostComponent.Mana(new ManaCost(List.of(symbols)));
    }

    private static Nature equipment(WrittenAbility... abilities) {
        return card(
                Models.FREE,
                new TypeLine(Set.of(), Set.of(CardType.ARTIFACT), Set.of(ArtifactType.EQUIPMENT)),
                new Stats.None(),
                abilities);
    }

    /** "Equipped creature gets +2/+0. Equip {1}" */
    private static Nature axe() {
        return equipment(always(new Selection.Equipped(), PLUS_TWO), new KeywordAbility.Equip(mana(1)));
    }

    private static Instructions.Plain plain(Effect effect) {
        return new Instructions.Plain(List.of(), List.of(effect));
    }

    private static CostComponent sacrifice(CardType type) {
        return new CostComponent.Sacrifice(
                new Selection.Chosen(new Selection.You(), Amount.of(1), new Objects(Zone.BATTLEFIELD, type(type))));
    }

    private void attach(ObjectId attachment, ObjectId to) {
        scenario.state()
                .update(scenario.state()
                        .object(attachment)
                        .orElseThrow()
                        .withStatus(Status.INITIAL.withAttachedTo(Optional.of(to))));
    }

    private Optional<Subject> attachedTo(ObjectId attachment) {
        return scenario.find(attachment).orElseThrow().object().status().attachedTo();
    }

    private int power(ObjectId creature) {
        return scenario.find(creature).orElseThrow().characteristics().power().orElseThrow();
    }

    private void equip(ObjectId equipment) {
        var action = scenario.game().actions().stream()
                .filter(PlayerAction.Activate.class::isInstance)
                .map(PlayerAction.Activate.class::cast)
                .filter(activate -> activate.object().equals(equipment))
                .findFirst()
                .orElseThrow(() -> new IllegalActionException("cannot equip"));
        scenario.game().act(ALICE, action);
        scenario.resolveStack();
    }

    @Test
    @Rule({"702.6a", "701.3a", "701.3b", "301.5a", "301.5b"})
    void equipMovesAnEquipmentToACreatureOfItsController() {
        var first = scenario.permanent(ALICE, creature(2, 2));
        var second = scenario.permanent(ALICE, creature(1, 1));
        scenario.permanent(BOB, creature(3, 3));
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var axe = scenario.permanent(ALICE, axe());
        assertThat(scenario.isOnBattlefield(axe)).isTrue();
        assertThat(attachedTo(axe)).isEmpty();

        scenario.answer(Question.TARGETS, choice -> {
            assertThat(List.<Object>copyOf(choice.options())).containsExactlyInAnyOrder(first, second);
            return List.of(first);
        });
        equip(axe);
        assertThat(attachedTo(axe)).contains(first);
        assertThat(power(first)).isEqualTo(4);

        scenario.answer(Question.TARGETS, second);
        equip(axe);
        assertThat(attachedTo(axe)).contains(second);
        assertThat(power(first)).isEqualTo(2);
        assertThat(power(second)).isEqualTo(3);
    }

    @Test
    @Rule({"702.6a", "307.1"})
    void equipIsOnlyPossibleWhenASorceryCouldBeCast() {
        scenario.permanent(ALICE, creature(2, 2));
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var axe = scenario.permanent(ALICE, axe());
        scenario.cast(ALICE, scenario.hand(ALICE, instant(new Effect.GainLife(new Selection.You(), Amount.of(1)))));

        assertThatThrownBy(() -> equip(axe)).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule({"301.5c", "704.5n"})
    void anEquipmentStaysWhenItsCreatureLeaves() {
        var bear = scenario.permanent(ALICE, creature(2, 2));
        var axe = scenario.permanent(ALICE, axe());
        attach(axe, bear);
        assertThat(power(bear)).isEqualTo(4);

        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(new Instructions.Plain(List.of(A_CREATURE), List.of(new Effect.Destroy(TARGET))))));
        assertThat(scenario.isOnBattlefield(bear)).isFalse();
        assertThat(scenario.isOnBattlefield(axe)).isTrue();
        assertThat(attachedTo(axe)).isEmpty();
    }

    @Test
    @Rule({"301.5a", "303.4b"})
    void onlyAnEquipmentMakesACreatureEquipped() {
        var cub = scenario.permanent(
                ALICE,
                creature(
                        2,
                        2,
                        new Ability.Static(
                                new Condition.IsEquipped(new Selection.This()),
                                List.of(new Continuous.Modify(new Selection.This(), List.of(PLUS_TWO))))));
        var aura = scenario.permanent(ALICE, aura(CREATURE));
        attach(aura, cub);
        assertThat(power(cub)).isEqualTo(2);

        attach(scenario.permanent(ALICE, equipment()), cub);
        assertThat(power(cub)).isEqualTo(4);
    }

    @Test
    @Rule({"701.3a", "701.3b", "701.3d", "301.5c"})
    void effectsAttachAndUnattachEquipment() {
        var punisher = scenario.permanent(
                ALICE,
                creature(
                        2,
                        2,
                        always(
                                new Selection.This(),
                                new Modification.ForEach(
                                        new Amount.Count(new Objects(
                                                Zone.BATTLEFIELD,
                                                new ObjectFilter.AllOf(List.of(
                                                        EQUIPMENT,
                                                        new ObjectFilter.AttachedTo(new Selection.This()))))),
                                        PLUS_TWO))));
        var own = scenario.permanent(ALICE, equipment());
        var other = scenario.permanent(BOB, equipment());
        var land = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var aura = scenario.permanent(ALICE, aura(CREATURE));
        attach(aura, punisher);
        assertThat(power(punisher)).isEqualTo(2);

        // A land is not an Equipment and cannot be attached; the Equipment of another player can.
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(new Instructions.Plain(
                                List.of(A_CREATURE),
                                List.of(new Effect.Attach(
                                        new Selection.Every(new Objects(Zone.BATTLEFIELD, new ObjectFilter.Any())),
                                        TARGET))))));
        assertThat(attachedTo(own)).contains(punisher);
        assertThat(attachedTo(other)).contains(punisher);
        assertThat(attachedTo(land)).isEmpty();
        assertThat(scenario.find(other).orElseThrow().controller()).isEqualTo(BOB);
        assertThat(power(punisher)).isEqualTo(6);

        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(new Instructions.Plain(
                                List.of(A_CREATURE),
                                List.of(new Effect.Unattach(
                                        permanents(EQUIPMENT, new ObjectFilter.AttachedTo(TARGET))))))));
        assertThat(attachedTo(own)).isEmpty();
        assertThat(attachedTo(other)).isEmpty();
        assertThat(attachedTo(aura)).contains(punisher);
        assertThat(scenario.isOnBattlefield(own)).isTrue();
        assertThat(power(punisher)).isEqualTo(2);
    }

    @Test
    @Rule({"301.5a", "509.3b", "509.3d"})
    void anEquipmentSeesWhatItsCreatureBlocks() {
        var sledge = scenario.permanent(
                BOB,
                equipment(new Ability.Triggered(
                        new EventPattern.AnyOf(List.of(
                                new EventPattern.Block(new Selection.Equipped(), CREATURE),
                                new EventPattern.Block(CREATURE, new Selection.Equipped()))),
                        new Condition.Always(),
                        Instructions.of(new Effect.Destroy(new Selection.Together(List.of(
                                new Selection.Equipped(), new Selection.FromEvent(EventRole.OTHER_CREATURE))))))));
        var attacker = scenario.permanent(ALICE, creature(1, 1));
        var bystander = scenario.permanent(ALICE, creature(1, 1));
        var blocker = scenario.permanent(BOB, creature(0, 5));
        attach(sledge, blocker);
        scenario.attack(attacker, BOB);
        scenario.block(blocker, attacker);

        scenario.passUntil(TurnPart.DECLARE_ATTACKERS);
        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(scenario.isOnBattlefield(attacker)).isFalse();
        assertThat(scenario.isOnBattlefield(blocker)).isFalse();
        assertThat(scenario.isOnBattlefield(bystander)).isTrue();
        assertThat(scenario.isOnBattlefield(sledge)).isTrue();
    }

    /** The second ability resolves after the equipped creature was destroyed, and still knows the other creature. */
    @Test
    @Rule({"509.3d", "608.2h", "609.3"})
    void anAbilityStillKnowsTheOtherCreatureWhenTheEquippedCreatureIsGone() {
        var sledge = scenario.permanent(
                ALICE,
                equipment(new Ability.Triggered(
                        new EventPattern.AnyOf(List.of(
                                new EventPattern.Block(new Selection.Equipped(), CREATURE),
                                new EventPattern.Block(CREATURE, new Selection.Equipped()))),
                        new Condition.Always(),
                        Instructions.of(new Effect.Destroy(new Selection.Together(List.of(
                                new Selection.Equipped(), new Selection.FromEvent(EventRole.OTHER_CREATURE))))))));
        var attacker = scenario.permanent(ALICE, creature(2, 2));
        var first = scenario.permanent(BOB, creature(6, 4));
        var second = scenario.permanent(BOB, creature(3, 3));
        var bystander = scenario.permanent(BOB, creature(1, 1));
        attach(sledge, attacker);
        scenario.attack(attacker, BOB);
        scenario.block(first, attacker);
        scenario.block(second, attacker);

        scenario.passUntil(TurnPart.DECLARE_ATTACKERS);
        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(scenario.isOnBattlefield(attacker)).isFalse();
        assertThat(scenario.isOnBattlefield(first)).isFalse();
        assertThat(scenario.isOnBattlefield(second)).isFalse();
        assertThat(scenario.isOnBattlefield(bystander)).isTrue();
        assertThat(scenario.isOnBattlefield(sledge)).isTrue();
    }

    private static Nature frogmite(int instances) {
        var affinity = new KeywordAbility.Affinity(type(CardType.ARTIFACT));
        return card(
                new PrintedCost.Mana(new ManaCost(List.of(new ManaSymbol.Generic(4)))),
                new TypeLine(Set.of(), Set.of(CardType.ARTIFACT, CardType.CREATURE), Set.of()),
                new Stats.Creature(new PrintedNumber.Fixed(2), new PrintedNumber.Fixed(2)),
                Collections.nCopies(instances, affinity).toArray(WrittenAbility[]::new));
    }

    @Test
    @Rule({"702.41a", "601.2f", "118.7"})
    void affinityReducesTheCostForEachPermanentOfItsController() {
        scenario.permanent(ALICE, artifact());
        scenario.permanent(ALICE, artifact());
        scenario.permanent(BOB, artifact());
        var land = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var frog = scenario.hand(ALICE, frogmite(1));
        assertThatThrownBy(() -> scenario.cast(ALICE, frog)).isInstanceOf(IllegalActionException.class);

        var second = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.resolve(ALICE, frog);
        assertThat(scenario.battlefield(ALICE)).hasSize(5);
        assertThat(scenario.find(land).orElseThrow().object().status().tapped()).isTrue();
        assertThat(scenario.find(second).orElseThrow().object().status().tapped())
                .isTrue();
    }

    @Test
    @Rule({"702.41b", "118.7c"})
    void everyInstanceOfAffinityReducesTheCost() {
        scenario.permanent(ALICE, artifact());
        scenario.permanent(ALICE, artifact());
        scenario.permanent(ALICE, artifact());
        var frog = scenario.hand(ALICE, frogmite(2));

        scenario.resolve(ALICE, frog);
        assertThat(scenario.battlefield(ALICE)).hasSize(4);
    }

    /** "Choose one — Destroy all creatures; or return all creature cards from your graveyard to the battlefield." */
    private static Nature entwined(Cost cost) {
        return entwined(Models.FREE, cost);
    }

    private static Nature entwined(PrintedCost printed, Cost cost) {
        return card(
                printed,
                new TypeLine(Set.of(), Set.of(CardType.INSTANT), Set.of()),
                new Stats.None(),
                new Ability.Spell(new Instructions.Modal(
                        Amount.of(1),
                        List.of(
                                plain(new Effect.Destroy(permanents(CREATURE))),
                                plain(new Effect.Move(
                                        new Selection.Every(
                                                new Objects(new PlayerZone.Graveyard(new Selection.You()), CREATURE)),
                                        new Destination.Battlefield(List.of())))))),
                new KeywordAbility.Entwine(cost));
    }

    @Test
    @Rule({"118.8", "601.2f", "601.2h", "702.42a"})
    void theManaOfACostAndOfAnAdditionalCostIsOnePayment() {
        var spell = entwined(
                new PrintedCost.Mana(new ManaCost(List.of(new ManaSymbol.Generic(3), ManaType.RED))),
                new Cost(List.of(mana(new ManaSymbol.Generic(2), ManaType.RED))));
        scenario.state().updatePlayer(ALICE, player -> player.withMana(Map.of(ManaType.RED, 2, ManaType.COLORLESS, 5)));
        scenario.answer(
                Question.MODES,
                choice -> List.of(choice.options().get(0), choice.options().get(1)));
        // Paid apart, {3}{R} could take both red mana, and {2}{R} could not be paid anymore.
        scenario.answer(Question.MANA, choice -> List.of(choice.options().getLast()));

        scenario.resolve(ALICE, scenario.hand(ALICE, spell));
        assertThat(scenario.asked()).doesNotContain(Question.MANA);
        assertThat(scenario.state().player(ALICE).mana()).isEmpty();
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(1);
    }

    @Test
    @Rule({"702.42a", "702.42b", "601.2b", "601.2f"})
    void entwineChoosesAllModesForItsCostAndFollowsThemInPrintedOrder() {
        scenario.permanent(ALICE, creature(2, 2));
        var land = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.answer(
                Question.MODES,
                choice -> List.of(choice.options().get(1), choice.options().get(0)));

        scenario.resolve(ALICE, scenario.hand(ALICE, entwined(mana(1))));
        // The creature is destroyed, and then returns.
        assertThat(scenario.battlefield(ALICE)).hasSize(2);
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(1);
        assertThat(scenario.find(land).orElseThrow().object().status().tapped()).isTrue();

        // Without the mana for the entwine cost, both modes cannot be chosen.
        var again = scenario.hand(ALICE, entwined(mana(1)));
        assertThatThrownBy(() -> scenario.cast(ALICE, again)).isInstanceOf(IllegalActionException.class);
        scenario.answer(Question.MODES, choice -> List.of(choice.options().getFirst()));
        scenario.resolve(ALICE, again);
        assertThat(scenario.battlefield(ALICE)).hasSize(1);
    }

    @Test
    @Rule({"702.42a", "601.2h"})
    void anEntwineCostCanBeASacrifice() {
        scenario.permanent(ALICE, creature(2, 2));
        var land = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.answer(Question.MODES, choice -> choice.options());

        scenario.resolve(ALICE, scenario.hand(ALICE, entwined(new Cost(List.of(sacrifice(CardType.LAND))))));
        assertThat(scenario.isOnBattlefield(land)).isFalse();
        assertThat(scenario.battlefield(ALICE)).hasSize(1);

        var again = scenario.hand(ALICE, entwined(new Cost(List.of(sacrifice(CardType.LAND)))));
        assertThatThrownBy(() -> scenario.cast(ALICE, again)).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule({"118.8", "601.2f", "608.2k"})
    void anAdditionalCostIsPaidAndItsSacrificeIsRemembered() {
        var blast = card(
                Models.FREE,
                new TypeLine(Set.of(), Set.of(CardType.INSTANT), Set.of()),
                new Stats.None(),
                new AdditionalCost(new Cost(List.of(sacrifice(CardType.ARTIFACT)))),
                new Ability.Spell(Instructions.of(new Effect.GainLife(
                        new Selection.You(), new Amount.StatOf(Stat.MANA_VALUE, new Selection.Sacrificed())))));
        var first = scenario.hand(ALICE, blast);
        assertThatThrownBy(() -> scenario.cast(ALICE, first)).isInstanceOf(IllegalActionException.class);
        assertThat(scenario.find(first).orElseThrow().object().zone()).isEqualTo(Zone.HAND);

        var frog = scenario.permanent(ALICE, frogmite(0));
        scenario.resolve(ALICE, first);
        assertThat(scenario.isOnBattlefield(frog)).isFalse();
        assertThat(scenario.life(ALICE)).isEqualTo(24);
    }

    @Test
    @Rule({"601.2b", "602.2b"})
    void thePlayerChoosesOneOfTheCostsOfAnAbility() {
        var ability = new Ability.Activated(
                new Cost(List.of(new CostComponent.Either(List.of(
                        new Cost(List.of(mana(new ManaSymbol.Generic(1)), new CostComponent.Tap(new Selection.This()))),
                        new Cost(List.of(
                                new CostComponent.PayLife(Amount.of(3)),
                                new CostComponent.Tap(new Selection.This()))))))),
                Instructions.of(new Effect.Draw(new Selection.You(), Amount.of(1))),
                List.of());
        var shard = scenario.permanent(ALICE, artifact(ability));

        // The player chooses before paying: without mana, the first cost cannot be paid, and nothing happens.
        scenario.answer(Question.COST, choice -> List.of(choice.options().getFirst()));
        assertThatThrownBy(() -> scenario.activate(ALICE, shard, ability)).isInstanceOf(IllegalActionException.class);
        assertThat(scenario.find(shard).orElseThrow().object().status().tapped())
                .isFalse();
        scenario.answer(Question.COST, choice -> List.of(choice.options().getLast()));
        scenario.activate(ALICE, shard, ability);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(17);
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(1);
        assertThat(scenario.find(shard).orElseThrow().object().status().tapped())
                .isTrue();

        var other = scenario.permanent(ALICE, artifact(ability));
        var land = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.answer(Question.COST, choice -> {
            assertThat(choice.options()).hasSize(2);
            return List.of(choice.options().getFirst());
        });
        scenario.activate(ALICE, other, ability);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(17);
        assertThat(scenario.find(land).orElseThrow().object().status().tapped()).isTrue();
        assertThat(scenario.find(other).orElseThrow().object().status().tapped())
                .isTrue();
        assertThatThrownBy(() -> scenario.activate(ALICE, other, ability)).isInstanceOf(IllegalActionException.class);
    }
}
