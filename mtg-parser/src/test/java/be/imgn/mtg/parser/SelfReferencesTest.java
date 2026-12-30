package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.fixtures.Fixtures;
import org.junit.jupiter.api.Test;

/** Each test shows a real card whose text calls something by the name of the card. */
class SelfReferencesTest {
    private static String text(String card) {
        return CardParser.text(Fixtures.card(card).faces().getFirst());
    }

    @Test
    @Rule("201.5")
    void replacesTheFullName() {
        assertThat(text("Shock")).isEqualTo("~ deals 2 damage to any target.");
        assertThat(text("Maro"))
                .isEqualTo("~'s power and toughness are each equal to the number of cards in your hand.");
    }

    @Test
    @Rule("201.5")
    void replacesANameThatIsAlsoASubtypeOnlyWhereItCannotBeOne() {
        assertThat(text("Nightmare"))
                .endsWith("\n~'s power and toughness are each equal to the number of Swamps you control.");
        assertThat(text("Forest")).isEqualTo("({T}: Add {G}.)");
    }

    @Test
    @Rule("201.5c")
    void replacesTheShortNameOfALegendaryCard() {
        assertThat(text("Nori, Teller of Tales")).startsWith("Whenever ~ attacks, ");
        assertThat(text("Crovax, Ascendant Hero")).endsWith("Return ~ to its owner's hand.");
    }

    @Test
    void keepsAShortNameThatIsPartOfAnotherName() {
        assertThat(text("Koma, Cosmos Serpent")).contains("named Koma's Coil.").contains("• ~ gains indestructible");
    }

    @Test
    void keepsAShortNameThatIsASubtype() {
        assertThat(text("Venser, Shaper Savant")).contains("When Venser enters");
    }

    @Test
    @Rule("201.2")
    void keepsANameThatIsUsedAsAName() {
        assertThat(text("Relentless Rats")).contains("named Relentless Rats.").doesNotContain("~");
        assertThat(text("Squadron Hawk")).contains("cards named Squadron Hawk,").doesNotContain("~");
    }

    @Test
    void keepsTheNameOfAnotherFace() {
        var back = Fixtures.card("Treasure Map // Treasure Cove").faces().getLast();
        assertThat(CardParser.text(back)).startsWith("(Transforms from Treasure Map.)");
    }

    @Test
    void replacesOnlyWholeWords() {
        assertThat(SelfReferences.replace("Shock", false, "Shocking. Shock-like. Aftershock. Shock."))
                .isEqualTo("Shocking. Shock-like. Aftershock. ~.");
    }
}
