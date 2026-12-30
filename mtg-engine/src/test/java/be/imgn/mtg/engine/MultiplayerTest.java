package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Outcome;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Turn;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MultiplayerTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final PlayerId CAROL = Scenario.CAROL;

    private final Scenario scenario = new Scenario(List.of(ALICE, BOB, CAROL));

    @Test
    @Rule({"802.1", "802.4", "802.4a"})
    void theActivePlayerAttacksSeveralPlayers() {
        var first = scenario.permanent(ALICE, creature(2, 2));
        var second = scenario.permanent(ALICE, creature(3, 3));
        scenario.attack(first, BOB);
        scenario.attack(second, CAROL);
        scenario.block(scenario.permanent(CAROL, creature(1, 1)), first);
        assertThatThrownBy(() -> scenario.passUntil(TurnPart.END_OF_COMBAT)).isInstanceOf(IllegalActionException.class);

        var other = new Scenario(List.of(ALICE, BOB, CAROL));
        other.attack(other.permanent(ALICE, creature(2, 2)), BOB);
        other.attack(other.permanent(ALICE, creature(3, 3)), CAROL);
        other.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(other.life(BOB)).isEqualTo(18);
        assertThat(other.life(CAROL)).isEqualTo(17);
    }

    @Test
    @Rule({"104.3a", "800.4a", "603.6c"})
    void everythingOfAPlayerLeavesWithThem() {
        var bear = scenario.permanent(BOB, creature(2, 2));
        var stolen = scenario.permanent(ALICE, creature(3, 3));
        var steal = instant(new Effect.Apply(
                new Continuous.Modify(
                        permanents(type(CardType.CREATURE)),
                        List.of(new Modification.ChangeController(new Selection.You()))),
                Duration.Fixed.INDEFINITE));
        var allZones = EnumSet.complementOf(EnumSet.of(Zone.BATTLEFIELD));
        scenario.permanent(
                CAROL,
                enchantment(new Ability.Triggered(
                        new EventPattern.ZoneChange(type(CardType.CREATURE), Set.of(Zone.BATTLEFIELD), allZones),
                        new Condition.Always(),
                        Instructions.of(new Effect.GainLife(new Selection.You(), Amount.of(1))))));
        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.resolve(BOB, scenario.hand(BOB, steal));
        assertThat(scenario.battlefield(BOB)).hasSize(2);

        scenario.game().act(BOB, new PlayerAction.Concede());
        assertThat(scenario.isOnBattlefield(bear)).isFalse();
        assertThat(scenario.battlefield(ALICE)).extracting(ObjectView::id).containsExactly(stolen);
        assertThat(scenario.game().outcome()).isEmpty();
        scenario.resolveStack();
        assertThat(scenario.life(CAROL)).isEqualTo(21);
    }

    @Test
    @Rule({"800.4a", "117.4"})
    void priorityPassesToTheNextPlayerWhoIsLeft() {
        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.game().act(BOB, new PlayerAction.Concede());
        assertThat(scenario.game().priority()).contains(CAROL);
        scenario.game().act(CAROL, new PlayerAction.Pass());
        assertThat(scenario.state().turn().part()).isEqualTo(TurnPart.BEGINNING_OF_COMBAT);
    }

    @Test
    @Rule({"800.4j", "104.2a"})
    void theTurnGoesOnWithoutItsPlayer() {
        scenario.game().act(ALICE, new PlayerAction.Concede());
        assertThat(scenario.state().turn()).isEqualTo(new Turn(3, ALICE, TurnPart.PRECOMBAT_MAIN));
        assertThat(scenario.game().priority()).contains(BOB);
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn()).isEqualTo(new Turn(4, BOB, TurnPart.UPKEEP));

        scenario.game().act(CAROL, new PlayerAction.Concede());
        assertThat(scenario.game().outcome()).contains(new Outcome.Won(BOB));
    }
}
