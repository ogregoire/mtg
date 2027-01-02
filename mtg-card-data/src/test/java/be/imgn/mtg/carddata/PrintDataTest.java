package be.imgn.mtg.carddata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.json.JsonParser;
import be.imgn.json.JsonWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PrintDataTest {
    private static final UUID CARD = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static PrintData print(String number, Finish finish, String typeLine) {
        return new PrintData(CARD, finish, "8ed", number, CARD, "Forest", typeLine, Rarity.COMMON, true, "white");
    }

    @Test
    void theIdentityIsTheCardOfScryfallAndTheFinish() {
        var foil = print("347★", Finish.FOIL, "Basic Land — Forest").id();

        assertThat(foil).hasToString("00000000-0000-0000-0000-000000000001:foil");
        assertThat(PrintId.parse(foil.toString())).isEqualTo(foil);
        assertThat(foil).isNotEqualTo(new PrintId(CARD, Finish.NONFOIL));
        assertThatThrownBy(() -> PrintId.parse("forest")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PrintId.parse(CARD + ":shiny")).hasMessageContaining("shiny");
    }

    @Test
    void tellsABasicLandByItsTypeLine() {
        assertThat(print("347", Finish.NONFOIL, "Basic Land — Forest").isBasicLand())
                .isTrue();
        assertThat(print("1", Finish.NONFOIL, "Basic Snow Land — Forest").isBasicLand())
                .isTrue();
        assertThat(print("2", Finish.NONFOIL, "Land").isBasicLand()).isFalse();
        assertThat(print("3", Finish.NONFOIL, "Creature — Basilisk").isBasicLand())
                .isFalse();
    }

    @Test
    void ordersPrintsAsACollectorDoes() {
        var prints = new ArrayList<>(List.of(
                print("S1", Finish.NONFOIL, "Land"),
                print("10★", Finish.FOIL, "Land"),
                print("9", Finish.FOIL, "Land"),
                print("10", Finish.NONFOIL, "Land"),
                print("9", Finish.NONFOIL, "Land")));
        prints.sort(PrintData.ORDER);

        assertThat(prints).extracting(PrintData::collectorNumber).containsExactly("9", "9", "10", "10★", "S1");
        assertThat(prints).extracting(PrintData::finish).startsWith(Finish.NONFOIL, Finish.FOIL, Finish.NONFOIL);
    }

    @Test
    void isWrittenAndReadAsJson() {
        var print = print("347★", Finish.FOIL, "Basic Land — Forest");

        var json = new JsonWriter().formatAs(PrintData.class, print);

        assertThat(new JsonParser().parseAs(PrintData.class, json)).isEqualTo(print);
    }

    @Test
    void knowsTheWordsOfScryfall() {
        assertThat(Rarity.of("mythic")).isEqualTo(Rarity.MYTHIC);
        assertThat(Finish.of("etched")).isEqualTo(Finish.ETCHED);
        assertThatThrownBy(() -> Rarity.of("legendary")).hasMessageContaining("legendary");
    }
}
