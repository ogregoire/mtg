package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.sorcery;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Entering;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.effect.TokenName;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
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
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Cards revealed until one of a kind, exchanges of control, and permanents that enter as a copy. */
class LibraryAndControlTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.EachPlayer OPPONENTS = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
    private static final ObjectFilter CREATURE = type(CardType.CREATURE);
    private static final Selection.OfObjects ENTERED = new Selection.FromEvent(EventRole.OBJECT);

    private final Scenario scenario = new Scenario();

    @Test
    @Rule({"401.1", "701.20a", "701.20b"})
    void cardsAreRevealedFromTheTopUntilOneOfTheKind() {
        var below = onTop(ALICE, creature(3, 3));
        var creature = onTop(ALICE, creature(2, 2));
        var second = onTop(ALICE, basicLand(LandType.FOREST));
        var first = onTop(ALICE, basicLand(LandType.ISLAND));
        resolve(
                ALICE,
                revealUntil(YOU, CREATURE),
                new Effect.GainLife(YOU, new Amount.Count(new Selection.Revealed())));
        assertThat(scenario.life(ALICE)).isEqualTo(23);
        assertThat(scenario.state().zone(Zone.LIBRARY, ALICE).subList(0, 4))
                .containsExactly(first, second, creature, below);
    }

    @Test
    @Rule({"401.1", "608.2c"})
    void aLibraryWithoutSuchACardIsRevealedEntirely() {
        resolve(
                ALICE,
                revealUntil(YOU, CREATURE),
                new Effect.GainLife(YOU, new Amount.Count(new Selection.Revealed())));
        assertThat(scenario.life(ALICE)).isEqualTo(40);
    }

    @Test
    @Rule({"110.2a", "401.4", "701.20b"})
    void theCardThatEndsTheRevealingCanBeToldFromTheRest() {
        var plains = scenario.state().zone(Zone.LIBRARY, BOB).getFirst();
        var creature = onTop(BOB, creature(2, 2));
        var land = onTop(BOB, basicLand(LandType.FOREST));
        var library = new PlayerZone.Library(OPPONENTS);
        resolve(
                ALICE,
                revealUntil(OPPONENTS, CREATURE),
                new Effect.Move(
                        new Selection.Every(new Objects(
                                library, new ObjectFilter.AllOf(List.of(CREATURE, new Selection.Revealed())))),
                        new Destination.Battlefield(List.of(new Entering.UnderControlOf(OPPONENTS)))),
                new Effect.Move(
                        new Selection.In(library, new Selection.Revealed()), new Destination.OnBottom(library)));
        assertThat(scenario.battlefield(BOB)).hasSize(1);
        assertThat(scenario.battlefield(ALICE)).isEmpty();
        assertThat(scenario.state().zone(Zone.LIBRARY, BOB))
                .hasSize(21)
                .doesNotContain(creature, land)
                .startsWith(plains);
    }

    @Test
    @Rule({"110.2a", "608.2h", "701.20a"})
    void theControllerOfAPermanentThatWasPutIntoALibraryRevealsAndPuts() {
        scenario.permanent(BOB, creature(1, 1));
        onTop(BOB, creature(3, 3));
        onTop(BOB, basicLand(LandType.FOREST));
        var target = new Selection.Subject(0);
        var controller = new Selection.ControllerOf(target);
        var library = new PlayerZone.Library(controller);
        var staff = Models.instant(new Instructions.Plain(
                List.of(new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, CREATURE))),
                List.of(
                        new Effect.Move(
                                target,
                                new Destination.OnBottom(new PlayerZone.Library(new Selection.OwnerOf(target)))),
                        revealUntil(controller, CREATURE),
                        new Effect.Move(
                                new Selection.Every(new Objects(
                                        library, new ObjectFilter.AllOf(List.of(CREATURE, new Selection.Revealed())))),
                                new Destination.Battlefield(List.of(new Entering.UnderControlOf(controller)))),
                        new Effect.Move(
                                new Selection.In(library, new Selection.Revealed()),
                                new Destination.OnBottom(library)))));
        scenario.resolve(ALICE, scenario.hand(ALICE, staff));
        assertThat(scenario.battlefield(ALICE)).isEmpty();
        assertThat(scenario.battlefield(BOB))
                .hasSize(1)
                .allSatisfy(
                        object -> assertThat(object.characteristics().power()).hasValue(3));
        assertThat(scenario.size(Zone.LIBRARY, BOB)).isEqualTo(22);
    }

    @Test
    @Rule({"108.2b", "111.7", "111.8", "401.4"})
    void aTokenThatWasPutIntoALibraryIsNotACardThatIsRevealed() {
        var token = scenario.permanent(BOB, token());
        onTop(BOB, basicLand(LandType.FOREST));
        var target = new Selection.Subject(0);
        var controller = new Selection.ControllerOf(target);
        var library = new PlayerZone.Library(controller);
        var ordered = new ArrayList<Integer>();
        scenario.answer(Question.OBJECT_ORDER, choice -> {
            ordered.add(choice.options().size());
            return choice.options();
        });
        var staff = Models.instant(new Instructions.Plain(
                List.of(new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, CREATURE))),
                List.of(
                        new Effect.Move(
                                target,
                                new Destination.OnBottom(new PlayerZone.Library(new Selection.OwnerOf(target)))),
                        revealUntil(controller, CREATURE),
                        new Effect.GainLife(YOU, new Amount.Count(new Selection.Revealed())),
                        new Effect.Move(
                                new Selection.Every(new Objects(
                                        library, new ObjectFilter.AllOf(List.of(CREATURE, new Selection.Revealed())))),
                                new Destination.Battlefield(List.of(new Entering.UnderControlOf(controller)))),
                        new Effect.Move(
                                new Selection.In(library, new Selection.Revealed()),
                                new Destination.OnBottom(library)))));
        scenario.resolve(ALICE, scenario.hand(ALICE, staff));
        // The twenty-one cards are revealed and ordered; the token lies below them until it ceases to exist.
        assertThat(scenario.life(ALICE)).isEqualTo(20 + 21);
        assertThat(ordered).containsExactly(21);
        assertThat(scenario.battlefield(BOB)).isEmpty();
        assertThat(scenario.size(Zone.LIBRARY, BOB)).isEqualTo(21);
        assertThat(scenario.find(token)).isEmpty();
    }

    @Test
    @Rule({"108.2b", "111.7", "121.1"})
    void aTokenOnTopOfALibraryIsNotTheCardThatIsDrawn() {
        var token = scenario.permanent(BOB, token());
        var target = new Selection.Subject(0);
        var owner = new Selection.OwnerOf(target);
        var library = new PlayerZone.Library(OPPONENTS);
        var top = new Selection.Top(Amount.of(1), library);
        var spell = Models.instant(new Instructions.Plain(
                List.of(new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, CREATURE))),
                List.of(
                        new Effect.Move(target, new Destination.OnTop(new PlayerZone.Library(owner))),
                        new Effect.GainLife(YOU, new Amount.Count(new Objects(library, CREATURE))),
                        new Effect.Reveal(OPPONENTS, top),
                        new Effect.GainLife(
                                YOU,
                                new Amount.Times(
                                        2,
                                        new Amount.Count(new Objects(
                                                library,
                                                new ObjectFilter.AllOf(List.of(CREATURE, new Selection.Revealed())))))),
                        new Effect.Draw(OPPONENTS, Amount.of(1)))));
        scenario.resolve(ALICE, scenario.hand(ALICE, spell));
        // No creature card is in the library, the top card is a Plains, and that is what Bob draws.
        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(scenario.size(Zone.HAND, BOB)).isEqualTo(1);
        assertThat(scenario.size(Zone.LIBRARY, BOB)).isEqualTo(19);
        assertThat(scenario.find(token)).isEmpty();
    }

    @Test
    @Rule({"607.2a", "701.20b"})
    void theOtherRevealedCardsAreExiledAndCounted() {
        var creature = onTop(ALICE, creature(3, 3));
        onTop(ALICE, basicLand(LandType.FOREST));
        onTop(ALICE, basicLand(LandType.ISLAND));
        var library = new PlayerZone.Library(YOU);
        resolve(
                ALICE,
                revealUntil(YOU, CREATURE),
                new Effect.Move(new Selection.LastRevealed(), new PlayerZone.Hand(YOU)),
                new Effect.Move(
                        new Selection.Every(new Objects(
                                library,
                                new ObjectFilter.AllOf(List.of(
                                        new Selection.Revealed(),
                                        new ObjectFilter.Other(new Selection.LastRevealed()))))),
                        new Destination.Exile()),
                new Effect.LoseLife(YOU, new Amount.Count(new Selection.Exiled())));
        assertThat(scenario.life(ALICE)).isEqualTo(18);
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(2);
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(1);
        assertThat(scenario.size(Zone.LIBRARY, ALICE)).isEqualTo(20);
        assertThat(scenario.state().zone(Zone.LIBRARY, ALICE)).doesNotContain(creature);
    }

    @Test
    @Rule({"608.2c", "701.20a"})
    void noCardEndsARevealingOfALibraryWithoutSuchACard() {
        var before = scenario.size(Zone.LIBRARY, ALICE);
        resolve(
                ALICE,
                revealUntil(YOU, type(CardType.ARTIFACT)),
                new Effect.GainLife(YOU, new Amount.Count(new Selection.Revealed())),
                new Effect.LoseLife(OPPONENTS, new Amount.Count(new Selection.LastRevealed())));
        assertThat(scenario.life(ALICE)).isEqualTo(20 + before);
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }

    @Test
    @Rule({"120.1", "608.2h"})
    void theRevealedCardsOfAKindAreCountedWhileTheyAreInTheLibrary() {
        onTop(ALICE, basicLand(LandType.MOUNTAIN));
        onTop(ALICE, creature(2, 2));
        onTop(ALICE, creature(1, 1));
        var library = new PlayerZone.Library(YOU);
        var land = type(CardType.LAND);
        var nonland = new Amount.Count(new Objects(
                library, new ObjectFilter.AllOf(List.of(new ObjectFilter.Not(land), new Selection.Revealed()))));
        var revealedLand = new Selection.LastRevealed();
        resolve(
                ALICE,
                revealUntil(YOU, land),
                new Effect.If(
                        new Condition.Matches(revealedLand, new ObjectFilter.OfSubtype(LandType.MOUNTAIN)),
                        List.of(new Effect.LoseLife(OPPONENTS, new Amount.Times(2, nonland))),
                        List.of(new Effect.LoseLife(OPPONENTS, nonland))));
        assertThat(scenario.life(BOB)).isEqualTo(16);
    }

    @Test
    @Rule({"110.2a", "608.2d"})
    void aPlayerWhoMayPutACardOntoTheBattlefieldControlsIt() {
        onTop(BOB, creature(2, 2));
        scenario.agree(Question.MAY);
        resolve(
                ALICE,
                new Effect.Reveal(OPPONENTS, new Selection.Top(Amount.of(1), new PlayerZone.Library(OPPONENTS))),
                new Effect.May(
                        OPPONENTS, List.of(new Effect.Move(new Selection.Revealed(), new Destination.Battlefield()))));
        assertThat(scenario.battlefield(BOB)).hasSize(1);
        assertThat(scenario.battlefield(ALICE)).isEmpty();
    }

    @Test
    @Rule({"701.23b", "608.2h"})
    void theFoundCardsAreCountedAfterTheyAreExiled() {
        onTop(ALICE, creature(2, 2));
        onTop(ALICE, creature(1, 1));
        scenario.answer(Question.SEARCH, choice -> choice.options());
        resolve(
                ALICE,
                new Effect.Search(YOU, new PlayerZone.Library(YOU), new Quantity.AnyNumber(), CREATURE),
                new Effect.Move(new Selection.Found(), new Destination.Exile()),
                new Effect.GainLife(YOU, new Amount.Count(new Selection.Found())),
                new Effect.Shuffle(YOU));
        assertThat(scenario.life(ALICE)).isEqualTo(22);
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(2);
    }

    @Test
    @Rule("701.12b")
    void eachPlayerGainsControlOfThePermanentOfTheOther() {
        var mine = scenario.permanent(ALICE, creature(1, 1));
        var theirs = scenario.permanent(BOB, creature(5, 5));
        resolve(ALICE, new Effect.ExchangeControl(Models.permanents(CREATURE)));
        assertThat(scenario.find(mine).orElseThrow().controller()).isEqualTo(BOB);
        assertThat(scenario.find(theirs).orElseThrow().controller()).isEqualTo(ALICE);
    }

    @Test
    @Rule({"701.12a", "701.12b"})
    void nothingIsExchangedWithoutTwoPermanentsOfDifferentPlayers() {
        var mine = scenario.permanent(ALICE, creature(1, 1));
        resolve(ALICE, new Effect.ExchangeControl(Models.permanents(CREATURE)));
        assertThat(scenario.find(mine).orElseThrow().controller()).isEqualTo(ALICE);

        var other = scenario.permanent(ALICE, creature(5, 5));
        resolve(ALICE, new Effect.ExchangeControl(Models.permanents(CREATURE)));
        assertThat(scenario.find(mine).orElseThrow().controller()).isEqualTo(ALICE);
        assertThat(scenario.find(other).orElseThrow().controller()).isEqualTo(ALICE);
    }

    @Test
    @Rule({"101.1", "603.3d", "701.12b"})
    void theControllerOfThePermanentThatEntersChoosesTheTarget() {
        var chooser = new Selection.ControllerOf(ENTERED);
        var kind = new Objects(
                Zone.BATTLEFIELD,
                new ObjectFilter.AllOf(List.of(
                        new ObjectFilter.ControlledBy(new Selection.Except(chooser)),
                        new ObjectFilter.SharesWith(Characteristic.CARD_TYPE, ENTERED))));
        scenario.permanent(
                BOB,
                enchantment(new Ability.Triggered(
                        EventPattern.enters(CREATURE),
                        new Condition.Always(),
                        new Instructions.Plain(
                                List.of(new Target(Amount.of(1), new TargetKind.ChosenBy(chooser, kind))),
                                List.of(new Effect.ExchangeControl(
                                        new Selection.Together(List.of(ENTERED, new Selection.Subject(0)))))))));
        var big = scenario.permanent(BOB, creature(5, 5));
        var other = scenario.permanent(BOB, creature(3, 3));
        scenario.permanent(BOB, artifact());
        scenario.permanent(ALICE, creature(1, 1));
        var choosers = new ArrayList<PlayerId>();
        scenario.answer(Question.TARGETS, choice -> {
            choosers.add(choice.player());
            assertThat(List.<Object>copyOf(choice.options())).containsExactly(big, other);
            return List.of(big);
        });
        var small = scenario.hand(ALICE, Models.card(Models.FREE, creatureTypes(), creatureStats()));
        scenario.resolve(ALICE, small);
        assertThat(choosers).containsExactly(ALICE);
        assertThat(scenario.find(big).orElseThrow().controller()).isEqualTo(ALICE);
        assertThat(scenario.battlefield(BOB))
                .filteredOn(object -> object.characteristics().is(CardType.CREATURE))
                .hasSize(2)
                .anySatisfy(
                        object -> assertThat(object.characteristics().power()).hasValue(4));
    }

    @Test
    @Rule({"707.2", "707.5"})
    void aPermanentEntersAsACopyOfTheChosenObject() {
        var original = scenario.permanent(
                BOB,
                Models.card(
                        Models.FREE,
                        artifactCreature(),
                        creatureStats(),
                        new Ability.Static(
                                new Condition.Always(),
                                new Continuous.Replace(
                                        EventPattern.enters(ObjectFilter.self()),
                                        new Replacement.EnterTapped(),
                                        Uses.ALWAYS))));
        scenario.agree(Question.MAY);
        scenario.resolve(ALICE, scenario.hand(ALICE, copier()));
        var copies = scenario.battlefield(ALICE);
        assertThat(copies).hasSize(1);
        var copy = copies.getFirst();
        assertThat(copy.characteristics().is(CardType.CREATURE)).isTrue();
        assertThat(copy.characteristics().power()).hasValue(4);
        assertThat(copy.object().status().tapped()).isTrue();
        assertThat(copy.characteristics().abilities())
                .hasSameSizeAs(
                        scenario.find(original).orElseThrow().characteristics().abilities());
        assertThat(scenario.find(original).orElseThrow().object().status().tapped())
                .isFalse();
    }

    @Test
    @Rule({"614.12a", "707.5"})
    void aPlayerWhoDoesNotWantACopyGetsThePermanentItself() {
        scenario.permanent(BOB, artifact());
        scenario.resolve(ALICE, scenario.hand(ALICE, copier()));
        assertThat(scenario.battlefield(ALICE))
                .hasSize(1)
                .allSatisfy(object ->
                        assertThat(object.characteristics().abilities()).hasSize(1));
        assertThat(scenario.asked()).contains(Question.MAY).doesNotContain(Question.OBJECTS);
    }

    @Test
    @Rule({"707.5", "608.2d"})
    void withNothingToCopyThePermanentEntersAsItselfAndThePlayerIsNotAsked() {
        scenario.permanent(BOB, creature(2, 2));
        scenario.agree(Question.MAY);
        scenario.resolve(ALICE, scenario.hand(ALICE, copier()));
        assertThat(scenario.battlefield(ALICE))
                .hasSize(1)
                .allSatisfy(object ->
                        assertThat(object.characteristics().abilities()).hasSize(1));
        assertThat(scenario.asked()).doesNotContain(Question.MAY, Question.OBJECTS);
    }

    @Test
    @Rule({"707.2", "707.5"})
    void aCopyOfACopyIsWhatTheFirstOneCopied() {
        scenario.permanent(BOB, Models.card(Models.FREE, artifactCreature(), creatureStats()));
        scenario.agree(Question.MAY);
        scenario.resolve(ALICE, scenario.hand(ALICE, copier()));
        var first = scenario.battlefield(ALICE).getFirst().id();
        scenario.answer(
                Question.OBJECTS,
                choice -> choice.options().stream()
                        .filter(option ->
                                option instanceof ObjectView view && view.id().equals(first))
                        .toList());
        scenario.resolve(ALICE, scenario.hand(ALICE, copier()));
        assertThat(scenario.battlefield(ALICE))
                .hasSize(2)
                .allSatisfy(
                        object -> assertThat(object.characteristics().power()).hasValue(4));
    }

    private static Nature copier() {
        return artifact(new Ability.Static(
                new Condition.Always(),
                new Continuous.Replace(
                        EventPattern.enters(ObjectFilter.self()),
                        new Replacement.May(
                                YOU,
                                new Replacement.EnterAsCopy(new Selection.Chosen(
                                        YOU, Amount.of(1), new Objects(Zone.BATTLEFIELD, type(CardType.ARTIFACT))))),
                        Uses.ALWAYS)));
    }

    private static Nature token() {
        return new Nature.Token(new TokenDefinition(
                new TokenName.FromSubtypes(),
                Set.of(),
                new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(CreatureType.SOLDIER)),
                new Stats.Creature(new PrintedNumber.Fixed(1), new PrintedNumber.Fixed(1)),
                List.of()));
    }

    private static TypeLine artifactCreature() {
        return new TypeLine(Set.of(), Set.of(CardType.ARTIFACT, CardType.CREATURE), Set.of());
    }

    private static TypeLine creatureTypes() {
        return new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of());
    }

    private static Stats creatureStats() {
        return new Stats.Creature(new PrintedNumber.Fixed(4), new PrintedNumber.Fixed(4));
    }

    private static Effect revealUntil(Selection.OfPlayers players, ObjectFilter card) {
        return new Effect.Reveal(players, new Selection.TopUntil(new PlayerZone.Library(players), card));
    }

    private void resolve(PlayerId player, Effect... effects) {
        scenario.resolve(player, scenario.hand(player, sorcery(effects)));
    }

    private ObjectId onTop(PlayerId player, Nature nature) {
        var card = scenario.state().create(nature, player, player, Zone.LIBRARY);
        scenario.state().putFirst(card);
        return card.id();
    }
}
