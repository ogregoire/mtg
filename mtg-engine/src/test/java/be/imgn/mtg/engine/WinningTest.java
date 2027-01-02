package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Outcome;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** How a player wins the game, and what "can't win the game" and "can't lose the game" change about it. */
class WinningTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.OfPlayers OPPONENTS = new Selection.EachPlayer(PlayerGroup.OPPONENTS);

    private final Scenario scenario = new Scenario();

    /** "You can't lose the game and your opponents can't win the game." */
    private static Ability angel() {
        return new Ability.Static(
                new Condition.Always(), List.of(new Continuous.CantLose(YOU), new Continuous.CantWin(OPPONENTS)));
    }

    private void loseLife(Selection.OfPlayers players, int amount) {
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.LoseLife(players, Amount.of(amount)))));
    }

    /**
     * Returns whether an effect says that a player wins the game. No effect of the model does. The switch names every
     * effect, so a new effect does not compile here until it is given an answer, and an effect that makes a player win
     * must ask {@code RuleEffects.canWin} before it does, which is where "can't win the game" is decided: only rule
     * 104.2a overrides it.
     */
    @Rule({"104.2a", "104.2b"})
    private static boolean saysThatAPlayerWins(Effect effect) {
        return switch (effect) {
            case Effect.DealDamage _, Effect.Destroy _, Effect.CantBeRegenerated _, Effect.Move _ -> false;
            case Effect.Sacrifice _, Effect.Tap _, Effect.Untap _, Effect.Counter _ -> false;
            case Effect.PutCounters _, Effect.RemoveCounters _, Effect.Draw _, Effect.Discard _ -> false;
            case Effect.GainLife _, Effect.LoseLife _, Effect.AddMana _, Effect.CreateTokens _ -> false;
            case Effect.Apply _, Effect.Regenerate _, Effect.Delay _, Effect.May _, Effect.If _ -> false;
            case Effect.Mill _, Effect.Search _, Effect.ShuffleInto _, Effect.Shuffle _, Effect.Reveal _ -> false;
            case Effect.ChooseOne _, Effect.ChooseValue _, Effect.ChooseSource _, Effect.ChooseCards _ -> false;
            case Effect.Look _, Effect.Skip _, Effect.AddPhases _, Effect.ChangeTarget _, Effect.Guess _ -> false;
            case Effect.FlipCoins _,
                    Effect.Repeat _,
                    Effect.EachInTurn _,
                    Effect.IgnoreCoins _,
                    Effect.ControlPlayer _,
                    Effect.TakeExtraTurn _ -> false;
            case Effect.Attach _, Effect.Unattach _, Effect.WhereX _, Effect.DistributeCounters _ -> false;
            case Effect.XIs _, Effect.Copy _, Effect.Cast _, Effect.ExchangeControl _, Effect.HasNoEffect _ -> false;
        };
    }

    @Test
    @Rule({"104.2a", "104.2b"})
    void noEffectMakesAPlayerWinWithoutAskingWhetherThatPlayerCanWin() {
        var effects =
                Stream.<Effect>of(new Effect.LoseLife(OPPONENTS, Amount.of(20)), new Effect.Draw(YOU, Amount.of(1)));

        assertThat(effects).noneMatch(WinningTest::saysThatAPlayerWins);
        assertThat(Outcome.class.getPermittedSubclasses())
                .containsExactlyInAnyOrder(Outcome.Won.class, Outcome.Draw.class);
    }

    @Test
    @Rule({"101.2", "104.3b", "704.5a"})
    void aPlayerWhoCantLoseStaysInTheGameWithLessThanNoLife() {
        scenario.permanent(ALICE, creature(4, 4, angel()));

        loseLife(YOU, 40);
        assertThat(scenario.life(ALICE)).isEqualTo(-20);
        assertThat(scenario.state().players()).containsExactly(ALICE, BOB);
        assertThat(scenario.game().outcome()).isEmpty();
    }

    @Test
    @Rule({"104.2a", "104.3b", "704.5a"})
    void anOpponentWithNoLifeLosesAndTheLastPlayerWins() {
        scenario.permanent(ALICE, creature(4, 4, angel()));

        loseLife(OPPONENTS, 20);
        assertThat(scenario.state().players()).containsExactly(ALICE);
        assertThat(scenario.game().outcome()).contains(new Outcome.Won(ALICE));
    }

    @Test
    @Rule("104.2a")
    void aPlayerWhoCantWinStillWinsWhenAllOpponentsLeft() {
        scenario.permanent(ALICE, enchantment(new Ability.Static(new Condition.Always(), new Continuous.CantWin(YOU))));

        loseLife(OPPONENTS, 20);
        assertThat(scenario.game().outcome()).contains(new Outcome.Won(ALICE));
    }

    @Test
    @Rule({"104.2a", "104.3b", "800.4a"})
    void theGameGoesOnWhileAnotherOpponentIsLeft() {
        var three = new Scenario(List.of(ALICE, BOB, Scenario.CAROL));
        three.permanent(BOB, creature(4, 4, angel()));

        three.resolve(ALICE, three.hand(ALICE, instant(new Effect.LoseLife(OPPONENTS, Amount.of(20)))));
        assertThat(three.state().players()).containsExactly(ALICE, BOB);
        assertThat(three.game().outcome()).isEmpty();
    }
}
