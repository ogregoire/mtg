package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.card.NameChoice;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Damage;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Entering;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Reads cards that are revealed from the top of a library until one of a kind is, exchanges of control, targets that
 * another player chooses, and permanents that enter as a copy.
 */
class LibraryAndControlPhrasesTest {
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.Revealed REVEALED = new Selection.Revealed();
    private static final PlayerZone.Library YOUR_LIBRARY = new PlayerZone.Library(YOU);
    private static final ObjectFilter LAND = new ObjectFilter.OfType(CardType.LAND);
    private static final ObjectFilter CREATURE = new ObjectFilter.OfType(CardType.CREATURE);
    private static final Selection.Subject FIRST = new Selection.Subject(0);
    private static final String ARTIFACT = "Artifact";

    private static List<WrittenAbility> abilities(String card) {
        var result = new CardParser().parse(Fixtures.card(card));
        assertThat(result).isInstanceOf(ParseResult.Parsed.class);
        return ((Layout.Normal) ((ParseResult.Parsed) result).definition().layout())
                .face()
                .abilities();
    }

    private static ParseResult parse(String typeLine, String text) {
        var face = new FaceData("Test Card", "", typeLine, text, null, null, null, null, List.of());
        return new CardParser().parse(new CardData(new UUID(0, 0), "Test Card", "normal", List.of(face)));
    }

    private static void assertFails(String typeLine, String text) {
        assertThat(parse(typeLine, text)).isInstanceOf(ParseResult.Failed.class);
    }

    private static Instructions.Plain instructions(WrittenAbility ability) {
        var instructions = switch (ability) {
            case Ability.Spell spell -> spell.instructions();
            case Ability.Triggered triggered -> triggered.instructions();
            case Ability.Activated activated -> activated.instructions();
            default -> throw new AssertionError(ability);
        };
        return (Instructions.Plain) instructions;
    }

    /** The revealed cards other than the one that ended the revealing. */
    private static Selection.OfObjects theRest(PlayerZone.Library library) {
        return new Selection.Every(new Objects(
                library,
                new ObjectFilter.AllOf(List.of(REVEALED, new ObjectFilter.Other(new Selection.LastRevealed())))));
    }

    private static Objects revealed(PlayerZone.Library library, ObjectFilter cards) {
        return new Objects(library, new ObjectFilter.AllOf(List.of(cards, REVEALED)));
    }

    @Test
    @Rule({"120.1", "401.4", "701.20a"})
    void cardsAreRevealedUntilALandCardAndTheOthersAreCounted() {
        var nonland = new Amount.Count(revealed(YOUR_LIBRARY, new ObjectFilter.Not(LAND)));
        assertThat(instructions(abilities("Goblin Charbelcher").getFirst()).effects())
                .containsExactly(
                        new Effect.Reveal(YOU, new Selection.TopUntil(YOUR_LIBRARY, LAND)),
                        new Effect.If(
                                new Condition.Matches(
                                        new Selection.LastRevealed(), new ObjectFilter.OfSubtype(LandType.MOUNTAIN)),
                                List.of(new Effect.DealDamage(
                                        THIS, new Damage.To(new Amount.Times(2, nonland), FIRST))),
                                List.of(new Effect.DealDamage(THIS, new Damage.To(nonland, FIRST)))),
                        new Effect.Move(REVEALED, new Destination.OnBottom(YOUR_LIBRARY)));
        assertFails(ARTIFACT, "{T}: Reveal cards from the top of your library until you reveal a land.");
        assertFails(ARTIFACT, "{T}: Reveal cards from the top of your library until you reveal two land cards.");
        assertFails(
                ARTIFACT,
                "{T}: You gain 1 life. If the revealed land card was a Mountain, "
                        + "this artifact deals double that damage instead.");
        assertFails(ARTIFACT, "{T}: Put the revealed cards on the bottom of your library in any order.");
        assertFails(
                ARTIFACT,
                "{T}: Reveal cards from the top of your library until you reveal a land card. ~ deals damage"
                        + " equal to the number of nonland cards revealed this way to any target. If the revealed"
                        + " creature card was a Mountain, ~ deals double that damage instead.");
    }

    @Test
    @Rule({"110.2a", "401.4", "701.20a"})
    void anotherPlayerRevealsAndPutsTheCardOntoTheBattlefield() {
        var controller = new Selection.Subject(1);
        var library = new PlayerZone.Library(controller);
        assertThat(instructions(abilities("Proteus Staff").getFirst()).subjects())
                .element(1)
                .isEqualTo(new Selection.ControllerOf(FIRST));
        assertThat(instructions(abilities("Proteus Staff").getFirst()).effects())
                .containsExactly(
                        new Effect.Move(
                                FIRST, new Destination.OnBottom(new PlayerZone.Library(new Selection.OwnerOf(FIRST)))),
                        new Effect.Reveal(controller, new Selection.TopUntil(library, CREATURE)),
                        new Effect.Move(
                                new Selection.LastRevealed(),
                                new Destination.Battlefield(List.of(new Entering.UnderControlOf(controller)))),
                        new Effect.Move(theRest(library), new Destination.OnBottom(library)));
        assertFails(
                ARTIFACT,
                "{T}: The player puts that card onto the battlefield and the rest on the bottom of "
                        + "their library in any order.");
        assertFails(
                ARTIFACT,
                "{T}: Target player reveals cards from the top of their library until they reveal "
                        + "a creature card. The player puts that card onto the battlefield and the rest on the "
                        + "bottom of their library.");
    }

