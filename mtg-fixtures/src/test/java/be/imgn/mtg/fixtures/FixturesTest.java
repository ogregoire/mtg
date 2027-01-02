package be.imgn.mtg.fixtures;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintId;
import org.junit.jupiter.api.Test;

class FixturesTest {
    @Test
    void readsACard() {
        var card = Fixtures.card("Grizzly Bears");

        assertThat(card.name()).isEqualTo("Grizzly Bears");
        assertThat(card.faces()).singleElement().satisfies(face -> {
            assertThat(face.manaCost()).isEqualTo("{1}{G}");
            assertThat(face.typeLine()).isEqualTo("Creature — Bear");
            assertThat(face.power()).isEqualTo("2");
        });
    }

    @Test
    void saysHowToCreateAMissingFixture() {
        assertThatThrownBy(() -> Fixtures.card("No Such Card"))
                .hasMessageContaining("./mtg db fixtures \"No Such Card\"");
    }

    @Test
    void namesFilesAfterCards() {
        assertThat(Fixtures.fileName("Urza's Power Plant")).isEqualTo("urzas-power-plant.json");
        assertThat(Fixtures.fileName("Fire // Ice")).isEqualTo("fire-ice.json");
    }

    @Test
    void readsThePrintsOfASet() {
        var prints = Fixtures.prints("8ED");

        assertThat(prints).hasSize(708).isSortedAccordingTo(PrintData.ORDER);
        assertThat(prints).filteredOn(PrintData::booster).hasSize(700);
        assertThat(prints)
                .filteredOn(print -> print.name().equals("Forest"))
                .extracting(PrintData::collectorNumber)
                .containsExactly("347", "347★", "348", "348★", "349", "349★", "350", "350★");
        assertThatThrownBy(() -> Fixtures.prints("zzz")).hasMessageContaining("./mtg db fixtures -s zzz");
    }

    @Test
    void thePrintsAreASource() {
        var source = Fixtures.printSource("8ed");
        var print = source.prints("8ED").getFirst();

        assertThat(source.print(print.id())).contains(print);
        assertThat(source.prints("mrd")).isEmpty();
        assertThat(source.print(new PrintId(print.oracleId(), Finish.ETCHED))).isEmpty();
    }
}
