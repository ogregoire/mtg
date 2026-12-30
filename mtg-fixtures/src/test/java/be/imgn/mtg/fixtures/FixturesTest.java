package be.imgn.mtg.fixtures;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
}
