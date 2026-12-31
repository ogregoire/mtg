package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.always;
import static be.imgn.mtg.engine.Models.aura;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.enchantment;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.land;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.HeldAbility;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Status;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Entering;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.CoinSide;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.WordKind;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Effects that repeat, that happen instead of an event, or that change a text. */
class ProcessesTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;
    private static final Selection.OfPlayers YOU = new Selection.You();
    private static final Selection.OfPlayers ALL = new Selection.EachPlayer(PlayerGroup.ALL);

    private final Scenario scenario = new Scenario();

    private void resolve(PlayerId player, Effect... effects) {
        scenario.resolve(player, scenario.hand(player, instant(effects)));
    }

    @Test
    @Rule({"608.2c", "705.1", "705.2"})
    void coinsAreFlippedUntilBothAreHeads() {
        resolve(
                ALICE,
                new Effect.Repeat(
                        List.of(
                                new Effect.FlipCoins(new Selection.Together(
                                        List.of(YOU, new Selection.EachPlayer(PlayerGroup.OPPONENTS)))),
                                new Effect.DealDamage(
                                        new Selection.This(), Amount.of(1), new Selection.WhoFlipped(CoinSide.TAILS))),
                        new Condition.AllFlipped(CoinSide.HEADS)));
        var flips = scenario.state().history().stream()
                .flatMap(past -> past.event() instanceof GameEvent.CoinFlip flip ? Stream.of(flip) : Stream.empty())
                .toList();
        assertThat(flips.subList(flips.size() - 2, flips.size()))
                .extracting(GameEvent.CoinFlip::side)
                .containsOnly(CoinSide.HEADS);
        for (var player : List.of(ALICE, BOB)) {
            var tails = flips.stream()
                    .filter(flip -> flip.player().equals(player) && flip.side() == CoinSide.TAILS)
                    .count();
            assertThat(scenario.life(player)).isEqualTo(20 - (int) tails);
        }
    }

    private static Effect[] auction() {
        var exiled = new Selection.MovedTo(Zone.EXILE);
        var player = new Selection.CurrentPlayer();
        var turn = new Effect.Move(
                new Selection.Chosen(player, Amount.of(1), exiled),
                new Destination.Battlefield(List.of(new Entering.Tapped(), new Entering.UnderControlOf(player))));
        return new Effect[] {
            new Effect.Move(permanents(), new Destination.Exile()),
            new Effect.Repeat(
                    List.of(new Effect.EachInTurn(YOU, List.of(turn))),
                    new Condition.Compare(new Amount.Count(exiled), Comparison.EQUAL, Amount.of(0)))
        };
    }

    @Test
    @Rule({"101.4", "110.2a", "608.2f"})
    void playersTakeCardsInTurn() {
        for (var i = 0; i < 3; i++) {
            scenario.permanent(BOB, creature(1, 1));
        }
        resolve(ALICE, auction());
        assertThat(scenario.battlefield(ALICE)).hasSize(2);
        assertThat(scenario.battlefield(BOB))
                .singleElement()
                .satisfies(creature ->
                        assertThat(creature.object().status().tapped()).isTrue());
    }

    @Test
    @Rule({"303.4g", "608.2d"})
    void anAuraWithNothingToEnchantStaysExiled() {
        var land = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var aura = scenario.permanent(ALICE, aura(type(CardType.LAND)));
        scenario.state()
                .update(scenario.state()
                        .object(aura)
                        .orElseThrow()
                        .withStatus(Status.INITIAL.withAttachedTo(Optional.of(land))));
        resolve(ALICE, auction());
        // Alice has to take the land first, because the Aura can enchant nothing. Then Bob can take the Aura.
        assertThat(scenario.battlefield(ALICE)).hasSize(1);
        assertThat(scenario.battlefield(BOB)).hasSize(1);

        var alone = new Scenario();
        var other = alone.permanent(ALICE, creature(1, 1));
        var enchanting = alone.permanent(ALICE, aura(type(CardType.CREATURE)));
        alone.state()
                .update(alone.state()
                        .object(enchanting)
                        .orElseThrow()
                        .withStatus(Status.INITIAL.withAttachedTo(Optional.of(other))));
        var effects = auction();
        effects[0] = new Effect.Move(permanents(type(CardType.ENCHANTMENT)), new Destination.Exile());
        alone.resolve(
                ALICE,
                alone.hand(
                        ALICE,
                        instant(
                                new Effect.Move(
                                        permanents(type(CardType.CREATURE)),
                                        new PlayerZone.Hand(new Selection.OwnerOf(new Selection.Each.It()))),
                                effects[0],
                                effects[1])));
        assertThat(alone.battlefield(ALICE)).isEmpty();
    }

    private static Ability weirding() {
        var drawing = new Selection.FromEvent(EventRole.PLAYER);
        return new Ability.Static(
                new Condition.Always(),
                new Continuous.Replace(
                        new EventPattern.CardDraw(ALL),
                        new Replacement.DoInstead(List.of(
                                new Effect.Reveal(
                                        new Selection.You(),
                                        new Selection.Top(Amount.of(1), new PlayerZone.Library(drawing))),
                                new Effect.If(
                                        new Condition.Pays(
                                                new Selection.AnyOf(new Selection.Except(drawing)),
                                                new Cost(List.of(new CostComponent.PayLife(Amount.of(2))))),
                                        List.of(new Effect.Move(
                                                new Selection.Revealed(),
                                                new PlayerZone.Graveyard(
                                                        new Selection.OwnerOf(new Selection.Each.It())))),
                                        List.of(new Effect.Draw(drawing, Amount.of(1)))))),
                        Uses.ALWAYS));
    }

    @Test
    @Rule({"121.6b", "614.5", "614.6"})
    void aDrawIsReplacedOnlyOnce() {
        scenario.permanent(ALICE, enchantment(weirding()));
        resolve(ALICE, new Effect.Draw(YOU, Amount.of(2)));
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(2);
        assertThat(scenario.asked()).filteredOn(Question.PAY::equals).hasSize(2);

        scenario.agree(Question.PAY);
        resolve(ALICE, new Effect.Draw(YOU, Amount.of(1)));
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(2);
        assertThat(scenario.life(BOB)).isEqualTo(18);
    }

    @Test
    @Rule({"614.5", "616.1f"})
    void eachOfTwoEffectsReplacesTheDrawOnce() {
        scenario.permanent(ALICE, enchantment(weirding()));
        scenario.permanent(ALICE, enchantment(weirding()));
        resolve(ALICE, new Effect.Draw(YOU, Amount.of(1)));
        assertThat(scenario.size(Zone.HAND, ALICE)).isEqualTo(1);
        assertThat(scenario.asked()).filteredOn(Question.PAY::equals).hasSize(2);
    }

    private void replaceWord(Object from, Object to) {
        scenario.answer(Question.WORD, choice -> List.of(choice.options().contains(from) ? from : to));
        resolve(
                ALICE,
                new Effect.Apply(
                        new Continuous.Modify(
                                permanents(),
                                List.of(new Modification.ReplaceWord(
                                        Set.of(WordKind.COLOR, WordKind.BASIC_LAND_TYPE)))),
                        Duration.Fixed.INDEFINITE));
    }

    @Test
    @Rule({"305.6", "612.1", "612.2", "613.1c"})
    void aLandTypeInTheTextChanges() {
        var forest = scenario.permanent(ALICE, basicLand(LandType.FOREST));
        var walker = scenario.permanent(
                ALICE, creature(1, 1, new KeywordAbility.Landwalk(new ObjectFilter.OfSubtype(LandType.FOREST))));
        replaceWord(LandType.FOREST, LandType.ISLAND);
        var land = scenario.find(forest).orElseThrow().characteristics();
        assertThat(land.types().subtypes()).containsExactly(LandType.ISLAND);
        assertThat(land.abilities())
                .singleElement()
                .satisfies(held -> assertThat(held.written().toString()).contains("BLUE"));
        assertThat(scenario.find(walker).orElseThrow().characteristics().abilities())
                .extracting(HeldAbility::written)
                .containsExactly(new KeywordAbility.Landwalk(new ObjectFilter.OfSubtype(LandType.ISLAND)));
    }

    @Test
    @Rule({"612.2", "612.3"})
    void onlyColorWordsOfTheObjectItselfChange() {
        var black = new ObjectFilter.OfColor(Color.BLACK);
        var green = new ObjectFilter.OfColor(Color.GREEN);
        var knight = scenario.permanent(ALICE, creature(2, 2, new KeywordAbility.Protection(black)));
        scenario.permanent(
                BOB,
                enchantment(always(
                        permanents(type(CardType.CREATURE)),
                        new Modification.GainAbility(new KeywordAbility.Protection(black)))));
        scenario.answer(
                Question.WORD, choice -> List.of(choice.options().contains(Color.BLACK) ? Color.BLACK : Color.GREEN));
        resolve(
                ALICE,
                new Effect.Apply(
                        new Continuous.Modify(
                                permanents(type(CardType.CREATURE)),
                                List.of(new Modification.ReplaceWord(Set.of(WordKind.COLOR)))),
                        Duration.Fixed.INDEFINITE));
        assertThat(scenario.find(knight).orElseThrow().characteristics().abilities())
                .extracting(HeldAbility::written)
                .containsExactly(new KeywordAbility.Protection(green), new KeywordAbility.Protection(black));
    }
}
