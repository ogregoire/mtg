package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.sorcery;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.card.NameChoice;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Exiling;
import be.imgn.mtg.oracle.effect.Skipped;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.event.TurnPeriodChoice;
import be.imgn.mtg.oracle.event.TurnReference;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Extreme;
import be.imgn.mtg.oracle.value.GuessOutcome;
import be.imgn.mtg.oracle.value.Stat;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Guesses, steps and phases that a player chooses to skip, and extra turns. */
class ChoicesOfMirrodinTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final PlayerId CAROL = Scenario.CAROL;
    private static final Selection.OfPlayers YOU = new Selection.You();
    private static final Selection.OfPlayers OPPONENTS = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
    private static final Selection.OfPlayers THAT_PLAYER = new Selection.FromEvent(EventRole.PLAYER);

    private final Scenario scenario = new Scenario();

    /**
     * "Choose a card name. Each opponent guesses whether a card with that name is in your hand. You may reveal your
     * hand. If you do and your opponent guessed wrong, draw a card."
     */
    private static Effect[] pendulum(GuessOutcome outcome) {
        var hand = new Objects(new PlayerZone.Hand(YOU), new ObjectFilter.Any());
        return new Effect[] {
            new Effect.ChooseCardName(YOU),
            new Effect.Guess(
                    OPPONENTS,
                    new Condition.Exists(new Objects(
                            new PlayerZone.Hand(YOU), new ObjectFilter.WithName(new NameChoice.ChosenCardName())))),
            new Effect.May(
                    YOU,
                    List.of(
                            new Effect.Reveal(YOU, new Selection.Every(hand)),
                            new Effect.If(
                                    new Condition.Guessed(OPPONENTS, outcome),
                                    List.of(new Effect.Draw(YOU, Amount.of(1))),
                                    List.of())))
        };
    }

    /** Resolves the guess with a card named "Test Card" in Alice's hand, and returns how many cards she drew. */
    private int cardsDrawn(String name, boolean guess, boolean reveal, GuessOutcome outcome) {
        scenario.hand(ALICE, creature(1, 1));
        scenario.name(new Named(name));
        if (guess) {
            scenario.agree(Question.GUESS);
        }
        if (reveal) {
            scenario.agree(Question.MAY);
        }
        var card = scenario.hand(ALICE, sorcery(pendulum(outcome)));
        var before = scenario.size(Zone.HAND, ALICE) - 1;
        scenario.resolve(ALICE, card);
        return scenario.size(Zone.HAND, ALICE) - before;
    }

    @Test
    @Rule("608.2d")
    void aPlayerWhoGuessesThatTheCardIsThereIsRightIfItIs() {
        assertThat(cardsDrawn("Test Card", true, true, GuessOutcome.WRONG)).isZero();
        assertThat(scenario.asked()).contains(Question.GUESS);
    }

    @Test
    @Rule("608.2d")
    void aPlayerWhoGuessesThatTheCardIsNotThereIsWrongIfItIs() {
        assertThat(cardsDrawn("Test Card", false, true, GuessOutcome.WRONG)).isEqualTo(1);
    }

    @Test
    @Rule("608.2d")
    void aPlayerWhoGuessesThatTheCardIsThereIsWrongIfItIsNot() {
        assertThat(cardsDrawn("Another Card", true, true, GuessOutcome.WRONG)).isEqualTo(1);
    }

    @Test
    @Rule("608.2d")
    void aPlayerWhoGuessesThatTheCardIsNotThereIsRightIfItIsNot() {
        assertThat(cardsDrawn("Another Card", false, true, GuessOutcome.WRONG)).isZero();
        assertThat(new Scenario().life(ALICE)).isEqualTo(20);
    }

    @Test
    @Rule("608.2c")
    void aRightGuessIsAConditionToo() {
        assertThat(cardsDrawn("Test Card", true, true, GuessOutcome.RIGHT)).isEqualTo(1);
    }

    @Test
    @Rule("608.2d")
    void nothingHappensForAWrongGuessIfTheHandIsNotRevealed() {
        assertThat(cardsDrawn("Another Card", true, false, GuessOutcome.WRONG)).isZero();
    }

    /** "At the beginning of each opponent's upkeep, that player chooses …. The player skips each instance …" */
    private static Ability fatespinner() {
        return new Ability.Triggered(
                new EventPattern.StepBegins(TurnPart.UPKEEP, OPPONENTS),
                new Condition.Always(),
                Instructions.of(
                        new Effect.ChooseStepOrPhase(
                                THAT_PLAYER,
                                List.of(
                                        new TurnPeriod.Step(TurnPart.DRAW),
                                        new TurnPeriod.MainPhase(),
                                        new TurnPeriod.Phase(Phase.COMBAT))),
                        new Effect.Skip(
                                THAT_PLAYER, new Skipped.EachThisTurn(new TurnPeriodChoice.ChosenStepOrPhase()))));
    }

    /** Lets the turn of Bob go by with a choice, and returns the steps and phases that it had. */
    private List<TurnPart> partsOfTurnAfterChoosing(TurnPeriod choice) {
        scenario.permanent(ALICE, creature(1, 1, fatespinner()));
        scenario.answer(Question.STEP_OR_PHASE, choice);
        scenario.passUntil(TurnPart.UPKEEP);
        var number = scenario.state().turn().number();
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        var parts = new ArrayList<TurnPart>();
        while (scenario.state().turn().number() == number) {
            if (!parts.contains(scenario.state().turn().part())) {
                parts.add(scenario.state().turn().part());
            }
            scenario.passAll();
        }
        return parts;
    }

    @Test
    @Rule({"500.11", "614.10", "614.10a"})
    void thePlayerSkipsTheChosenDrawStep() {
        var hand = scenario.size(Zone.HAND, BOB);

        assertThat(partsOfTurnAfterChoosing(new TurnPeriod.Step(TurnPart.DRAW)))
                .containsExactly(
                        TurnPart.UPKEEP,
                        TurnPart.PRECOMBAT_MAIN,
                        TurnPart.BEGINNING_OF_COMBAT,
                        TurnPart.DECLARE_ATTACKERS,
                        TurnPart.END_OF_COMBAT,
                        TurnPart.POSTCOMBAT_MAIN,
                        TurnPart.END);
        assertThat(scenario.size(Zone.HAND, BOB)).isEqualTo(hand);
        assertThat(scenario.asked()).contains(Question.STEP_OR_PHASE);
    }

    @Test
    @Rule({"505.1", "614.10"})
    void thePlayerSkipsEachMainPhaseOfTheTurn() {
        assertThat(partsOfTurnAfterChoosing(new TurnPeriod.MainPhase()))
                .containsExactly(
                        TurnPart.UPKEEP,
                        TurnPart.DRAW,
                        TurnPart.BEGINNING_OF_COMBAT,
                        TurnPart.DECLARE_ATTACKERS,
                        TurnPart.END_OF_COMBAT,
                        TurnPart.END);
    }

    @Test
    @Rule({"500.11", "614.10"})
    void thePlayerSkipsTheCombatPhaseOfThisTurnOnly() {
        assertThat(partsOfTurnAfterChoosing(new TurnPeriod.Phase(Phase.COMBAT)))
                .containsExactly(
                        TurnPart.UPKEEP,
                        TurnPart.DRAW,
                        TurnPart.PRECOMBAT_MAIN,
                        TurnPart.POSTCOMBAT_MAIN,
                        TurnPart.END);
        // The turn of Alice, who did not choose, has a combat phase, and so has the next turn of Bob without the
        // ability.
        scenario.passUntil(TurnPart.BEGINNING_OF_COMBAT);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(ALICE);
    }

    @Test
    @Rule("614.10")
    void aPhaseThatHasBegunIsNotSkipped() {
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE, sorcery(new Effect.Skip(YOU, new Skipped.EachThisTurn(new TurnPeriod.MainPhase())))));

        assertThat(scenario.state().turn().part()).isEqualTo(TurnPart.PRECOMBAT_MAIN);
        scenario.passUntil(TurnPart.END);
        assertThat(scenario.state().history().stream()
                        .map(past -> past.event())
                        .filter(event -> event instanceof GameEvent.TurnPartBegan began
                                && began.part() == TurnPart.POSTCOMBAT_MAIN))
                .isEmpty();
    }

    @Test
    @Rule({"614.10a"})
    void theNextDrawStepIsSkippedOnce() {
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        sorcery(new Effect.Skip(OPPONENTS, new Skipped.Next(new TurnPeriod.Step(TurnPart.DRAW))))));
        var hand = scenario.size(Zone.HAND, BOB);

        scenario.passUntil(TurnPart.PRECOMBAT_MAIN);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(scenario.size(Zone.HAND, BOB)).isEqualTo(hand);
        scenario.passUntil(TurnPart.PRECOMBAT_MAIN);
        scenario.passUntil(TurnPart.PRECOMBAT_MAIN);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(scenario.size(Zone.HAND, BOB)).isEqualTo(hand + 1);
    }

    @Test
    @Rule("614.10")
    void skippingTheUntapStepIsNotImplemented() {
        var card = scenario.hand(
                ALICE, sorcery(new Effect.Skip(YOU, new Skipped.Next(new TurnPeriod.Step(TurnPart.UNTAP)))));

        assertThatThrownBy(() -> scenario.resolve(ALICE, card)).isInstanceOf(UnsupportedElementException.class);
    }

    /** "Each player exiles the top card of their library. The player who exiled the card with the greatest …" */
    private static Effect[] contest() {
        var compared = new Selection.JustExiled();
        var greatest =
                new Objects(Zone.EXILE, new ObjectFilter.WithExtreme(Extreme.GREATEST, Stat.MANA_VALUE, compared));
        var tied = new Condition.Tied(Extreme.GREATEST, Stat.MANA_VALUE, compared);
        return new Effect[] {
            top(new Selection.EachPlayer(PlayerGroup.ALL)),
            new Effect.TakeExtraTurn(
                    new Selection.WhoExiled(new Selection.Every(greatest)), new TurnReference.ThisTurn()),
            new Effect.If(
                    tied,
                    List.of(new Effect.Repeat(List.of(top(new Selection.TiedPlayers())), new Condition.Unless(tied))),
                    List.of())
        };
    }

    private static Effect top(Selection.OfPlayers players) {
        return new Effect.Move(
                new Selection.Top(Amount.of(1), new PlayerZone.Library(players)),
                new Destination.Exile(List.of(new Exiling.By(players))));
    }

    /** Puts a card with mana value 2 on top of a library, or a land if it is not a spell. */
    private static ObjectId onTop(Scenario game, PlayerId player, boolean isSpell) {
        var card = game.state()
                .create(isSpell ? creature(2, 2) : Models.basicLand(LandType.ISLAND), player, player, Zone.LIBRARY);
        game.state().putFirst(card);
        return card.id();
    }

    /** Returns who takes each of the next turns. */
    private static List<PlayerId> nextTurns(Scenario game, int count) {
        var players = new ArrayList<PlayerId>();
        for (var i = 0; i < count; i++) {
            var number = game.state().turn().number();
            while (game.state().turn().number() == number) {
                game.passAll();
            }
            players.add(game.state().turn().activePlayer());
        }
        return players;
    }

    @Test
    @Rule("500.7")
    void thePlayerWithTheGreatestCardTakesAnExtraTurnAndThenTheOrderGoesOn() {
        onTop(scenario, ALICE, false);
        onTop(scenario, BOB, true);
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(contest())));

        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);
        assertThat(scenario.size(Zone.EXILE, BOB)).isEqualTo(1);
        // Bob takes the extra turn, and then his own turn, which would have come after the turn of Alice.
        assertThat(nextTurns(scenario, 3)).containsExactly(BOB, BOB, ALICE);
    }

    @Test
    @Rule("500.7")
    void theActivePlayerCanTakeTheExtraTurn() {
        onTop(scenario, ALICE, true);
        onTop(scenario, BOB, false);
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(contest())));

        assertThat(nextTurns(scenario, 3)).containsExactly(ALICE, BOB, ALICE);
    }

    @Test
    @Rule({"500.7", "608.2c"})
    void tiedPlayersGoOnUntilTheTieIsBroken() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        // Carol has a land; Alice and Bob are tied with a spell, then with a land, and then Bob has a spell.
        onTop(three, ALICE, false);
        onTop(three, ALICE, false);
        onTop(three, ALICE, true);
        onTop(three, BOB, true);
        onTop(three, BOB, false);
        onTop(three, BOB, true);
        onTop(three, CAROL, false);
        var carols = three.size(Zone.LIBRARY, CAROL);
        three.resolve(ALICE, three.hand(ALICE, sorcery(contest())));

        assertThat(three.size(Zone.EXILE, ALICE)).isEqualTo(3);
        assertThat(three.size(Zone.EXILE, BOB)).isEqualTo(3);
        assertThat(three.size(Zone.LIBRARY, CAROL)).isEqualTo(carols - 1);
        assertThat(nextTurns(three, 4)).containsExactly(BOB, BOB, CAROL, ALICE);
    }

    @Test
    @Rule({"101.4", "500.7"})
    void theExtraTurnThatWasCreatedLastIsTakenFirst() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        three.resolve(
                ALICE,
                three.hand(
                        ALICE,
                        sorcery(new Effect.TakeExtraTurn(
                                new Selection.EachPlayer(PlayerGroup.ALL), new TurnReference.ThisTurn()))));

        // The turns are created in turn order from Alice, so that of Carol is the last one.
        assertThat(nextTurns(three, 5)).containsExactly(CAROL, BOB, ALICE, BOB, CAROL);
    }

    @Test
    @Rule({"500.7", "608.2c"})
    void nobodyTakesAnExtraTurnWhenTheTieCanNotBeBroken() {
        // Every library holds only lands, so the players are tied until the libraries are empty.
        scenario.resolve(ALICE, scenario.hand(ALICE, sorcery(contest())));

        assertThat(scenario.size(Zone.LIBRARY, ALICE)).isZero();
        assertThat(scenario.size(Zone.LIBRARY, BOB)).isZero();
        assertThat(scenario.state().takeExtraTurn()).isEmpty();
    }
}
