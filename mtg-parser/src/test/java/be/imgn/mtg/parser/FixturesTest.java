package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.fixtures.Fixtures;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

/** Parses every card that the tests use. */
class FixturesTest {
    private static final Path DIRECTORY = Path.of("..", "mtg-fixtures", "src", "main", "resources");

    @Test
    @Rule("108.1")
    void parsesEveryCardOfTheCompletedSets() throws Exception {
        var failed = new ArrayList<String>();
        try (var files = Files.walk(DIRECTORY)) {
            for (var file : files.map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(".json"))
                    .toList()) {
                var card = Fixtures.card(file.substring(0, file.length() - ".json".length()));
                if (new CardParser().parse(card) instanceof ParseResult.Failed) {
                    failed.add(card.name());
                }
            }
        }

        // These belong to sets that are still to come.
        assertThat(failed)
                .containsExactlyInAnyOrder(
                        "Koma, Cosmos Serpent",
                        "Relentless Rats",
                        "Squadron Hawk",
                        "Treasure Map // Treasure Cove",
                        "Venser, Shaper Savant");
    }
}
