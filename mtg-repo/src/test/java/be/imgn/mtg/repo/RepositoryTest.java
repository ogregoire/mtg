package be.imgn.mtg.repo;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.cli.SetList;
import be.imgn.mtg.cli.TestResults;
import be.imgn.mtg.cli.Workspace;
import be.imgn.mtg.db.CardDatabase;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.parser.CardParser;
import be.imgn.mtg.parser.ParseResult;
import be.imgn.mtg.rules.CitationCheck;
import be.imgn.mtg.rules.Citations;
import be.imgn.mtg.rules.RulesLibrary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Compares the repository with the card data and the rules that were downloaded last. */
@Tag("repo")
class RepositoryTest {
    private static final Workspace WORKSPACE = Workspace.of(Path.of(".."));
    private static final Path FIXTURES = Path.of("../mtg-fixtures/src/main/resources");
    private static final String JSON = ".json";

    private static CardDatabase database;

    @BeforeAll
    static void openDatabase() throws Exception {
        database = CardDatabase.open(WORKSPACE.database(), WORKSPACE.temporary());
    }

    @AfterAll
    static void closeDatabase() throws Exception {
        database.close();
    }

    /** Returns the Modern-legal cards of the sets that are marked as complete. */
    private static List<CardData> completedCards() throws Exception {
        var legal = new HashSet<>(database.inFormat("modern"));
        var codes = SetList.read(WORKSPACE).stream()
                .filter(SetList.Entry::isComplete)
                .map(SetList.Entry::code)
                .toList();
        var cards = new ArrayList<CardData>();
        for (var set : database.sets()) {
            if (codes.stream().anyMatch(set.code()::equalsIgnoreCase)) {
                database.inSet(set).stream().filter(legal::contains).forEach(cards::add);
            }
        }
        return cards;
    }

    @Test
    void theCardsOfTheCompletedSetsStillParse() throws Exception {
        var parser = new CardParser();
        assertThat(completedCards())
                .as("cards of completed sets that no longer parse: see ./mtg parse <card>, and the skill change-model")
                .filteredOn(card -> parser.parse(card) instanceof ParseResult.Failed)
                .extracting(CardData::name)
                .isEmpty();
    }

    @Test
    void theCardsOfTheCompletedSetsStillWork() throws Exception {
        var results = new TestResults(WORKSPACE).lastRun();
        assertThat(completedCards())
                .as("cards of completed sets without a test that passes: see ./mtg test <card>")
                .extracting(CardData::name)
                .filteredOn(card -> !results.containsKey(card)
                        || !results.get(card).stream().allMatch(TestResults.Result::passed))
                .isEmpty();
    }

    @Test
    void theFixturesMatchTheCardData() throws Exception {
        var outdated = new ArrayList<String>();
        try (var files = Files.walk(FIXTURES)) {
            for (var file : files.map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(JSON))
                    .sorted()
                    .toList()) {
                var fixture = Fixtures.card(file.substring(0, file.length() - JSON.length()));
                if (!database.byName(fixture.name()).filter(fixture::equals).isPresent()) {
                    outdated.add(fixture.name());
                }
            }
        }
        assertThat(outdated)
                .as("fixtures that differ from the card data: refresh them with ./mtg db fixtures <card>, and follow"
                        + " the skill new-card-data")
                .isEmpty();
    }

    @Test
    void theCitedRulesDidNotChange() {
        var library = new RulesLibrary(WORKSPACE.root().resolve("docs/rules"));
        var problems = CitationCheck.check(
                Citations.in(WORKSPACE.root()), library.version(library.checkedVersion()), library.latest());
        assertThat(problems)
                .as("cited rules that disappeared or changed: follow the skill new-rules")
                .isEmpty();
    }
}
