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
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Exiling;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Skipped;
import be.imgn.mtg.oracle.effect.Uses;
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
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Extreme;
import be.imgn.mtg.oracle.value.GuessOutcome;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Reads coins that are won, lost and ignored, guesses, chosen steps and phases, and extra turns. */
class MirrodinProcessesTest {
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.OfPlayers THAT_PLAYER = new Selection.FromEvent(EventRole.PLAYER);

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

    private static void assertParses(String typeLine, String text) {
        assertThat(parse(typeLine, text)).isInstanceOf(ParseResult.Parsed.class);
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

    private static Condition wins(int flips) {
        return new Condition.Compare(new Amount.FlipsWon(YOU), Comparison.AT_LEAST, Amount.of(flips));
    }

    @Test
    @Rule({"614.1a", "705.3"})
    void twoCoinsAreFlippedInsteadOfOne() {
        assertThat(abilities("Krark's Thumb"))
                .containsExactly(new Ability.Static(
                        new Condition.Always(),
                        List.of(new Continuous.Replace(
                                new EventPattern.CoinFlip(YOU),
                                new Replacement.DoInstead(List.of(
                                        new Effect.FlipCoins(YOU, Amount.of(2)),
                                        new Effect.IgnoreCoins(YOU, Amount.of(1)))),
                                Uses.ALWAYS))));
        assertParses("Artifact", "If you would flip a coin, instead flip three coins and ignore two.");
        assertFails("Artifact", "If you would flip a coin, instead flip two coins.");
        assertFails("Artifact", "If you would flip a coin, instead flip two coins and keep one.");
        assertFails("Artifact", "If an opponent would flip a coin, instead flip two coins and ignore one.");
    }

    @Test
    @Rule({"608.2c", "608.2d", "705.2"})
    void coinsAreFlippedUntilOneIsLostOrThePlayerStops() {
        var plain = instructions(abilities("Fiery Gambit").getFirst());

        assertThat(plain.subjects())
                .containsExactly(new Target(
                        Amount.of(1), new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.CREATURE))));
        assertThat(plain.effects())
                .containsExactly(
                        new Effect.Repeat(
                                List.of(new Effect.FlipCoins(YOU, Amount.of(1))),
                                new Condition.AnyOf(
                                        List.of(new Condition.LostFlip(YOU), new Condition.ChoosesToStop(YOU)))),
                        new Effect.If(new Condition.LostFlip(YOU), List.of(new Effect.HasNoEffect()), List.of()),
                        new Effect.If(
                                wins(1),
                                List.of(new Effect.DealDamage(THIS, Amount.of(3), new Selection.Subject(0))),
                                List.of()),
                        new Effect.If(
                                wins(2),
                                List.of(new Effect.DealDamage(
                                        THIS, Amount.of(6), new Selection.EachPlayer(PlayerGroup.OPPONENTS))),
                                List.of()),
                        new Effect.If(
                                wins(3),
                                List.of(
                                        new Effect.Draw(YOU, Amount.of(9)),
                                        new Effect.Untap(new Selection.Every(new Objects(
                                                Zone.BATTLEFIELD,
                                                new ObjectFilter.AllOf(List.of(
                                                        new ObjectFilter.OfType(CardType.LAND),
                                                        new ObjectFilter.ControlledBy(YOU))))))),
                                List.of()));
    }

    @Test
    @Rule("705.2")
    void aSeriesOfFlipsNeedsAnEndThatIsUnderstood() {
        var parsed = (ParseResult.Parsed) parse("Sorcery", "Flip a coin until you lose a flip.");
        var plain = instructions(((Layout.Normal) parsed.definition().layout())
                .face()
                .abilities()
                .getFirst());

        assertThat(plain.effects())
                .containsExactly(new Effect.Repeat(
                        List.of(new Effect.FlipCoins(YOU, Amount.of(1))), new Condition.LostFlip(YOU)));
        assertFails("Sorcery", "Flip a coin until you win a flip.");
        assertFails("Sorcery", "Flip a coin until you lose a flip or choose to go on flipping.");
        assertFails("Sorcery", "Flip a coin until you lose a flip. If you lose a flip, ~ has an effect.");
        assertFails("Sorcery", "Flip a coin until you lose a flip. If you win one or fewer flips, draw a card.");
    }

    @Test
    @Rule({"201.4", "608.2d"})
    void anOpponentGuessesWhetherTheNamedCardIsInYourHand() {
        var plain = instructions(abilities("Liar's Pendulum").getFirst());
        var opponent = new Selection.Subject(0);
        var hand = new PlayerZone.Hand(YOU);

        assertThat(plain.subjects())
                .containsExactly(new Target(Amount.of(1), new TargetKind.Players(PlayerGroup.OPPONENTS)));
        assertThat(plain.effects())
                .containsExactly(
                        new Effect.ChooseCardName(YOU),
                        new Effect.Guess(
                                opponent,
                                new Condition.Exists(
                                        new Objects(hand, new ObjectFilter.WithName(new NameChoice.ChosenCardName())))),
                        new Effect.May(
                                YOU,
                                List.of(
                                        new Effect.Reveal(
                                                YOU, new Selection.Every(new Objects(hand, new ObjectFilter.Any()))),
                                        new Effect.If(
                                                new Condition.Guessed(opponent, GuessOutcome.WRONG),
                                                List.of(new Effect.Draw(YOU, Amount.of(1))),
                                                List.of()))));
        var start = "{2}, {T}: Choose a card name. Target opponent guesses whether a card with that name is in your"
                + " hand. You may reveal your hand. ";
        assertParses("Artifact", start + "If you do and your opponent guessed right, draw a card.");
        assertFails("Artifact", start + "If you do and your opponent guessed, draw a card.");
        assertFails("Artifact", start + "If you do or your opponent guessed wrong, draw a card.");
        assertFails(
                "Artifact",
                "{2}, {T}: Choose a card name. Target opponent guesses whether a card with that name is in your"
                        + " library. You may reveal your hand. If you do and your opponent guessed wrong, draw a"
                        + " card.");
        // Nobody guessed, so "your opponent" is nobody.
        assertFails(
                "Artifact",
                "{2}, {T}: Choose a card name. You may reveal your hand. If you do and your opponent guessed wrong,"
                        + " draw a card.");
    }

    @Test
    @Rule({"505.1", "608.2d", "614.10"})
    void thePlayerChoosesAStepOrPhaseAndSkipsEachInstanceOfIt() {
        var ability = (Ability.Triggered) abilities("Fatespinner").getFirst();

        assertThat(ability.event())
                .isEqualTo(
                        new EventPattern.StepBegins(TurnPart.UPKEEP, new Selection.EachPlayer(PlayerGroup.OPPONENTS)));
        assertThat(instructions(ability).effects())
                .containsExactly(
                        new Effect.ChooseStepOrPhase(
                                THAT_PLAYER,
                                List.of(
                                        new TurnPeriod.Step(TurnPart.DRAW),
                                        new TurnPeriod.MainPhase(),
                                        new TurnPeriod.Phase(Phase.COMBAT))),
                        new Effect.Skip(
                                THAT_PLAYER, new Skipped.EachThisTurn(new TurnPeriodChoice.ChosenStepOrPhase())));
        var start = "At the beginning of each opponent's upkeep, that player chooses draw step, main phase, or combat"
                + " phase. ";
        assertFails("Creature — Human Wizard", start + "The player skips the chosen step or phase this turn.");
        assertFails("Creature — Human Wizard", start + "The player skips each instance of the chosen step or phase.");
        assertFails(
                "Creature — Human Wizard",
                "At the beginning of each opponent's upkeep, that player chooses draw step, main phase, or end"
                        + " phase. The player skips each instance of the chosen step or phase this turn.");
    }

    @Test
    @Rule({"500.11", "614.10a"})
    void aPlayerSkipsTheNextStepOrPhaseOfAKind() {
        var parsed = (ParseResult.Parsed) parse("Sorcery", "Target player skips their next draw step.");
        var plain = instructions(((Layout.Normal) parsed.definition().layout())
                .face()
                .abilities()
                .getFirst());

        assertThat(plain.effects())
                .containsExactly(new Effect.Skip(
                        new Selection.Subject(0), new Skipped.Next(new TurnPeriod.Step(TurnPart.DRAW))));
        assertFails("Sorcery", "Target player skips their next untap phase.");
    }

    @Test
    @Rule({"500.7", "608.2c"})
    void theTiedPlayersRepeatTheProcessInTheOrderOfTheCard() {
        var ability = (Ability.Triggered) abilities("Timesifter").getFirst();
        var compared = new Selection.JustExiled();
        var greatest =
                new Objects(Zone.EXILE, new ObjectFilter.WithExtreme(Extreme.GREATEST, Stat.MANA_VALUE, compared));
        var tied = new Condition.Tied(Extreme.GREATEST, Stat.MANA_VALUE, compared);
        var everyone = new Selection.EachPlayer(PlayerGroup.ALL);
        var tiedPlayers = new Selection.TiedPlayers();

        assertThat(ability.event())
                .isEqualTo(new EventPattern.StepBegins(TurnPart.UPKEEP, new Selection.ActivePlayer()));
        assertThat(instructions(ability).subjects()).isEmpty();
        assertThat(instructions(ability).effects())
                .containsExactly(
                        new Effect.Move(
                                new Selection.Top(Amount.of(1), new PlayerZone.Library(everyone)),
                                new Destination.Exile(List.of(new Exiling.By(everyone)))),
                        new Effect.TakeExtraTurn(
                                new Selection.WhoExiled(new Selection.Every(greatest)), new TurnReference.ThisTurn()),
                        new Effect.If(
                                tied,
                                List.of(new Effect.Repeat(
                                        List.of(new Effect.Move(
                                                new Selection.Top(Amount.of(1), new PlayerZone.Library(tiedPlayers)),
                                                new Destination.Exile(List.of(new Exiling.By(tiedPlayers))))),
                                        new Condition.Unless(tied))),
                                List.of()));
        var start = "At the beginning of each upkeep, each player exiles the top card of their library. The player who"
                + " exiled the card with the greatest mana value takes an extra turn after this one. ";
        assertFails("Artifact", start);
        assertFails(
                "Artifact",
                start + "If two or more players' cards are tied for greatest, the tied players repeat this process.");
        assertFails(
                "Artifact",
                "At the beginning of each upkeep, each player exiles the top card of their library. The player who"
                        + " exiled the card with the greatest mana value takes an extra turn. If two or more players'"
                        + " cards are tied for greatest, the tied players repeat this process until the tie is"
                        + " broken.");
    }

    @Test
    @Rule({"406.2", "701.13a"})
    void thePlayerWhomTheCardNamesExiles() {
        var ability = (Ability.Activated) abilities("Scrabbling Claws").getFirst();
        var player = new Selection.Subject(0);

        assertThat(instructions(ability).effects())
                .containsExactly(new Effect.Move(
                        new Selection.Chosen(
                                player,
                                Amount.of(1),
                                new Objects(new PlayerZone.Graveyard(player), new ObjectFilter.Any())),
                        new Destination.Exile(List.of(new Exiling.By(player)))));
        // "Exile target card from a graveyard" names nobody.
        assertThat(instructions((Ability.Activated)
                                abilities("Scrabbling Claws").get(1))
                        .effects()
                        .getFirst())
                .isEqualTo(new Effect.Move(player, new Destination.Exile()));
        assertFails("Artifact", "{T}: Target player exiles a card from graveyard.");
    }

    @Test
    @Rule({"724.1", "724.1b"})
    void controllingAPlayerDuringTheirNextTurnIsAnEffectOnTheTarget() {
        var ability = (Ability.Activated) abilities("Mindslaver").getFirst();

        assertThat(instructions(ability).subjects())
                .containsExactly(new Target(Amount.of(1), new TargetKind.Players(PlayerGroup.ALL)));
        assertThat(instructions(ability).effects())
                .containsExactly(new Effect.ControlPlayer(
                        YOU, new Selection.Subject(0), new TurnReference.NextTurnOf(new Selection.Subject(0))));
    }

    @Test
    @Rule("724.1")
    void controlOfAPlayerNeedsTheTurnOfThatPlayer() {
        assertParses("Sorcery", "You control target opponent during their next turn.");
        assertFails("Sorcery", "You control target player during your next turn.");
        assertFails("Sorcery", "You control target player during that player's next upkeep.");
        assertFails("Sorcery", "You control target player.");
        assertFails("Sorcery", "Target player controls you during that player's next turn.");
    }
}
