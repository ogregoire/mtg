package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.sorcery;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PastEvent;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** How long players see the cards that are revealed or looked at. */
@Rule("701.20")
class RevealTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.EachPlayer OPPONENTS = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
    private static final Selection.OfObjects THEIR_HAND =
            new Selection.Every(new Objects(new PlayerZone.Hand(OPPONENTS), new ObjectFilter.Any()));

    private final Scenario scenario = new Scenario();
    /** Who saw the watched card at each question that was asked. */
    private final List<List<PlayerId>> seen = new ArrayList<>();

    @Test
    @Rule({"701.20a", "701.20b"})
    void aCardIsRevealedToAllPlayersUntilTheEffectIsComplete() {
        var card = scenario.hand(BOB, creature(1, 1));
        scenario.hand(BOB, creature(2, 2));
        watch(Question.OBJECTS, card);
        resolve(
                new Effect.Reveal(new Selection.You(), THEIR_HAND),
                chooseFrom(new Selection.Revealed()),
                new Effect.GainLife(YOU, one()));
        assertThat(seen).containsExactly(List.of(ALICE, BOB));
        assertThat(viewers(card)).containsExactly(BOB);
        assertThat(scenario.state().zone(Zone.HAND, BOB)).contains(card);
    }

    @Test
    @Rule({"701.20a", "701.20b", "701.20e"})
    void onlyThePlayerWhoLooksSeesTheCard() {
        var top = topOf(BOB);
        watch(Question.OBJECTS, top);
        resolve(new Effect.Look(YOU, topCards()), chooseFrom(new Selection.LookedAt()));
        assertThat(seen).containsExactly(List.of(ALICE));
        assertThat(viewers(top)).isEmpty();
        assertThat(topOf(BOB)).isEqualTo(top);
    }

    @Test
    @Rule({"400.2", "701.20a"})
    void theTopCardOfALibraryIsPlayedRevealed() {
        scenario.permanent(
                BOB,
                enchantment(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.PlayWithRevealed(
                                new Selection.Top(Amount.of(1), new PlayerZone.Library(new Selection.You()))))));
        var top = topOf(BOB);
        assertThat(viewers(top)).containsExactly(ALICE, BOB);
        assertThat(scenario.state().zone(Zone.LIBRARY, BOB).stream().filter(card -> !card.equals(top)))
                .allMatch(card -> viewers(card).isEmpty());
        assertThat(viewers(topOf(ALICE))).isEmpty();
    }

    @Test
    @Rule("701.20c")
    void aRevealedCardCanBeRevealedAgain() {
        var card = scenario.hand(BOB, creature(1, 1));
        scenario.permanent(
                ALICE,
                enchantment(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.PlayWithRevealed(new Selection.Every(
                                new Objects(new PlayerZone.Hand(OPPONENTS), new ObjectFilter.Any()))))));
        assertThat(viewers(card)).containsExactly(ALICE, BOB);
        resolve(new Effect.Reveal(new Selection.You(), THEIR_HAND), new Effect.Reveal(new Selection.You(), THEIR_HAND));
        assertThat(scenario.state().history())
                .extracting(PastEvent::event)
                .filteredOn(GameEvent.Reveal.class::isInstance)
                .hasSize(2);
        assertThat(viewers(card)).containsExactly(ALICE, BOB);
    }

    @Test
    @Rule({"701.20d", "701.24a"})
    void aRevealedCardThatIsShuffledIsANewObjectThatNobodySees() {
        var library = scenario.state().zone(Zone.LIBRARY, BOB);
        var hand = scenario.hand(BOB, creature(1, 1));
        var other = scenario.hand(BOB, creature(2, 2));
        watch(Question.OBJECTS, hand);
        resolve(
                new Effect.Reveal(new Selection.You(), topCards()),
                new Effect.Shuffle(OPPONENTS),
                new Effect.Look(YOU, THEIR_HAND),
                new Effect.Move(new Selection.Revealed(), new PlayerZone.Hand(OPPONENTS)),
                chooseFrom(new Selection.LookedAt()));
        var shuffled = scenario.state().zone(Zone.LIBRARY, BOB);
        assertThat(shuffled).hasSameSizeAs(library).doesNotContainAnyElementsOf(library.subList(0, 2));
        assertThat(shuffled).containsAll(library.subList(2, library.size()));
        assertThat(scenario.state().zone(Zone.HAND, BOB)).containsExactly(hand, other);
        assertThat(seen).containsExactly(List.of(ALICE, BOB));
    }

    @Test
    @Rule({"701.20e", "701.23a", "701.23e"})
    void onlyThePlayerWhoSearchesALibrarySeesIt() {
        var library = scenario.state().zone(Zone.LIBRARY, ALICE);
        watch(Question.SEARCH, library.getLast());
        resolve(
                new Effect.Search(YOU, new PlayerZone.Library(YOU), one(), new ObjectFilter.Any()),
                new Effect.Shuffle(YOU));
        assertThat(seen).containsExactly(List.of(ALICE));
        assertThat(scenario.state().zone(Zone.LIBRARY, ALICE)).hasSameSizeAs(library);
        assertThat(library).allSatisfy(card -> assertThat(viewers(card)).isEmpty());
    }

    @Test
    @Rule({"602.2a", "701.20a"})
    void aCardIsRevealedWhenItsAbilityIsActivatedInTheHand() {
        var ability = new Ability.Activated(
                new Cost(List.of(new CostComponent.Discard(new Selection.This()))),
                new Instructions.Plain(
                        List.of(new Target(one(), new TargetKind.Players(PlayerGroup.ALL))),
                        List.of(new Effect.LoseLife(new Selection.Subject(0), one()))),
                List.of());
        var card = scenario.hand(ALICE, creature(1, 1, ability));
        assertThat(viewers(card)).containsExactly(ALICE);
        watch(Question.TARGETS, card);
        scenario.activate(ALICE, card, ability);
        assertThat(seen).containsExactly(List.of(ALICE, BOB));
    }

    private void resolve(Effect... effects) {
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(effects)));
    }

    private static Effect chooseFrom(Selection.OfObjects among) {
        return new Effect.ChooseCards(YOU, one(), new ObjectFilter.Any(), among);
    }

    private static Selection.OfObjects topCards() {
        return new Selection.Top(Amount.of(2), new PlayerZone.Library(OPPONENTS));
    }

    private static Amount one() {
        return Amount.of(1);
    }

    private ObjectId topOf(PlayerId player) {
        return scenario.state().zone(Zone.LIBRARY, player).getFirst();
    }

    private List<PlayerId> viewers(ObjectId card) {
        return scenario.state().players().stream()
                .filter(player -> scenario.game().canSee(player, card))
                .toList();
    }

    private void watch(Question question, ObjectId card) {
        scenario.answer(question, choice -> {
            seen.add(viewers(card));
            return choice.options().subList(0, 1);
        });
    }
}
