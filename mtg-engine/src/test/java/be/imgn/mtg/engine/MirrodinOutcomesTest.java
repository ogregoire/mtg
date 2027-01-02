package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.card;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.land;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Removed;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.effect.TokenName;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.select.Discarded;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Sacrificable;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * What instructions ask about what they did, costs that a player must pay, and the other elements that the last cards
 * of Mirrodin brought.
 */
class MirrodinOutcomesTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.OfPlayers OPPONENTS = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
    private static final ObjectFilter ARTIFACT = type(CardType.ARTIFACT);
    private static final ObjectFilter CREATURE = type(CardType.CREATURE);
    private static final Selection.Subject TARGET = new Selection.Subject(0);

    private final Scenario scenario = new Scenario();

    private static Cost mana(ManaSymbol... symbols) {
        return new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(symbols)))));
    }

    private static Effect gainLife(int amount) {
        return new Effect.GainLife(YOU, Amount.of(amount));
    }

    private static TokenDefinition token(PrintedNumber power, PrintedNumber toughness) {
        return new TokenDefinition(
                new TokenName.FromSubtypes(),
                Set.of(Color.RED),
                new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(CreatureType.ELEMENTAL)),
                new Stats.Creature(power, toughness),
                List.of());
    }

    private List<ObjectView> tokens() {
        return scenario.battlefield(ALICE).stream()
                .filter(object -> object.characteristics().types().subtypes().contains(CreatureType.ELEMENTAL))
                .toList();
    }

    private void forests(int count) {
        for (var i = 0; i < count; i++) {
            scenario.permanent(ALICE, basicLand(LandType.FOREST));
        }
    }

    private void equip(ObjectId equipment) {
        var action = scenario.game().actions().stream()
                .filter(PlayerAction.Activate.class::isInstance)
                .map(PlayerAction.Activate.class::cast)
                .filter(activate -> activate.object().equals(equipment))
                .findFirst()
                .orElseThrow();
        scenario.game().act(ALICE, action);
        scenario.resolveStack();
    }

    private ObjectId sword() {
        return scenario.permanent(
                ALICE,
                card(
                        Models.FREE,
                        new TypeLine(Set.of(), Set.of(CardType.ARTIFACT), Set.of(ArtifactType.EQUIPMENT)),
                        new Stats.None(),
                        new KeywordAbility.Equip(mana(new ManaSymbol.Generic(2)))));
    }

    @Test
    @Rule({"118.7a", "602.2b", "702.6a"})
    void equipCostsLessForThePlayerWhoPaysLess() {
        var bear = scenario.permanent(
                ALICE,
                creature(
                        2,
                        2,
                        new Ability.Static(
                                new Condition.Always(),
                                List.of(new Continuous.EquipCostLess(
                                        YOU, new ManaCost(List.of(new ManaSymbol.Generic(1))))))));
        forests(1);
        var sword = sword();

        equip(sword);
        assertThat(scenario.find(sword).orElseThrow().object().status().attachedTo())
                .contains(bear);
    }

    @Test
    @Rule({"118.3", "702.6a"})
    void equipCostsWhatIsPrintedWithoutSuchAnEffect() {
        scenario.permanent(ALICE, creature(2, 2));
        forests(1);
        var sword = sword();

        assertThatThrownBy(() -> equip(sword)).isInstanceOf(IllegalActionException.class);
    }

    private static Effect sacrificeOrLose() {
        var artifact = new Selection.Chosen(YOU, Amount.of(1), new Objects(Zone.BATTLEFIELD, ARTIFACT));
        return new Effect.If(
                new Condition.Unless(
                        new Condition.MustPay(YOU, new Cost(List.of(new CostComponent.Sacrifice(artifact))))),
                List.of(new Effect.LoseLife(YOU, Amount.of(4))),
                List.of());
    }

    @Test
    @Rule({"118.3", "118.12"})
    void aPlayerWhoCanPayACostThatIsToldMustPayIt() {
        var artifact = scenario.permanent(ALICE, artifact());

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(sacrificeOrLose())));
        assertThat(scenario.isOnBattlefield(artifact)).isFalse();
        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(scenario.asked()).doesNotContain(Question.PAY);
    }

    @Test
    @Rule({"118.3", "118.12"})
    void whatFollowsIfYouCantHappensWhenTheCostCantBePaid() {
        scenario.permanent(BOB, artifact());

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(sacrificeOrLose())));
        assertThat(scenario.life(ALICE)).isEqualTo(16);
    }

    @Test
    @Rule({"118.3", "701.13a"})
    void exilingTheTopCardsOfALibraryIsACostThatNeedsThatManyCards() {
        var ability = new Ability.Activated(
                new Cost(List.of(
                        new CostComponent.Exile(new Selection.Top(Amount.of(10), new PlayerZone.Library(YOU))))),
                Instructions.of(gainLife(1)),
                List.of());
        var beast = scenario.permanent(ALICE, creature(4, 5, ability));

        scenario.activate(ALICE, beast, ability);
        scenario.resolveStack();
        assertThat(scenario.size(Zone.LIBRARY, ALICE)).isEqualTo(10);
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(10);
        assertThat(scenario.life(ALICE)).isEqualTo(21);

        scenario.state().create(basicLand(LandType.PLAINS), ALICE, ALICE, Zone.GRAVEYARD);
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.Mill(YOU, Amount.of(1)))));
        assertThatThrownBy(() -> scenario.activate(ALICE, beast, ability)).isInstanceOf(IllegalActionException.class);
        assertThat(scenario.size(Zone.LIBRARY, ALICE)).isEqualTo(9);
    }

    @Test
    @Rule({"107.3c", "111.3", "608.2h"})
    void aTokenIsCreatedWithTheSizeThatXIsThen() {
        scenario.hand(ALICE, basicLand(LandType.PLAINS));
        scenario.hand(ALICE, basicLand(LandType.PLAINS));
        var hand = new Amount.Count(new Objects(new PlayerZone.Hand(YOU), new ObjectFilter.Any()));
        var create = new Effect.CreateTokens(
                YOU, Amount.of(1), token(new PrintedNumber.Variable(), new PrintedNumber.Variable()));

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.WhereX(hand, List.of(create)))));
        assertThat(tokens()).hasSize(1);
        assertThat(tokens().getFirst().characteristics().power()).hasValue(2);

        // The size does not follow the hand afterwards: it is the number that was counted.
        scenario.hand(ALICE, basicLand(LandType.PLAINS));
        assertThat(tokens().getFirst().characteristics().toughness()).hasValue(2);
    }

    @Test
    @Rule({"111.1", "122.1", "603.7c", "608.2c"})
    void thatManyTokensAreCreatedAsCountersWereRemovedAndTheyAreExiledLater() {
        var coils = scenario.permanent(ALICE, artifact());
        var artifacts = permanents(ARTIFACT);
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE, instant(new Effect.PutCounters(artifacts, Amount.of(5), CounterKind.Marker.CHARGE))));
        var later = new Ability.Triggered(
                new EventPattern.StepBegins(TurnPart.END, new Selection.ActivePlayer()),
                new Condition.Always(),
                Instructions.of(new Effect.Move(TARGET, new Destination.Exile())));
        var instructions = new Instructions.Plain(
                List.of(new Selection.Created()),
                List.of(
                        new Effect.RemoveCounters(artifacts, new Removed.All(), CounterKind.Marker.CHARGE),
                        new Effect.CreateTokens(
                                YOU,
                                new Amount.RemovedCounters(),
                                token(new PrintedNumber.Fixed(3), new PrintedNumber.Fixed(1))),
                        new Effect.Delay(later, new Duration.None())));

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(instructions)));
        assertThat(scenario.find(coils).orElseThrow().object().counters()).isEmpty();
        assertThat(tokens()).hasSize(5);

        scenario.passUntil(TurnPart.END);
        scenario.resolveStack();
        assertThat(tokens()).isEmpty();
    }

    private static Ability.Triggered whenCastFromHand() {
        return new Ability.Triggered(
                new EventPattern.Enters(ObjectFilter.self()),
                new Condition.Cast(YOU, THIS, new PlayerZone.Hand(YOU)),
                Instructions.of(gainLife(3)));
    }

    @Test
    @Rule({"400.7d", "601.2a", "603.4"})
    void aPermanentKnowsThatItWasCastFromAHand() {
        forests(2);

        scenario.resolve(ALICE, scenario.hand(ALICE, creature(6, 6, whenCastFromHand())));
        assertThat(scenario.life(ALICE)).isEqualTo(23);
    }

    @Test
    @Rule({"400.7d", "603.4"})
    void aPermanentThatAnEffectPutOntoTheBattlefieldWasNotCast() {
        var demon = scenario.hand(ALICE, creature(6, 6, whenCastFromHand()));
        var fromHand = new Selection.Chosen(YOU, Amount.of(1), new Objects(new PlayerZone.Hand(YOU), CREATURE));

        scenario.resolve(
                ALICE, scenario.hand(ALICE, instant(new Effect.Move(fromHand, new Destination.Battlefield()))));
        assertThat(scenario.state().object(demon)).isEmpty();
        assertThat(scenario.battlefield(ALICE)).hasSize(1);
        assertThat(scenario.life(ALICE)).isEqualTo(20);
    }

    private static Effect[] discardAndGain() {
        return new Effect[] {
            new Effect.Discard(YOU, new Discarded.CardsOfChoice(Amount.of(1))),
            new Effect.If(
                    new Condition.Happened(new EventPattern.Discard(YOU, ARTIFACT), Period.THIS_WAY),
                    List.of(gainLife(2)),
                    List.of())
        };
    }

    @Test
    @Rule({"608.2c", "608.2i"})
    void whatHappenedThisWayIsWhatTheseInstructionsDid() {
        var spell = scenario.hand(ALICE, instant(discardAndGain()));
        scenario.hand(ALICE, artifact());

        scenario.resolve(ALICE, spell);
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(2);
        assertThat(scenario.life(ALICE)).isEqualTo(22);

        // The artifact card that the first spell discarded was not discarded by the second one.
        var again = scenario.hand(ALICE, instant(discardAndGain()));
        scenario.hand(ALICE, basicLand(LandType.PLAINS));
        scenario.resolve(ALICE, again);
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(4);
        assertThat(scenario.life(ALICE)).isEqualTo(22);
    }

    @Test
    @Rule({"603.2", "701.24a"})
    void aShuffleThatASpellCausesTriggersAnAbility() {
        scenario.permanent(
                ALICE,
                artifact(new Ability.Triggered(
                        new EventPattern.CausedBy(
                                new EventPattern.Shuffle(new Selection.EachPlayer(PlayerGroup.ALL)),
                                new ObjectFilter.Any()),
                        new Condition.Always(),
                        Instructions.of(new Effect.DealDamage(
                                THIS, Amount.of(2), new Selection.FromEvent(EventRole.PLAYER))))));

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.Shuffle(OPPONENTS))));
        scenario.resolveStack();
        assertThat(scenario.life(BOB)).isEqualTo(18);
        assertThat(scenario.life(ALICE)).isEqualTo(20);
    }

    @Test
    @Rule({"608.2h", "701.21a"})
    void whatInstructionsHadAPlayerSacrificeIsKnownAsItLastWas() {
        var bear = scenario.permanent(ALICE, creature(3, 3));

        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(
                                new Effect.Sacrifice(YOU, new Sacrificable.PermanentsOfChoice(Amount.of(1), CREATURE)),
                                new Effect.DealDamage(
                                        THIS, new Amount.StatOf(Stat.POWER, new Selection.Sacrificed()), OPPONENTS))));
        assertThat(scenario.isOnBattlefield(bear)).isFalse();
        assertThat(scenario.life(BOB)).isEqualTo(17);
    }

    @Test
    @Rule({"608.2d", "702.16a"})
    void protectionFromTheColorOfYourChoiceIsFromTheColorThatWasChosen() {
        var bear = scenario.permanent(ALICE, creature(2, 2));
        var creatures = permanents(CREATURE);
        var fromArtifacts = List.<Effect>of(protection(creatures, ARTIFACT));
        var fromColor = List.of(
                new Effect.ChooseColor(YOU),
                protection(creatures, new ObjectFilter.OfColor(new ColorChoice.ChosenColor())));
        scenario.answer(Question.OPTION, fromColor);
        scenario.answer(Question.COLOR, Color.RED);

        scenario.resolve(
                ALICE, scenario.hand(ALICE, instant(new Effect.ChooseOne(YOU, List.of(fromArtifacts, fromColor)))));
        assertThat(scenario.find(bear).orElseThrow().characteristics().keywords(KeywordAbility.Protection.class))
                .containsExactly(new KeywordAbility.Protection(new ObjectFilter.OfColor(Color.RED)));
    }

    private static Effect protection(Selection.OfObjects objects, ObjectFilter quality) {
        return new Effect.Apply(
                new Continuous.Modify(
                        objects, List.of(new Modification.GainAbility(new KeywordAbility.Protection(quality)))),
                Duration.Fixed.UNTIL_END_OF_TURN);
    }

    @Test
    @Rule({"107.3f", "118.12"})
    void theControllerChoosesXWhenAnEffectAsksToPayIt() {
        forests(2);
        scenario.agree(Question.PAY);
        scenario.setNumber(2);
        var paid = new Effect.If(
                new Condition.Pays(YOU, mana(ManaSymbol.Special.X)),
                List.of(new Effect.GainLife(YOU, new Amount.X())),
                List.of());

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(paid)));
        assertThat(scenario.life(ALICE)).isEqualTo(22);
        assertThat(scenario.battlefield(ALICE))
                .allMatch(land -> land.object().status().tapped());
    }

    private static Effect discardTwoUnlessArtifact() {
        var artifact =
                new Selection.Chosen(OPPONENTS, Amount.of(1), new Objects(new PlayerZone.Hand(OPPONENTS), ARTIFACT));
        return new Effect.If(
                new Condition.Unless(
                        new Condition.Pays(OPPONENTS, new Cost(List.of(new CostComponent.Discard(artifact))))),
                List.of(new Effect.Discard(OPPONENTS, new Discarded.CardsOfChoice(Amount.of(2)))),
                List.of());
    }

    @Test
    @Rule("118.12a")
    void anotherPlayerMayDiscardACardOfAKindInstead() {
        scenario.hand(BOB, basicLand(LandType.PLAINS));
        scenario.hand(BOB, basicLand(LandType.PLAINS));
        var artifact = scenario.hand(BOB, artifact());
        scenario.agree(Question.PAY);

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(discardTwoUnlessArtifact())));
        assertThat(scenario.state().object(artifact)).isEmpty();
        assertThat(scenario.size(Zone.HAND, BOB)).isEqualTo(2);
    }

    @Test
    @Rule("118.12a")
    void aPlayerWithoutSuchACardIsNotAsked() {
        scenario.hand(BOB, basicLand(LandType.PLAINS));
        scenario.hand(BOB, basicLand(LandType.PLAINS));
        scenario.hand(BOB, basicLand(LandType.PLAINS));
        scenario.agree(Question.PAY);

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(discardTwoUnlessArtifact())));
        assertThat(scenario.size(Zone.HAND, BOB)).isEqualTo(1);
    }

    private static Instructions destroyAndBurn() {
        return new Instructions.Plain(
                List.of(new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, type(CardType.LAND)))),
                List.of(
                        new Effect.Destroy(TARGET),
                        new Effect.If(
                                new Condition.Matches(
                                        TARGET, new ObjectFilter.Not(new ObjectFilter.OfSupertype(Supertype.BASIC))),
                                List.of(new Effect.DealDamage(THIS, Amount.of(2), new Selection.ControllerOf(TARGET))),
                                List.of())));
    }

    @Test
    @Rule("608.2h")
    void aConditionAboutADestroyedPermanentUsesWhatItLastWas() {
        var nonbasic = scenario.permanent(BOB, land(Set.of(), Set.of(LandType.FOREST)));
        scenario.answer(Question.TARGETS, nonbasic);

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(destroyAndBurn())));
        assertThat(scenario.isOnBattlefield(nonbasic)).isFalse();
        assertThat(scenario.life(BOB)).isEqualTo(18);
    }

    @Test
    @Rule("608.2h")
    void aBasicLandThatWasDestroyedWasNotNonbasic() {
        var basic = scenario.permanent(BOB, basicLand(LandType.FOREST));
        scenario.answer(Question.TARGETS, basic);

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(destroyAndBurn())));
        assertThat(scenario.isOnBattlefield(basic)).isFalse();
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }
}
