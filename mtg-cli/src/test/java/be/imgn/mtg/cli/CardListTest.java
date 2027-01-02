package be.imgn.mtg.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.cli.CardList.Option;
import be.imgn.mtg.fixtures.Fixtures;
import java.util.List;
import org.junit.jupiter.api.Test;

class CardListTest {
    private static final List<CardData> CARDS =
            List.of(Fixtures.card("Venser, Shaper Savant"), Fixtures.card("Shock"), Fixtures.card("Giant Growth"));

    private static List<String> shown(String... arguments) {
        return CardList.parse(List.of(arguments), Option.RAW).shown(CARDS).stream()
                .map(CardData::name)
                .toList();
    }

    private static void assertRejected(String message, String... arguments) {
        assertThatThrownBy(() -> CardList.parse(List.of(arguments), Option.RAW))
                .isInstanceOf(CommandException.class)
                .hasMessageContaining(message);
    }

    @Test
    void sortsByNameOrSize() {
        assertThat(shown("-f", "modern")).containsExactly("Giant Growth", "Shock", "Venser, Shaper Savant");
        assertThat(shown("-f", "modern", "--by-size"))
                .containsExactly("Shock", "Giant Growth", "Venser, Shaper Savant");
    }

    @Test
    void searchesTheTextAsShown() {
        assertThat(shown("-s", "8ed", "--text", "~ DEALS")).containsExactly("Shock");
        assertThat(shown("-s", "8ed", "--raw", "--text", "Shock deals")).containsExactly("Shock");
        assertThat(shown("-s", "8ed", "--raw", "--text", "~ deals")).isEmpty();
    }

    @Test
    void keepsTheCardsThatDoNotParse() {
        assertThat(shown("-s", "8ed", "--unparsed")).containsExactly("Venser, Shaper Savant");
    }

    @Test
    void rejectsArgumentsThatContradictEachOther() {
        assertRejected("between quotes: \"Giant Growth\"", "Giant", "Growth");
        assertRejected("cannot be combined with options", "Shock", "--by-name");
        assertRejected("need a set (-s) or a format (-f)", "--unparsed");
        assertRejected("--by-name and --by-size cannot be combined", "-s", "8ed", "--by-name", "--by-size");
        assertRejected("--text needs a value", "-s", "8ed", "--text");
        assertRejected("Did you mean \"--by-size\"?", "-s", "8ed", "--by-siz");
    }
}
