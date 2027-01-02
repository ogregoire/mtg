package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.artifact;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.effect.ActivatedAbilities;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Spells;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What effects forbid to players, and what happens instead of what a spell does. */
class RestrictionsTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.EachPlayer EACH_PLAYER = new Selection.EachPlayer(PlayerGroup.ALL);
    private static final Selection.Subject TARGET = new Selection.Subject(0);
    private static final Effect GAIN = new Effect.GainLife(YOU, Amount.of(1));
    private static final Ability.Activated GAINING =
            new Ability.Activated(new Cost(List.of()), Instructions.of(GAIN), List.of());
    private static final Ability.Activated ADDING = new Ability.Activated(
            new Cost(List.of()),
            Instructions.of(new Effect.AddMana(YOU, new ProducedMana.Symbols(List.of(ManaType.GREEN)))),
            List.of());

    private final Scenario scenario = new Scenario();

    private ObjectId rule(PlayerId player, Continuous... effects) {
        return scenario.permanent(player, enchantment(new Ability.Static(new Condition.Always(), List.of(effects))));
    }

    private boolean isTapped(ObjectId permanent) {
        return scenario.find(permanent).orElseThrow().object().status().tapped();
    }

    @Test
    @Rule({"101.2", "601.3"})
    void aPlayerCantCastTheSpellsThatAnEffectForbids() {
        rule(ALICE, new Continuous.CantCast(YOU, new Spells.Matching(type(CardType.CREATURE))));
        var creature = scenario.hand(ALICE, creature(1, 1));
        var instant = scenario.hand(ALICE, instant(GAIN));

        assertThatThrownBy(() -> scenario.cast(ALICE, creature))
                .isInstanceOf(IllegalActionException.class)
                .hasMessageContaining("cannot do this now");
        scenario.resolve(ALICE, instant);
        assertThat(scenario.life(ALICE)).isEqualTo(21);
    }

    @Test
    @Rule({"101.2", "601.3"})
    void anotherPlayerStillCastsThoseSpells() {
        rule(BOB, new Continuous.CantCast(YOU, new Spells.Matching(type(CardType.CREATURE))));

        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        scenario.resolve(ALICE, scenario.hand(ALICE, creature(1, 1)));
        assertThat(scenario.battlefield(ALICE)).hasSize(3);
    }

    @Test
    @Rule({"101.2", "601.2i", "601.3"})
    void aPlayerCantCastMoreSpellsInATurnThanAnEffectAllows() {
        rule(BOB, new Continuous.CantCast(EACH_PLAYER, new Spells.MoreThanEachTurn(Amount.of(1))));
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(GAIN)));
        var second = scenario.hand(ALICE, instant(GAIN));

        assertThatThrownBy(() -> scenario.cast(ALICE, second))
                .isInstanceOf(IllegalActionException.class)
                .hasMessageContaining("cannot do this now");
        scenario.passUntil(TurnPart.UPKEEP);
        scenario.passUntil(TurnPart.END);
        scenario.passUntil(TurnPart.PRECOMBAT_MAIN);
        assertThat(scenario.active()).isEqualTo(ALICE);
        scenario.resolve(ALICE, second);
        assertThat(scenario.life(ALICE)).isEqualTo(22);
    }

    @Test
    @Rule({"101.2", "104.3b", "704.5a"})
    void aPlayerWhoCantLoseStaysInTheGameWithNoLife() {
        rule(
                ALICE,
                new Continuous.CantLose(YOU),
                new Continuous.CantWin(new Selection.EachPlayer(PlayerGroup.OPPONENTS)));

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.LoseLife(YOU, Amount.of(25)))));

        assertThat(scenario.life(ALICE)).isEqualTo(-5);
        assertThat(scenario.state().players()).containsExactly(ALICE, BOB);
    }

    @Test
    @Rule({"104.3b", "704.5a"})
    void aPlayerLosesAgainWhenTheEffectEnds() {
        var angel = rule(ALICE, new Continuous.CantLose(YOU));
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.LoseLife(YOU, Amount.of(25)))));

        assertThat(scenario.state().players()).containsExactly(ALICE, BOB);
        scenario.resolve(
                ALICE, scenario.hand(ALICE, instant(new Effect.Destroy(permanents(type(CardType.ENCHANTMENT))))));

        assertThat(scenario.isOnBattlefield(angel)).isFalse();
        assertThat(scenario.state().players()).containsExactly(BOB);
    }

    @Test
    @Rule({"101.2", "602.5"})
    void anAbilityThatAnEffectForbidsCantBeActivated() {
        rule(BOB, new Continuous.CantBeActivated(type(CardType.ARTIFACT), new ActivatedAbilities.Any()));
        var artifact = scenario.permanent(ALICE, artifact(GAINING, ADDING));
        var creature = scenario.permanent(ALICE, creature(1, 1, GAINING));

        assertThatThrownBy(() -> scenario.activate(ALICE, artifact, GAINING))
                .isInstanceOf(IllegalActionException.class);
        assertThatThrownBy(() -> scenario.activate(ALICE, artifact, ADDING)).isInstanceOf(IllegalActionException.class);
        scenario.activate(ALICE, creature, GAINING);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(21);
    }

    @Test
    @Rule({"602.5", "605.1a"})
    void manaAbilitiesCanBeExceptedFromThat() {
        rule(
                BOB,
                new Continuous.CantBeActivated(
                        type(CardType.ARTIFACT),
                        new ActivatedAbilities.Except(new ActivatedAbilities.ManaAbilities())));
        var artifact = scenario.permanent(ALICE, artifact(GAINING, ADDING));

        assertThatThrownBy(() -> scenario.activate(ALICE, artifact, GAINING))
                .isInstanceOf(IllegalActionException.class);
        scenario.activate(ALICE, artifact, ADDING);
        assertThat(scenario.state().player(ALICE).mana()).containsEntry(ManaType.GREEN, 1);
    }

    @Test
    @Rule({"602.5", "605.1a"})
    void onlyManaAbilitiesCanBeForbidden() {
        rule(BOB, new Continuous.CantBeActivated(type(CardType.ARTIFACT), new ActivatedAbilities.ManaAbilities()));
        var artifact = scenario.permanent(ALICE, artifact(GAINING, ADDING));

        assertThatThrownBy(() -> scenario.activate(ALICE, artifact, ADDING)).isInstanceOf(IllegalActionException.class);
        scenario.activate(ALICE, artifact, GAINING);
        scenario.resolveStack();
        assertThat(scenario.life(ALICE)).isEqualTo(21);
    }

    private static Instructions countering(Effect... more) {
        var effects = new ArrayList<Effect>(List.of(new Effect.Counter(TARGET)));
        effects.addAll(List.of(more));
        return new Instructions.Plain(
                List.of(new Target(Amount.of(1), new Objects(Zone.STACK, ObjectFilter.State.SPELL))), effects);
    }

    @Test
    @Rule({"608.2c", "614.1a", "701.6a"})
    void aSpellThatIsCounteredIsExiledInsteadIfTheNextSentenceSaysSo() {
        var exile = new Effect.Apply(
                new Continuous.Replace(
                        new EventPattern.Countered(TARGET),
                        new Replacement.DoInstead(List.of(new Effect.Exile(TARGET))),
                        Uses.ONCE),
                new Duration.None());
        var gain = scenario.hand(ALICE, instant(GAIN));
        var counter = scenario.hand(BOB, instant(countering(exile)));
        scenario.cast(ALICE, gain);
        scenario.game().act(ALICE, new PlayerAction.Pass());
        scenario.cast(BOB, counter);
        scenario.resolveStack();

        assertThat(scenario.life(ALICE)).isEqualTo(20);
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isZero();
        assertThat(scenario.size(Zone.EXILE, ALICE)).isEqualTo(1);
        assertThat(scenario.size(Zone.GRAVEYARD, BOB)).isEqualTo(1);
        assertThat(scenario.state().rules()).isEmpty();
    }

    @Test
    @Rule({"400.3", "701.24c", "701.24d"})
    void playersShuffleTheirHandAndGraveyardIntoTheirLibrary() {
        scenario.hand(ALICE, creature(1, 1));
        scenario.put(Zone.GRAVEYARD, ALICE, creature(1, 1));
        scenario.hand(BOB, creature(1, 1));
        var aliceBefore = scenario.size(Zone.LIBRARY, ALICE);
        var bobBefore = scenario.size(Zone.LIBRARY, BOB);
        var cards = new Selection.Together(List.of(
                new Selection.Every(new Objects(new PlayerZone.Hand(EACH_PLAYER), new ObjectFilter.Any())),
                new Selection.Every(new Objects(new PlayerZone.Graveyard(EACH_PLAYER), new ObjectFilter.Any()))));

        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(new Effect.ShuffleInto(EACH_PLAYER, cards, new PlayerZone.Library(EACH_PLAYER)))));

        assertThat(scenario.size(Zone.HAND, ALICE)).isZero();
        assertThat(scenario.size(Zone.HAND, BOB)).isZero();
        assertThat(scenario.size(Zone.LIBRARY, ALICE)).isEqualTo(aliceBefore + 2);
        assertThat(scenario.size(Zone.LIBRARY, BOB)).isEqualTo(bobBefore + 1);
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(1);
    }

    @Test
    @Rule({"502.3", "611.2a"})
    void permanentsDontUntapDuringTheNextUntapStepOfAPlayerOnly() {
        var creature = scenario.permanent(BOB, creature(1, 1));
        var opponents = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE,
                        instant(
                                new Effect.Tap(permanents(type(CardType.CREATURE))),
                                new Effect.Apply(
                                        new Continuous.DoesntUntap(
                                                type(CardType.CREATURE),
                                                new Condition.DuringNext(
                                                        new TurnPeriod.Step(TurnPart.UNTAP), opponents)),
                                        new Duration.None()))));
        assertThat(isTapped(creature)).isTrue();

        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.active()).isEqualTo(BOB);
        assertThat(isTapped(creature)).isTrue();
        assertThat(scenario.state().rules()).isEmpty();

        scenario.passUntil(TurnPart.END);
        scenario.passUntil(TurnPart.UPKEEP);
        scenario.passUntil(TurnPart.END);
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.active()).isEqualTo(BOB);
        assertThat(isTapped(creature)).isFalse();
    }
}
