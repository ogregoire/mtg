package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.permanents;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Exiling;
import be.imgn.mtg.oracle.event.TurnPart;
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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Cards that are exiled face down, who exiled them, and the effects that let players look at them and play them. */
class FaceDownExileTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final PlayerId CAROL = Scenario.CAROL;
    private static final Selection.OfPlayers YOU = new Selection.You();
    private static final Selection.OfPlayers ALL = new Selection.EachPlayer(PlayerGroup.ALL);
    private static final Selection.OfPlayers OPPONENTS = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
    private static final Selection.OfObjects ALL_EXILED =
            new Selection.Every(new Objects(Zone.EXILE, new ObjectFilter.Any()));
    private static final Selection.OfObjects OWN_EXILED =
            new Selection.Every(new Objects(Zone.EXILE, new ObjectFilter.ExiledBy(new Selection.CurrentPlayer())));

    private final Scenario scenario = new Scenario();

    private static Effect exileTop(Selection.OfPlayers of, Exiling... exiling) {
        return new Effect.Move(
                new Selection.Top(Amount.of(1), new PlayerZone.Library(of)), new Destination.Exile(List.of(exiling)));
    }

    private static Ability allowing(Continuous... effects) {
        return new Ability.Static(new Condition.Always(), List.of(effects));
    }

    private ObjectId exiled(Scenario in) {
        return in.state().zone(Zone.EXILE).getLast();
    }

    private Optional<PlayerId> exiler(ObjectId card) {
        return scenario.state()
                .object(card)
                .orElseThrow()
                .announcement()
                .memory()
                .get(Memory.EXILED_BY);
    }

    @Test
    @Rule({"406.3", "406.3a"})
    void aCardExiledFaceDownHasNoCharacteristicsAndNobodySeesIt() {
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(exileTop(OPPONENTS, new Exiling.FaceDown()))));
        var card = exiled(scenario);
        var view = scenario.find(card).orElseThrow();

        assertThat(view.object().owner()).isEqualTo(BOB);
        assertThat(view.object().isFaceDown()).isTrue();
        assertThat(view.characteristics().names()).isEmpty();
        assertThat(view.characteristics().types().cardTypes()).isEmpty();
        assertThat(view.characteristics().abilities()).isEmpty();
        assertThat(scenario.game().canSee(ALICE, card)).isFalse();
        assertThat(scenario.game().canSee(BOB, card)).isFalse();
    }

    @Test
    @Rule({"400.2", "406.3"})
    void aCardExiledAsTheRulesSayIsFaceUp() {
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(exileTop(OPPONENTS))));
        var card = exiled(scenario);
        var view = scenario.find(card).orElseThrow();

        assertThat(view.object().isFaceDown()).isFalse();
        assertThat(view.characteristics().is(CardType.LAND)).isTrue();
        assertThat(scenario.game().canSee(ALICE, card)).isTrue();
        assertThat(scenario.game().canSee(BOB, card)).isTrue();
    }

    @Test
    @Rule({"406.2", "608.2c"})
    void theNamedPlayerExilesTheCard() {
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(exileTop(OPPONENTS, new Exiling.By(YOU)))));
        assertThat(exiler(exiled(scenario))).contains(ALICE);

        // Where the card names nobody, the controller of the spell exiles, whosever library it is.
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(exileTop(OPPONENTS))));
        assertThat(exiler(exiled(scenario))).contains(ALICE);
    }

    @Test
    @Rule({"406.2", "608.2c"})
    void ofSeveralNamedPlayersEachExilesTheirOwnCard() {
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(exileTop(OPPONENTS, new Exiling.By(ALL)))));
        assertThat(exiler(exiled(scenario))).contains(BOB);

        // Several players who are named can't exile the card of somebody else together.
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        three.state().create(basicLand(LandType.ISLAND), ALICE, ALICE, Zone.LIBRARY);
        var card = three.hand(ALICE, instant(exileTop(YOU, new Exiling.By(OPPONENTS))));
        assertThatThrownBy(() -> three.resolve(ALICE, card)).isInstanceOf(UnsupportedElementException.class);
    }

    @Test
    @Rule({"406.3", "607.2b", "701.20e"})
    void eachPlayerMayLookAtTheCardsThatTheyExiled() {
        scenario.permanent(ALICE, enchantment(allowing(new Continuous.MayLookAt(ALL, OWN_EXILED))));
        scenario.resolve(
                ALICE,
                scenario.hand(ALICE, instant(exileTop(OPPONENTS, new Exiling.By(OPPONENTS), new Exiling.FaceDown()))));
        var card = exiled(scenario);

        assertThat(scenario.game().canSee(BOB, card)).isTrue();
        assertThat(scenario.game().canSee(ALICE, card)).isFalse();
    }

    @Test
    @Rule("406.3")
    void aPlayerGoesOnLookingAfterTheEffectEnded() {
        var allowing = scenario.permanent(ALICE, enchantment(allowing(new Continuous.MayLookAt(YOU, ALL_EXILED))));
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(exileTop(OPPONENTS, new Exiling.FaceDown()))));
        var first = exiled(scenario);
        assertThat(scenario.game().canSee(ALICE, first)).isTrue();
        assertThat(scenario.game().canSee(BOB, first)).isFalse();

        scenario.resolve(ALICE, scenario.hand(ALICE, instant(new Effect.Destroy(permanents()))));
        assertThat(scenario.isOnBattlefield(allowing)).isFalse();
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(exileTop(OPPONENTS, new Exiling.FaceDown()))));

        assertThat(scenario.game().canSee(ALICE, first)).isTrue();
        assertThat(scenario.game().canSee(ALICE, exiled(scenario))).isFalse();
    }

    @Test
    @Rule({"305.1", "406.3a", "701.18b"})
    void aPlayerPlaysALandFromExileFaceUp() {
        scenario.permanent(
                ALICE,
                enchantment(
                        allowing(new Continuous.MayLookAt(YOU, ALL_EXILED), new Continuous.MayPlay(YOU, ALL_EXILED))));
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(exileTop(OPPONENTS, new Exiling.FaceDown()))));
        var card = exiled(scenario);

        assertThat(scenario.game().actions()).contains(new PlayerAction.PlayLand(card));
        assertThatThrownBy(() -> scenario.game().act(ALICE, new PlayerAction.Cast(card)))
                .isInstanceOf(IllegalActionException.class);
        scenario.play(ALICE, card);

        assertThat(scenario.state().zone(Zone.EXILE)).isEmpty();
        assertThat(scenario.battlefield(ALICE))
                .filteredOn(permanent -> permanent.characteristics().is(CardType.LAND))
                .singleElement()
                .satisfies(land -> assertThat(land.object().owner()).isEqualTo(BOB));
        // It was the land of the turn.
        var other = scenario.hand(ALICE, basicLand(LandType.FOREST));
        assertThatThrownBy(() -> scenario.play(ALICE, other)).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule({"406.3b", "601.3f"})
    void aPlayerWhoCannotLookAtAFaceDownCardCannotPlayIt() {
        scenario.permanent(ALICE, enchantment(allowing(new Continuous.MayPlay(ALL, ALL_EXILED))));
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(exileTop(OPPONENTS, new Exiling.FaceDown()))));
        var faceDown = exiled(scenario);
        var faceUp = scenario.put(Zone.EXILE, BOB, basicLand(LandType.ISLAND));

        assertThat(scenario.game().actions())
                .contains(new PlayerAction.PlayLand(faceUp))
                .doesNotContain(new PlayerAction.PlayLand(faceDown));
        assertThatThrownBy(() -> scenario.play(ALICE, faceDown)).isInstanceOf(IllegalActionException.class);
        assertThat(scenario.find(faceDown).orElseThrow().object().isFaceDown()).isTrue();
    }

    @Test
    @Rule({"305.1", "601.3"})
    void onlyThePlayersOfTheEffectPlayItsCards() {
        scenario.permanent(ALICE, enchantment(allowing(new Continuous.MayPlay(OPPONENTS, ALL_EXILED))));
        var land = scenario.put(Zone.EXILE, ALICE, basicLand(LandType.ISLAND));

        assertThat(scenario.game().actions()).doesNotContain(new PlayerAction.PlayLand(land));
        assertThatThrownBy(() -> scenario.play(ALICE, land)).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule("406.3a")
    void aFaceDownCardDoesNotEnterTheBattlefieldWithoutBeingPlayed() {
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(exileTop(OPPONENTS, new Exiling.FaceDown()))));
        var card = scenario.hand(ALICE, instant(new Effect.Move(ALL_EXILED, new Destination.Battlefield())));

        assertThatThrownBy(() -> scenario.resolve(ALICE, card)).isInstanceOf(UnsupportedElementException.class);
    }

    @Test
    @Rule({"102.2", "102.3"})
    void theOpponentsOfAPlayerAreAllTheOthers() {
        var three = new Scenario(List.of(ALICE, BOB, CAROL));
        three.resolve(
                ALICE,
                three.hand(
                        ALICE,
                        instant(new Effect.LoseLife(
                                new Selection.OpponentsOf(new Selection.ActivePlayer()), Amount.of(1)))));

        assertThat(three.life(ALICE)).isEqualTo(20);
        assertThat(three.life(BOB)).isEqualTo(19);
        assertThat(three.life(CAROL)).isEqualTo(19);
    }

    @Test
    @Rule({"406.3", "406.3a", "724.4", "724.5"})
    void aPlayerWhoControlsAnotherSeesAndPlaysTheFaceDownCardsOfThatPlayer() {
        scenario.permanent(
                ALICE,
                enchantment(allowing(
                        new Continuous.MayLookAt(OPPONENTS, ALL_EXILED),
                        new Continuous.MayPlay(OPPONENTS, ALL_EXILED))));
        scenario.resolve(ALICE, scenario.hand(ALICE, instant(exileTop(OPPONENTS, new Exiling.FaceDown()))));
        var card = exiled(scenario);
        assertThat(scenario.game().canSee(BOB, card)).isTrue();
        assertThat(scenario.game().canSee(ALICE, card)).isFalse();

        scenario.state().controlDuringNextTurn(ALICE, BOB);
        scenario.passUntil(TurnPart.PRECOMBAT_MAIN);

        assertThat(scenario.state().turn().activePlayer()).isEqualTo(BOB);
        assertThat(scenario.game().decider(BOB)).isEqualTo(ALICE);
        // Alice sees what Bob may look at, and Bob still sees it.
        assertThat(scenario.game().canSee(ALICE, card)).isTrue();
        assertThat(scenario.game().canSee(BOB, card)).isTrue();
        // Alice decides, and Bob plays the card: Alice herself still may not.
        assertThat(scenario.game().actions()).contains(new PlayerAction.PlayLand(card));
        scenario.play(BOB, card);
        assertThat(scenario.battlefield(BOB))
                .singleElement()
                .satisfies(land ->
                        assertThat(land.characteristics().is(CardType.LAND)).isTrue());

        // The control ends with the turn, and Alice no longer sees what only Bob may look at.
        scenario.resolve(BOB, scenario.hand(BOB, instant(exileTop(YOU, new Exiling.FaceDown()))));
        var next = exiled(scenario);
        assertThat(scenario.game().canSee(ALICE, next)).isTrue();
        scenario.passUntil(TurnPart.UPKEEP);
        assertThat(scenario.state().turn().activePlayer()).isEqualTo(ALICE);
        assertThat(scenario.game().canSee(ALICE, next)).isFalse();
        assertThat(scenario.game().canSee(BOB, next)).isTrue();
    }
}