    @Test
    @Rule({"201.4", "607.2a", "701.20a"})
    void cardsAreRevealedUntilACardWithTheChosenName() {
        var named = new ObjectFilter.WithName(new NameChoice.ChosenCardName());
        assertThat(instructions(abilities("Spoils of the Vault").getFirst()).effects())
                .containsExactly(
                        new Effect.ChooseCardName(YOU),
                        new Effect.Reveal(YOU, new Selection.TopUntil(YOUR_LIBRARY, named)),
                        new Effect.Move(new Selection.LastRevealed(), new PlayerZone.Hand(YOU)),
                        new Effect.Move(theRest(YOUR_LIBRARY), new Destination.Exile()),
                        new Effect.LoseLife(YOU, new Amount.Count(new Selection.Exiled())));
        assertFails("Instant", "Exile all other cards revealed this way.");
        assertFails("Instant", "Choose a card. Draw a card.");
    }

    @Test
    @Rule({"110.2a", "608.2d", "701.20a"})
    void thePlayerWhoRevealsMayPutTheCardOntoTheBattlefield() {
        var player = new Selection.FromEvent(EventRole.PLAYER);
        assertThat(instructions(abilities("Gate to the Aether").getFirst()).effects())
                .containsExactly(
                        new Effect.Reveal(player, new Selection.Top(Amount.of(1), new PlayerZone.Library(player))),
                        new Effect.If(
                                new Condition.Matches(
                                        REVEALED,
                                        new ObjectFilter.AnyOf(List.of(
                                                new ObjectFilter.OfType(CardType.ARTIFACT),
                                                CREATURE,
                                                new ObjectFilter.OfType(CardType.ENCHANTMENT),
                                                LAND))),
                                List.of(new Effect.May(
                                        player, List.of(new Effect.Move(REVEALED, new Destination.Battlefield())))),
                                List.of()));
        assertFails(
                ARTIFACT,
                "At the beginning of each player's upkeep, that player reveals the top card of their library. "
                        + "If it's a land card, the player may put it.");
    }

    @Test
    @Rule({"701.23b", "608.2h"})
    void anyNumberOfCardsIsFoundAndThatManyTokensAreCreated() {
        var effects = instructions(abilities("Myr Incubator").getFirst()).effects();
        assertThat(effects).hasSize(4);
        assertThat(effects.subList(0, 2))
                .containsExactly(
                        new Effect.Search(
                                YOU,
                                YOUR_LIBRARY,
                                new Quantity.AnyNumber(),
                                new ObjectFilter.OfType(CardType.ARTIFACT)),
                        new Effect.Move(new Selection.Found(), new Destination.Exile()));
        assertThat(effects.get(2))
                .isInstanceOfSatisfying(
                        Effect.CreateTokens.class,
                        create -> assertThat(create.amount()).isEqualTo(new Amount.Count(new Selection.Found())));
        assertThat(effects.get(3)).isEqualTo(new Effect.Shuffle(YOU));
        assertFails(ARTIFACT, "{T}: Search your library for any number artifact cards, exile them, then shuffle.");
        assertFails(ARTIFACT, "{T}: Exile them.");
    }

    @Test
    @Rule({"101.1", "603.3d", "701.12b"})
    void theControllerOfWhatEntersChoosesATargetToExchangeItWith() {
        var entered = new Selection.FromEvent(EventRole.OBJECT);
        var chooser = new Selection.ControllerOf(entered);
        var kind = new Objects(
                Zone.BATTLEFIELD,
                new ObjectFilter.AllOf(List.of(
                        new ObjectFilter.ControlledBy(new Selection.Except(chooser)),
                        new ObjectFilter.SharesWith(Characteristic.CARD_TYPE, entered))));
        assertThat(instructions(abilities("Confusion in the Ranks").getFirst()))
                .isEqualTo(new Instructions.Plain(
                        List.of(new Target(Amount.of(1), new TargetKind.ChosenBy(chooser, kind))),
                        List.of(new Effect.ExchangeControl(new Selection.Together(List.of(entered, FIRST))))));
        assertFails(
                "Enchantment",
                "Whenever a creature enters, its controller chooses permanent another player controls that "
                        + "shares a card type with it. Exchange control of those permanents.");
        assertFails("Enchantment", "Whenever a creature enters, exchange control of those permanents.");
        assertFails(
                "Enchantment",
                "Whenever a creature enters, its controller chooses target permanent another player controls "
                        + "that shares a creature type with it. Exchange control of those permanents.");
    }

    @Test
    @Rule({"614.1c", "707.5"})
    void aPermanentMayEnterAsACopyOfAnyPermanentOfAKind() {
        assertThat(abilities("Sculpting Steel"))
                .containsExactly(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.Replace(
                                EventPattern.enters(ObjectFilter.self()),
                                new Replacement.May(
                                        YOU,
                                        new Replacement.EnterAsCopy(new Selection.Chosen(
                                                YOU,
                                                Amount.of(1),
                                                new Objects(
                                                        Zone.BATTLEFIELD,
                                                        new ObjectFilter.OfType(CardType.ARTIFACT))))),
                                Uses.ALWAYS)));
        assertFails(ARTIFACT, "You have this artifact enter as a copy of any artifact on the battlefield.");
        assertFails(ARTIFACT, "You may have this artifact enter as a copy of target artifact.");
        assertFails(ARTIFACT, "You may have this artifact enter as a copy of any artifact card in a graveyard.");
    }
}
