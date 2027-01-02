package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.sorcery;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Choice;
import be.imgn.mtg.engine.game.Outcome;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnReference;
import be.imgn.mtg.oracle.select.Discarded;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A player who controls another player during a turn of that player. */
@Rule("724")
class PlayerControlTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final PlayerId CAROL = Scenario.CAROL;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.EachPlayer OPPONENTS = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
    private static final int FULL_HAND = 8;

    private final Scenario scenario = new Scenario();
    /** For each choice that was watched: whose choice it was, then who made it. */
    private final List<List<PlayerId>> deciders = new ArrayList<>();

    @Test
    @Rule({"724.1", "724.5"})
    void aPlayerIsControlledDuringTheirWholeNextTurnAndNoLonger() {
        for (var i = 0; i < FULL_HAND; i++) {
            scenario.hand(BOB, creature(1, 1));
        }
        watch(Question.DISCARD);
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(control(YOU, OPPONENTS))));

        assertThat(scenario.game().decider(BOB)).isEqualTo(BOB);
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(scenario.game().decider(BOB)).isEqualTo(ALICE);
        scenario.passUntil(TurnPart.END);
        assertThat(scenario.game().decider(BOB)).isEqualTo(ALICE);
        assertThat(deciders).isEmpty();

        // Bob discards in the cleanup step, which is still in the turn.
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(deciders).containsExactly(List.of(BOB, ALICE));
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(ALICE);
        assertThat(scenario.game().decider(BOB)).isEqualTo(BOB);

        // The effect was for one turn: Bob decides during the turn that he takes after it.
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(scenario.game().decider(BOB)).isEqualTo(BOB);
    }

    @Test
    @Rule({"115.1", "724.1"})
    void theTargetIsThePlayerWhoIsControlled() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        three.answer(Question.TARGETS, CAROL);
        var spell = new Instructions.Plain(
                List.of(new Target(Amount.of(1), new TargetKind.Players(PlayerGroup.ALL))),
                List.of(control(YOU, new Selection.Subject(0))));
        three.resolve(ALICE, three.hand(ALICE, instant(spell)));

        three.passUntil(TurnPart.UPKEEP);
        assertThat(three.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(three.game().decider(BOB)).isEqualTo(BOB);
        three.passUntil(TurnPart.UPKEEP);
        assertThat(three.state().turn().activePlayer()).isEqualTo(CAROL);
        assertThat(three.game().decider(CAROL)).isEqualTo(ALICE);
    }

    @Test
    @Rule("724.1a")
    void theEffectThatWasCreatedLastIsTheOneThatWorks() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        // Alice is to control Bob and Carol, and then Carol is to control Alice and Bob.
        three.resolve(ALICE, three.hand(ALICE, sorcery(control(YOU, OPPONENTS))));
        three.game().act(ALICE, new PlayerAction.Pass());
        three.game().act(BOB, new PlayerAction.Pass());
        three.cast(CAROL, three.hand(CAROL, instant(control(YOU, OPPONENTS))));
        three.resolveStack();

        three.passUntil(TurnPart.UPKEEP);
        assertThat(three.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(three.game().decider(BOB)).isEqualTo(CAROL);
        three.passUntil(TurnPart.UPKEEP);
        assertThat(three.state().turn().activePlayer()).isEqualTo(CAROL);
        assertThat(three.game().decider(CAROL)).isEqualTo(ALICE);
        assertThat(three.game().decider(BOB)).isEqualTo(BOB);
        three.passUntil(TurnPart.UPKEEP);
        assertThat(three.state().turn().activePlayer()).isEqualTo(ALICE);
        assertThat(three.game().decider(ALICE)).isEqualTo(CAROL);
    }

    @Test
    @Rule({"500.7", "724.1", "724.1b"})
    void theEffectWaitsForTheNextTurnThatThePlayerTakes() {
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        sorcery(new Effect.TakeExtraTurn(YOU, new TurnReference.ThisTurn()), control(YOU, OPPONENTS))));

        // The next turn is the extra turn of Alice, during which the effect on Bob waits.
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(ALICE);
        assertThat(scenario.game().decider(BOB)).isEqualTo(BOB);
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(scenario.game().decider(BOB)).isEqualTo(ALICE);
    }

    @Test
    @Rule({"724.1", "724.1b"})
    void anEffectThatIsCreatedDuringTheTurnOfThePlayerWaitsForTheirNextOne() {
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        scenario.game().act(BOB, new PlayerAction.Pass());
        scenario.cast(ALICE, scenario.hand(ALICE, instant(control(YOU, OPPONENTS))));
        scenario.resolveStack();

        assertThat(scenario.game().decider(BOB)).isEqualTo(BOB);
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(ALICE);
        assertThat(scenario.game().decider(BOB)).isEqualTo(BOB);
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(scenario.game().decider(BOB)).isEqualTo(ALICE);
    }

    @Test
    @Rule({"117.1", "724.3"})
    void theControlledPlayerIsStillTheActivePlayerAndControlsTheirObjects() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        controlBobDuringHisTurn();

        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(scenario.game().priority()).contains(BOB);
        assertThat(scenario.find(bear).orElseThrow().controller()).isEqualTo(BOB);
        assertThat(scenario.battlefield(ALICE)).isEmpty();
    }

    @Test
    @Rule({"400.2", "724.4"})
    void theControllerSeesTheHandOfTheControlledPlayerDuringThatTurnOnly() {
        var card = scenario.hand(BOB, creature(1, 1));
        var own = scenario.hand(ALICE, creature(1, 1));
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(control(YOU, OPPONENTS))));
        assertThat(viewers(card)).containsExactly(BOB);

        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(viewers(card)).containsExactly(ALICE, BOB);
        // Control goes one way: Bob does not see what Alice sees.
        assertThat(viewers(own)).containsExactly(ALICE);

        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(viewers(card)).containsExactly(BOB);
    }

    @Test
    @Rule({"701.20e", "724.4"})
    void theControllerSeesTheCardsThatTheControlledPlayerLooksAt() {
        controlBobDuringHisTurn();
        scenario.passUntil(TurnPart.PRECOMBAT_MAIN);
        var top = scenario.state().zone(Zone.LIBRARY, BOB).getFirst();
        var seen = new ArrayList<List<PlayerId>>();
        scenario.answer(Question.OBJECTS, choice -> {
            seen.add(viewers(top));
            return choice.options().subList(0, 1);
        });
        var cards = new Selection.Top(Amount.of(2), new PlayerZone.Library(YOU));
        scenario.resolve(
                BOB,
                scenario.hand(
                        BOB,
                        sorcery(
                                new Effect.Look(YOU, cards),
                                new Effect.ChooseCards(
                                        YOU, Amount.of(1), new ObjectFilter.Any(), new Selection.LookedAt()))));

        assertThat(seen).containsExactly(List.of(ALICE, BOB));
        assertThat(viewers(top)).isEmpty();
    }

    @Test
    @Rule({"608.2d", "724.5"})
    void theControllerMakesTheChoicesOfTheControlledPlayer() {
        scenario.hand(BOB, creature(1, 1));
        scenario.hand(BOB, creature(2, 2));
        controlBobDuringHisTurn();
        scenario.passUntil(TurnPart.PRECOMBAT_MAIN);
        watch(Question.DISCARD);

        scenario.resolve(BOB, scenario.hand(BOB, sorcery(discardOne())));

        assertThat(deciders).containsExactly(List.of(BOB, ALICE));
    }

    @Test
    @Rule({"117.1", "601.2g", "724.5", "724.5a"})
    void theControllerPaysWithTheResourcesOfTheControlledPlayerOnly() {
        var theirs = List.of(
                scenario.permanent(BOB, basicLand(LandType.FOREST)),
                scenario.permanent(BOB, basicLand(LandType.FOREST)));
        var ownCard = scenario.hand(ALICE, creature(1, 1));
        var card = scenario.hand(BOB, creature(2, 2));
        controlBobDuringHisTurn();
        var own = List.of(
                scenario.permanent(ALICE, basicLand(LandType.FOREST)),
                scenario.permanent(ALICE, basicLand(LandType.FOREST)));
        scenario.passUntil(TurnPart.PRECOMBAT_MAIN);
        var offered = new ArrayList<Object>();
        scenario.answer(Question.MANA_ABILITY, choice -> {
            record(choice);
            offered.addAll(choice.options());
            return choice.options().subList(0, Math.min(1, choice.options().size()));
        });

        // With the priority of Bob, Alice can cast the cards of Bob and not her own.
        assertThat(scenario.game().actions())
                .contains(new PlayerAction.Cast(card))
                .doesNotContain(new PlayerAction.Cast(ownCard));
        scenario.cast(BOB, card);

        assertThat(deciders).isNotEmpty().containsOnly(List.of(BOB, ALICE));
        assertThat(offered)
                .isNotEmpty()
                .allSatisfy(option -> assertThat(option)
                        .isInstanceOfSatisfying(
                                PlayerAction.Activate.class,
                                activation -> assertThat(theirs).contains(activation.object())));
        assertThat(theirs).allMatch(this::isTapped);
        assertThat(own).noneMatch(this::isTapped);
        scenario.resolveStack();
        assertThat(scenario.battlefield(BOB)).hasSize(theirs.size() + 1);
        assertThat(scenario.battlefield(ALICE)).hasSize(own.size());
    }

    @Test
    @Rule({"104.3a", "724.6"})
    void theControlledPlayerCanStillConcede() {
        controlBobDuringHisTurn();

        scenario.game().act(BOB, new PlayerAction.Concede());

        assertThat(scenario.game().outcome()).contains(new Outcome.Won(ALICE));
    }

    @Test
    @Rule({"104.3a", "724.6"})
    void theControllerConcedesOnlyForThemselves() {
        controlBobDuringHisTurn();

        scenario.game().act(ALICE, new PlayerAction.Concede());

        assertThat(scenario.game().outcome()).contains(new Outcome.Won(BOB));
    }

    @Test
    @Rule({"608.2d", "724.8"})
    void theControllerStillMakesTheirOwnChoices() {
        scenario.hand(ALICE, creature(1, 1));
        scenario.hand(ALICE, creature(2, 2));
        controlBobDuringHisTurn();
        watch(Question.DISCARD);

        assertThat(scenario.game().decider(ALICE)).isEqualTo(ALICE);
        scenario.game().act(BOB, new PlayerAction.Pass());
        scenario.cast(ALICE, scenario.hand(ALICE, instant(discardOne())));
        scenario.resolveStack();

        assertThat(deciders).containsExactly(List.of(ALICE, ALICE));
    }

    @Test
    @Rule({"724.1a", "724.9"})
    void aPlayerWhoControlsThemselvesDecidesAsNormalAndNobodyElseControlsThem() {
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(control(YOU, OPPONENTS))));
        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.cast(BOB, scenario.hand(BOB, instant(control(YOU, YOU))));
        scenario.resolveStack();

        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(scenario.game().decider(BOB)).isEqualTo(BOB);
    }

    @Test
    @Rule({"724.1", "800.4a"})
    void controlOfPlayersEndsWhenTheControllerLeavesTheGame() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        var card = three.hand(BOB, creature(1, 1));
        three.resolve(ALICE, three.hand(ALICE, sorcery(control(YOU, OPPONENTS))));
        three.passUntil(TurnPart.UPKEEP);
        assertThat(three.game().decider(BOB)).isEqualTo(ALICE);

        three.game().act(ALICE, new PlayerAction.Concede());

        assertThat(three.game().decider(BOB)).isEqualTo(BOB);
        assertThat(three.game().canSee(ALICE, card)).isFalse();
        // The effect that waited for the turn of Carol ended too.
        three.passUntil(TurnPart.UPKEEP);
        assertThat(three.state().turn().activePlayer()).isEqualTo(CAROL);
        assertThat(three.game().decider(CAROL)).isEqualTo(CAROL);
    }

    @Test
    @Rule({"724.1", "734.1"})
    void anEffectThatIsTakenBackControlsNobody() {
        var snapshot = scenario.state().snapshot();
        scenario.state().controlDuringNextTurn(ALICE, BOB);
        snapshot.restore();

        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(scenario.game().decider(BOB)).isEqualTo(BOB);
    }

    @Test
    @Rule("724.1")
    void onlyOnePlayerCanControlAPlayer() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        var card = three.hand(ALICE, sorcery(control(OPPONENTS, YOU)));

        assertThatThrownBy(() -> three.resolve(ALICE, card)).isInstanceOf(UnsupportedElementException.class);
    }

    @Test
    @Rule("500.7")
    void anExtraTurnAfterTheNextTurnOfAPlayerIsNotSupported() {
        var card = scenario.hand(ALICE, sorcery(new Effect.TakeExtraTurn(YOU, new TurnReference.NextTurnOf(YOU))));

        assertThatThrownBy(() -> scenario.resolve(ALICE, card)).isInstanceOf(UnsupportedElementException.class);
    }

    private static Effect control(Selection.OfPlayers controller, Selection.OfPlayers players) {
        return new Effect.ControlPlayer(controller, players, new TurnReference.NextTurnOf(players));
    }

    private static Effect discardOne() {
        return new Effect.Discard(YOU, new Discarded.CardsOfChoice(Amount.of(1)));
    }

    /** Lets Alice control Bob, and goes to the upkeep of the turn during which she does. */
    private void controlBobDuringHisTurn() {
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(control(YOU, OPPONENTS))));
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(scenario.game().decider(BOB)).isEqualTo(ALICE);
    }

    private void watch(Question question) {
        scenario.answer(question, choice -> {
            record(choice);
            return choice.options().subList(0, choice.minimum());
        });
    }

    private void record(Choice<?> choice) {
        deciders.add(List.of(choice.player(), choice.board().state().decider(choice.player())));
    }

    private boolean isTapped(ObjectId permanent) {
        return scenario.find(permanent).orElseThrow().object().status().tapped();
    }

    private List<PlayerId> viewers(ObjectId card) {
        return scenario.state().players().stream()
                .filter(player -> scenario.game().canSee(player, card))
                .toList();
    }
}
