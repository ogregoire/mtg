package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.CardId;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.card.Face;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.ManaUse;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Removed;
import be.imgn.mtg.oracle.effect.SpellPayment;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.Subtype;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Size;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Lands that are Islands while they have a counter, targets in a single graveyard, a copy of the other exiled card, the
 * activated abilities of another creature, and mana that is spent as though it were mana of any color.
 */
class QuicksilverAndHelixTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.Subject FIRST = new Selection.Subject(0);
    private static final Selection.FromEvent THAT_PLAYER = new Selection.FromEvent(EventRole.PLAYER);
    private static final Selection.FromEvent THAT_SPELL = new Selection.FromEvent(EventRole.OBJECT);
    private static final ObjectFilter LAND = new ObjectFilter.OfType(CardType.LAND);
    private static final ObjectFilter ISLAND = new ObjectFilter.OfSubtype(LandType.ISLAND);
    private static final Objects LANDS = new Objects(Zone.BATTLEFIELD, LAND);
    private static final CounterKind FLOOD = CounterKind.Marker.FLOOD;
    private static final Effect GAIN = new Effect.GainLife(YOU, Amount.of(1));

    /** "… that player puts a flood counter on target non-Island land they control of their choice. That land is …". */
    private static final Ability FLOODS = new Ability.Triggered(
            new EventPattern.StepBegins(TurnPart.UPKEEP, new Selection.EachPlayer(PlayerGroup.ALL)),
            new Condition.Always(),
            new Instructions.Plain(
                    List.of(new Target(
                            Amount.of(1),
                            new TargetKind.ChosenBy(
                                    THAT_PLAYER,
                                    new Objects(
                                            Zone.BATTLEFIELD,
                                            new ObjectFilter.AllOf(List.of(
                                                    new ObjectFilter.Not(ISLAND),
                                                    LAND,
                                                    new ObjectFilter.ControlledBy(THAT_PLAYER))))))),
                    List.of(
                            new Effect.PutCounters(FIRST, Amount.of(1), FLOOD),
                            new Effect.Apply(
                                    new Continuous.Modify(
                                            FIRST,
                                            List.of(new Modification.SetBasicLandTypes(Set.of(LandType.ISLAND)))),
                                    new Duration.AsLongAs(
                                            new Condition.Matches(FIRST, new ObjectFilter.WithCounter(FLOOD)))))));

    /**
     * "At the beginning of each end step, if all lands on the battlefield are Islands, remove all flood counters …".
     */
    private static final Ability DRAINS = new Ability.Triggered(
            new EventPattern.StepBegins(TurnPart.END, new Selection.ActivePlayer()),
            new Condition.AllMatch(LANDS, ISLAND),
            Instructions.of(new Effect.RemoveCounters(new Selection.Every(LANDS), new Removed.All(), FLOOD)));

    private static final Ability.Activated EXILE_TWO_SORCERIES = free(new Instructions.Plain(
            List.of(new Target(
                    Amount.of(2),
                    new TargetKind.InSingleZone(
                            new Objects(Zone.GRAVEYARD, new ObjectFilter.OfType(CardType.SORCERY))))),
            List.of(new Effect.Move(FIRST, new Destination.Exile()))));

    /** "Whenever a player casts a card, if it has the same name as one of the cards exiled with this artifact, …". */
    private static final Ability COPIES_THE_OTHER = new Ability.Triggered(
            new EventPattern.SpellCast(ObjectFilter.State.CARD, new Selection.EachPlayer(PlayerGroup.ALL)),
            new Condition.Matches(
                    THAT_SPELL, new ObjectFilter.SharesWith(Characteristic.NAME, new Selection.ExiledWith(THIS))),
            new Instructions.Plain(
                    List.of(new Selection.Chosen(
                            YOU,
                            Amount.of(1),
                            new Objects(
                                    Zone.EXILE,
                                    new ObjectFilter.AllOf(List.of(
                                            new Selection.ExiledWith(THIS),
                                            new ObjectFilter.SharesWith(Characteristic.NAME, THAT_SPELL)))))),
                    List.of(new Effect.May(
                            YOU,
                            List.of(
                                    new Effect.Copy(new Selection.Every(new Objects(
                                            Zone.EXILE,
                                            new ObjectFilter.AllOf(List.of(
                                                    new Selection.ExiledWith(THIS), new ObjectFilter.Other(FIRST)))))),
                                    new Effect.May(
                                            YOU,
                                            List.of(new Effect.Cast(
                                                    YOU,
                                                    new Selection.TheCopy(),
                                                    SpellPayment.WITHOUT_MANA_COST))))))));

    private static final Ability.Activated GAIN_ABILITIES = free(new Instructions.Plain(
            List.of(new Target(
                    Amount.of(1), new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.CREATURE)))),
            List.of(new Effect.Apply(
                    new Continuous.Modify(THIS, List.of(new Modification.GainActivatedAbilities(FIRST))),
                    Duration.Fixed.UNTIL_END_OF_TURN))));

    private static final Ability BLUE_AS_ANY_COLOR = new Ability.Static(
            new Condition.Always(),
            new Continuous.SpendAsAnyColor(
                    YOU, Set.of(ManaType.BLUE), new ManaUse.ActivationCosts(ObjectFilter.self())));

    private final Scenario scenario = new Scenario();

    private static Ability.Activated free(Instructions instructions) {
        return new Ability.Activated(new Cost(List.of()), instructions, List.of());
    }

    private static Ability.Activated costing(ManaSymbol symbol, Effect effect) {
        return new Ability.Activated(
                new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(symbol))))),
                Instructions.of(effect),
                List.of());
    }

    private static Nature sorcery(String name, Effect effect) {
        var face = new Face(
                new Named(name),
                Models.FREE,
                Set.of(),
                new TypeLine(Set.of(), Set.of(CardType.SORCERY), Set.of()),
                new Stats.None(),
                List.of(new Ability.Spell(Instructions.of(effect))));
        return new Nature.Card(new CardId(0), new CardDefinition(new Layout.Normal(face)));
    }

    private static Nature fire() {
        return sorcery("Fire", GAIN);
    }

    private static Nature ice() {
        return sorcery("Ice", new Effect.LoseLife(new Selection.EachPlayer(PlayerGroup.OPPONENTS), Amount.of(2)));
    }

    private ObjectView view(ObjectId id) {
        return scenario.find(id).orElseThrow();
    }

    private Set<Subtype> landTypes(ObjectId land) {
        return view(land).characteristics().types().subtypes();
    }

    private boolean isFlooded(ObjectId land) {
        return view(land).object().counters().containsKey(FLOOD);
    }

    private void tapForMana(ObjectId permanent) {
        var ability = view(permanent)
                .characteristics()
                .abilitiesOf(Ability.Activated.class)
                .findFirst()
                .orElseThrow();
        scenario.activate(ALICE, permanent, ability);
    }

    /** Puts an artifact with the two abilities on the battlefield, and has it exile two sorcery cards of Alice. */
    private ObjectId helixWith(Nature first, Nature second) {
        var helix = scenario.permanent(ALICE, artifact(EXILE_TWO_SORCERIES, COPIES_THE_OTHER));
        scenario.put(Zone.GRAVEYARD, ALICE, first);
        scenario.put(Zone.GRAVEYARD, ALICE, second);
        scenario.activate(ALICE, helix, EXILE_TWO_SORCERIES);
        scenario.resolveStack();
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(2);
        return helix;
    }

    @Test
    @Rule({"109.2", "608.2h"})
    void allObjectsMatchWhenEachOfThemDoesAndWhenThereIsNone() {
        var ifAllIslands =
                free(Instructions.of(new Effect.If(new Condition.AllMatch(LANDS, ISLAND), List.of(GAIN), List.of())));
        var source = scenario.permanent(ALICE, artifact(ifAllIslands));

        scenario.activate(ALICE, source, ifAllIslands);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(21);

        scenario.permanent(BOB, basicLand(LandType.ISLAND));
        scenario.activate(ALICE, source, ifAllIslands);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(22);

        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.activate(ALICE, source, ifAllIslands);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(22);
    }

    @Test
    @Rule({"115.1d", "305.7", "603.3d", "611.2b"})
    void aLandIsAnIslandForAsLongAsItHasTheCounterThatItsControllerPutOnIt() {
        scenario.permanent(ALICE, artifact(FLOODS, DRAINS));
        var mountain = scenario.permanent(ALICE, basicLand(LandType.MOUNTAIN));
        var forest = scenario.permanent(BOB, basicLand(LandType.FOREST));
        var swamp = scenario.permanent(BOB, basicLand(LandType.SWAMP));
        var island = scenario.permanent(BOB, basicLand(LandType.ISLAND));
        var choosers = new ArrayList<PlayerId>();
        var candidates = new ArrayList<List<?>>();
        scenario.answer(Question.TARGETS, choice -> {
            choosers.add(choice.player());
            candidates.add(choice.options());
            return choice.options().subList(0, 1);
        });

        scenario.passUntil(TurnPart.UPKEEP);
        scenario.resolveStack();

        assertThat(choosers).containsExactly(BOB);
        assertThat(candidates).containsExactly(List.of(forest, swamp));
        assertThat(isFlooded(forest)).isTrue();
        assertThat(landTypes(forest)).containsExactly(LandType.ISLAND);
        assertThat(view(forest)
                        .characteristics()
                        .abilitiesOf(Ability.Activated.class)
                        .map(Ability.Activated::instructions))
                .containsExactly(
                        Instructions.of(new Effect.AddMana(YOU, new ProducedMana.Symbols(List.of(ManaType.BLUE)))));
        assertThat(isFlooded(island)).isFalse();

        // Alice has one land that is not an Island, so she has no choice. A Swamp is left at the end of her turn.
        scenario.passUntil(TurnPart.UPKEEP);
        scenario.resolveStack();
        scenario.passUntil(TurnPart.END);
        scenario.resolveStack();
        assertThat(landTypes(mountain)).containsExactly(LandType.ISLAND);
        assertThat(isFlooded(forest)).isTrue();

        // The Forest is an Island now, so Bob can only target the Swamp. Then all lands are Islands: the counters
        // go, and the lands are what they were.
        scenario.passUntil(TurnPart.UPKEEP);
        scenario.resolveStack();
        assertThat(choosers).containsExactly(BOB);
        assertThat(landTypes(swamp)).containsExactly(LandType.ISLAND);
        scenario.passUntil(TurnPart.END);
        scenario.resolveStack();
        assertThat(isFlooded(forest)).isFalse();
        assertThat(isFlooded(mountain)).isFalse();
        assertThat(isFlooded(swamp)).isFalse();
        assertThat(landTypes(forest)).containsExactly(LandType.FOREST);
        assertThat(landTypes(mountain)).containsExactly(LandType.MOUNTAIN);
        assertThat(landTypes(swamp)).containsExactly(LandType.SWAMP);
    }

    @Test
    @Rule({"115.1", "400.1", "601.2c"})
    void targetsFromASingleGraveyardAreAllInTheGraveyardOfOnePlayer() {
        var source = scenario.permanent(ALICE, artifact(EXILE_TWO_SORCERIES));
        scenario.put(Zone.GRAVEYARD, ALICE, fire());
        var first = scenario.put(Zone.GRAVEYARD, BOB, fire());

        assertThatThrownBy(() -> scenario.activate(ALICE, source, EXILE_TWO_SORCERIES))
                .isInstanceOf(IllegalActionException.class);

        var second = scenario.put(Zone.GRAVEYARD, BOB, ice());
        var third = scenario.put(Zone.GRAVEYARD, BOB, ice());
        scenario.put(Zone.GRAVEYARD, BOB, creature(1, 1));
        var candidates = new ArrayList<List<?>>();
        scenario.answer(Question.TARGETS, choice -> {
            candidates.add(choice.options());
            return choice.options().subList(0, 1);
        });
        scenario.activate(ALICE, source, EXILE_TWO_SORCERIES);
        scenario.resolveStack();

        assertThat(candidates).containsExactly(List.of(first, second, third), List.of(second, third));
        assertThat(scenario.size(Zone.EXILE, BOB)).isEqualTo(2);
        assertThat(scenario.find(third)).isPresent();
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(1);
    }

    @Test
    @Rule({"108.2", "608.2g", "707.10", "707.12"})
    void castingACardWithTheNameOfOneExiledCardLetsItsControllerCastACopyOfTheOther() {
        helixWith(fire(), ice());
        scenario.agree(Question.MAY);

        scenario.resolve(ALICE, scenario.hand(ALICE, fire()));

        // The copy of Ice is cast and resolves, then Fire does. The copy is not a card, so it copies nothing.
        assertThat(scenario.life(BOB)).isEqualTo(18);
        assertThat(scenario.life(ALICE)).isEqualTo(21);
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(2);
        assertThat(scenario.size(Zone.STACK, ALICE)).isZero();

        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery("Earth", GAIN)));
        assertThat(scenario.life(BOB)).isEqualTo(18);
        assertThat(scenario.life(ALICE)).isEqualTo(22);
    }

    @Test
    @Rule({"607.3", "707.12"})
    void twoExiledCardsWithTheSameNameGiveOneCopy() {
        helixWith(fire(), fire());
        scenario.agree(Question.MAY);

        scenario.resolve(ALICE, scenario.hand(ALICE, fire()));

        assertThat(scenario.life(ALICE)).isEqualTo(22);
    }

    @Test
    @Rule({"607.2a", "608.2d"})
    void withOnlyOneExiledCardThereIsNoOtherToCopy() {
        var exileOne = free(new Instructions.Plain(
                List.of(new Target(Amount.of(1), new Objects(Zone.GRAVEYARD, new ObjectFilter.Any()))),
                List.of(new Effect.Move(FIRST, new Destination.Exile()))));
        var helix = scenario.permanent(ALICE, artifact(exileOne, COPIES_THE_OTHER));
        scenario.put(Zone.GRAVEYARD, ALICE, fire());
        scenario.activate(ALICE, helix, exileOne);
        scenario.resolveStack();
        scenario.agree(Question.MAY);

        scenario.resolve(ALICE, scenario.hand(ALICE, fire()));

        assertThat(scenario.life(ALICE)).isEqualTo(21);
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);
        // Copying nothing is impossible, so the player is not asked (rule 608.2d).
        assertThat(scenario.asked()).doesNotContain(Question.MAY);
    }

    @Test
    @Rule({"113.3b", "514.2", "611.2c", "613.1f"})
    void aCreatureGainsTheActivatedAbilitiesThatAnotherHasUntilEndOfTurn() {
        var pump = costing(
                ManaType.RED,
                new Effect.Apply(
                        new Continuous.Modify(
                                THIS,
                                List.of(new Modification.AddPowerAndToughness(Size.of(Amount.of(1), Amount.of(0))))),
                        Duration.Fixed.UNTIL_END_OF_TURN));
        var elemental = scenario.permanent(ALICE, creature(3, 4, GAIN_ABILITIES));
        var other = scenario.permanent(BOB, creature(2, 2, pump, KeywordAbility.Simple.FLYING));
        var mountain = scenario.permanent(ALICE, basicLand(LandType.MOUNTAIN));

        scenario.answer(Question.TARGETS, other);
        scenario.activate(ALICE, elemental, GAIN_ABILITIES);
        scenario.resolveStack();
        assertThat(view(elemental).characteristics().abilitiesOf(Ability.Activated.class))
                .containsExactly(GAIN_ABILITIES, pump);
        assertThat(view(elemental).characteristics().has(KeywordAbility.Simple.FLYING))
                .isFalse();

        tapForMana(mountain);
        scenario.activate(ALICE, elemental, pump);
        scenario.resolveStack();
        assertThat(view(elemental).characteristics().power()).hasValue(4);
        assertThat(view(other).characteristics().power()).hasValue(2);

        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(view(elemental).characteristics().abilitiesOf(Ability.Activated.class))
                .containsExactly(GAIN_ABILITIES);
    }

    @Test
    @Rule({"602.1a", "609.4b"})
    void blueManaPaysForAnyColorOfTheActivationCostsOfTheCreatureOnly() {
        var red = costing(ManaType.RED, GAIN);
        var colorless = costing(ManaType.COLORLESS, GAIN);
        var elemental = scenario.permanent(ALICE, creature(3, 4, red, colorless, BLUE_AS_ANY_COLOR));
        var other = scenario.permanent(ALICE, creature(2, 2, red));
        var first = scenario.permanent(ALICE, basicLand(LandType.ISLAND));
        var second = scenario.permanent(ALICE, basicLand(LandType.ISLAND));
        scenario.answer(Question.MANA_ABILITY);

        tapForMana(first);
        scenario.activate(ALICE, elemental, red);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(21);
        assertThat(scenario.state().player(ALICE).mana()).isEmpty();

        tapForMana(second);
        assertThatThrownBy(() -> scenario.activate(ALICE, other, red)).isInstanceOf(IllegalActionException.class);
        assertThatThrownBy(() -> scenario.activate(ALICE, elemental, colorless))
                .isInstanceOf(IllegalActionException.class);
        assertThat(scenario.life(ALICE)).isEqualTo(21);
    }
}
