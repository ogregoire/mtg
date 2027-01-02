package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Exiling;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Reads the cards that are exiled face down, and who may look at them and play them. */
class FaceDownExilePhrasesTest {
    private static final Selection.OfPlayers ALL = new Selection.EachPlayer(PlayerGroup.ALL);
    private static final Selection.FromEvent DRAWING = new Selection.FromEvent(EventRole.PLAYER);
    private static final Selection.ExiledWith WITH_THIS = new Selection.ExiledWith(new Selection.This());
    private static final String DRAW = "If a player would draw a card, that player exiles the top card of one of their"
            + " opponents' libraries face down instead.";
    private static final String LOOK = "Each player may look at cards they exiled with this enchantment";
    private static final String PLAY = "may play lands and cast spells from among those cards.";

    private static List<WrittenAbility> abilities(ParseResult result) {
        assertThat(result).isInstanceOf(ParseResult.Parsed.class);
        return ((Layout.Normal) ((ParseResult.Parsed) result).definition().layout())
                .face()
                .abilities();
    }

    private static ParseResult parse(String text) {
        var face = new FaceData("Test Card", "", "Enchantment", text, null, null, null, null, List.of());
        return new CardParser().parse(new CardData(new UUID(0, 0), "Test Card", "normal", List.of(face)));
    }

    private static Ability always(Continuous... effects) {
        return new Ability.Static(new Condition.Always(), List.of(effects));
    }

    private static Continuous insteadOfDraw(Exiling... exiling) {
        var tops = new Selection.Top(Amount.of(1), new PlayerZone.Library(new Selection.OpponentsOf(DRAWING)));
        return new Continuous.Replace(
                new EventPattern.CardDraw(ALL),
                new Replacement.DoInstead(List.of(new Effect.Move(
                        new Selection.Chosen(DRAWING, Amount.of(1), tops), new Destination.Exile(List.of(exiling))))),
                Uses.ALWAYS);
    }

    @Test
    @Rule({"406.3", "607.2b", "614.1a", "701.18b"})
    void sharedFateExilesFaceDownAndLetsEachPlayerPlayWhatTheyExiled() {
        var own = new Selection.Every(new Objects(
                Zone.EXILE,
                new ObjectFilter.AllOf(List.of(new ObjectFilter.ExiledBy(new Selection.CurrentPlayer()), WITH_THIS))));

        assertThat(abilities(new CardParser().parse(Fixtures.card("Shared Fate"))))
                .containsExactly(
                        always(insteadOfDraw(new Exiling.By(DRAWING), new Exiling.FaceDown())),
                        always(new Continuous.MayLookAt(ALL, own), new Continuous.MayPlay(ALL, own)));
    }

    @Test
    @Rule("406.3")
    void aCardThatIsNotSaidToBeFaceDownIsExiledAsTheRulesSay() {
        assertThat(abilities(parse(DRAW.replace(" face down", ""))))
                .containsExactly(always(insteadOfDraw(new Exiling.By(DRAWING))));
    }

    @Test
    @Rule({"406.3", "607.2b"})
    void youMayLookAtAndPlayTheCardsExiledWithThis() {
        var you = new Selection.You();

        assertThat(abilities(parse("You may look at the cards exiled with this enchantment, and you " + PLAY)))
                .containsExactly(
                        always(new Continuous.MayLookAt(you, WITH_THIS), new Continuous.MayPlay(you, WITH_THIS)));
        assertThat(abilities(parse("You may look at cards exiled with this enchantment.")))
                .containsExactly(always(new Continuous.MayLookAt(you, WITH_THIS)));
    }

    @Test
    void otherWordsAreNotUnderstood() {
        assertThat(parse(DRAW.replace("face down", "face up"))).isInstanceOf(ParseResult.Failed.class);
        assertThat(parse(DRAW.replace("one of their opponents' libraries", "their library")))
                .isInstanceOf(ParseResult.Failed.class);
        // "You" are not "they", so nothing says who may play.
        assertThat(parse(LOOK + ", and you " + PLAY)).isInstanceOf(ParseResult.Failed.class);
        assertThat(parse(LOOK + ", and they may play lands from among those cards."))
                .isInstanceOf(ParseResult.Failed.class);
        assertThat(parse("Each player may look at cards they exiled.")).isInstanceOf(ParseResult.Failed.class);
    }
}
