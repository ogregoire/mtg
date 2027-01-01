package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.fixtures.Fixtures;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Parses every card that the tests use, except those listed as still to come. */
class FixturesTest {
    private static final Path DIRECTORY = Path.of("..", "mtg-fixtures", "src", "main", "resources");

    @Test
    @Rule("108.1")
    void parsesEveryCardOfTheCompletedSets() throws Exception {
        var failed = cards().stream()
                .filter(card -> new CardParser().parse(card) instanceof ParseResult.Failed)
                .map(CardData::name)
                .toList();

        assertThat(failed).containsExactlyInAnyOrderElementsOf(stillToCome());
    }

    /** The cards of the sets that are not complete yet, whose text does not parse: one name on each line. */
    private static List<String> stillToCome() throws IOException {
        try (var names = FixturesTest.class.getResourceAsStream("unparsed-fixtures.txt")) {
            return new String(names.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .toList();
        }
    }

    static List<CardData> cards() throws IOException {
        try (var files = Files.walk(DIRECTORY)) {
            return files.map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(".json"))
                    .map(name -> Fixtures.card(name.substring(0, name.length() - ".json".length())))
                    .toList();
        }
    }
}
