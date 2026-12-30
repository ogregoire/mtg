package be.imgn.mtg.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.carddata.CardData;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CardSyncTest {
    private static final Instant START = Instant.parse("2026-06-01T12:00:00Z");
    private static final String BEAR = "00000000-0000-0000-0000-000000000001";
    private static final String CLAW = "00000000-0000-0000-0000-000000000002";

    private final FakeScryfall scryfall = new FakeScryfall();
    private Path directory = Path.of("");

    @BeforeEach
    void setUp(@TempDir Path temporary) {
        directory = temporary;
        scryfall.publish("20260601", card(BEAR, "Bear", "en", "1ed", "Trample"), ruling(BEAR));
    }

    private SyncResult sync(Duration later, boolean force) throws IOException {
        var directories = new CardSync.Directories(
                directory.resolve("downloads"), directory.resolve("db"), directory.resolve("tmp"));
        var clock = Clock.fixed(START.plus(later), ZoneOffset.UTC);
        return new CardSync(scryfall, clock, Duration.ofDays(7), directories).sync(force);
    }

    private CardDatabase open() throws Exception {
        return CardDatabase.open(directory.resolve("db"), directory.resolve("tmp"));
    }

    private static String card(String id, String name, String language, String set, String text) {
        return """
                {"object":"card","oracle_id":"%s","name":"%s","lang":"%s","layout":"normal",\
                "mana_cost":"{G}",\
                "type_line":"Creature — Bear","oracle_text":"%s","power":"2","toughness":"2","set":"%s",\
                "set_name":"Set %s","set_type":"core","released_at":"2026-01-01",\
                "legalities":{"modern":"legal","vintage":"restricted",\
                "legacy":"banned","standard":"not_legal"}\
                }""".formatted(id, name, language, text, set, set);
    }

    private static String ruling(String id) {
        return """
                {"object":"ruling","oracle_id":"%s","source":"wotc","published_at":"2020-02-03","comment":"Yes."\
                }""".formatted(id);
    }

    @Test
    void storesEnglishCardsWithTheirSetsFormatsAndRulings() throws Exception {
        scryfall.publish(
                "20260601",
                String.join(
                        "\n",
                        card(BEAR, "Bear", "en", "1ed", "Trample"),
                        card(BEAR, "Bear", "en", "2ed", "Trample"),
                        card(CLAW, "Klaue", "de", "2ed", "")),
                ruling(BEAR));

        assertThat(sync(Duration.ZERO, false)).isEqualTo(new SyncResult.Filled(true, true, 1));

        try (var database = open()) {
            assertThat(database.names()).containsExactly("Bear");
            var bear = database.byName("bear").orElseThrow();
            assertThat(bear.faces().getFirst().oracleText()).isEqualTo("Trample");
            assertThat(database.sets()).extracting(CardSet::code).containsExactly("1ed", "2ed");
            assertThat(database.inFormat("modern")).containsExactly(bear);
            assertThat(database.formats()).containsExactly("legacy", "modern", "standard", "vintage");
            assertThat(database.legalities(bear))
                    .isEqualTo(Map.of(
                            "legacy", Legality.BANNED,
                            "modern", Legality.LEGAL,
                            "standard", Legality.NOT_LEGAL,
                            "vintage", Legality.RESTRICTED));
            assertThat(database.inFormat("vintage")).containsExactly(bear);
            assertThat(database.inFormat("legacy")).isEmpty();
            assertThat(database.inFormat("legacy", Set.of(Legality.BANNED))).containsExactly(bear);
            assertThat(database.rulings(bear)).extracting(Ruling::comment).containsExactly("Yes.");
        }
    }

    @Test
    void makesNoRequestWhileTheDataIsRecent() throws Exception {
        sync(Duration.ZERO, false);
        scryfall.requests.clear();

        assertThat(sync(Duration.ofDays(6), false)).isInstanceOf(SyncResult.UpToDate.class);
        assertThat(sync(Duration.ofHours(23), true)).isInstanceOf(SyncResult.UpToDate.class);
        assertThat(scryfall.requests).isEmpty();
    }

    @Test
    void rebuildsAMissingDatabaseWithoutARequest() throws Exception {
        sync(Duration.ZERO, false);
        scryfall.requests.clear();
        Files.delete(directory.resolve("db").resolve(CardDatabase.FILE));

        assertThat(sync(Duration.ofDays(1), false)).isEqualTo(new SyncResult.Filled(false, true, 1));
        assertThat(scryfall.requests).isEmpty();
    }

    @Test
    void populatesAnEmptyDatabase() throws Exception {
        sync(Duration.ZERO, false);
        scryfall.requests.clear();
        var file = directory.resolve("db").resolve(CardDatabase.FILE);
        Files.write(file, new byte[0]);
        assertThat(sync(Duration.ofDays(1), false)).isEqualTo(new SyncResult.Filled(false, false, 1));

        try (var connection = Sqlite.open(file, directory.resolve("tmp"), false);
                var statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM card");
        }
        assertThat(sync(Duration.ofDays(1), false)).isEqualTo(new SyncResult.Filled(false, false, 1));
        assertThat(sync(Duration.ofDays(1), false)).isInstanceOf(SyncResult.UpToDate.class);
        assertThat(scryfall.requests).isEmpty();
    }

    private void execute(Path file, String... statements) throws Exception {
        try (var connection = Sqlite.open(file, directory.resolve("tmp"), false);
                var statement = connection.createStatement()) {
            for (var sql : statements) {
                statement.execute(sql);
            }
        }
    }

    @Test
    void takesOverTheFileWithANumberInItsName() throws Exception {
        sync(Duration.ZERO, false);
        scryfall.requests.clear();
        var numbered = directory.resolve("db").resolve("cards-3.db");
        Files.move(directory.resolve("db").resolve(CardDatabase.FILE), numbered);
        execute(numbered, "PRAGMA user_version = 0");

        assertThat(sync(Duration.ofDays(1), false)).isInstanceOf(SyncResult.UpToDate.class);
        assertThat(numbered).doesNotExist();
        assertThat(scryfall.requests).isEmpty();
        try (var database = open()) {
            assertThat(database.inFormat("modern")).hasSize(1);
        }
    }

    @Test
    void upgradesVersion2WithTheCardsThatScryfallNoLongerHas() throws Exception {
        sync(Duration.ZERO, false);
        scryfall.requests.clear();
        var old = directory.resolve("db").resolve("cards-2.db");
        Files.move(directory.resolve("db").resolve(CardDatabase.FILE), old);
        // The tables of version 2, with a card that the bulk file does not have.
        execute(
                old,
                "PRAGMA user_version = 0",
                "DROP TABLE card_legality",
                "DROP TABLE format",
                "ALTER TABLE card DROP COLUMN is_current",
                "CREATE TABLE format (format TEXT, oracle_id TEXT, PRIMARY KEY (format, oracle_id)) WITHOUT ROWID",
                "INSERT INTO format SELECT 'modern', oracle_id FROM card",
                "INSERT INTO card SELECT '%s', 'Claw', replace(replace(data, '%s', '%s'), 'Bear', 'Claw') FROM card"
                        .formatted(CLAW, BEAR, CLAW));

        assertThat(sync(Duration.ofDays(1), false))
                .isEqualTo(new SyncResult.Updated(false, List.of(), List.of("Claw"), List.of()));
        assertThat(old).doesNotExist();
        assertThat(scryfall.requests).isEmpty();
        try (var database = open()) {
            assertThat(database.byName("Claw")).isPresent();
            assertThat(database.names()).containsExactly("Bear");
            assertThat(database.inFormat("modern")).extracting(CardData::name).containsExactly("Bear");
        }
    }

    @Test
    void keepsAnOldFileWithACardThatTheDatabaseDoesNotHave() throws Exception {
        sync(Duration.ZERO, false);
        var database = directory.resolve("db").resolve(CardDatabase.FILE);
        var old = directory.resolve("db").resolve("cards-3.db");
        Files.copy(database, old);
        execute(old, "INSERT INTO card VALUES ('%s', 'Claw', '{}', 1)".formatted(CLAW));
        sync(Duration.ofDays(1), false);
        assertThat(old).exists();
    }

    @Test
    void refusesADatabaseOfANewerVersion() throws Exception {
        sync(Duration.ZERO, false);
        var file = directory.resolve("db").resolve(CardDatabase.FILE);
        execute(file, "PRAGMA user_version = 99");
        var content = Files.readAllBytes(file);

        assertThatThrownBy(() -> sync(Duration.ofDays(8), false)).hasMessageContaining("Update the code");
        assertThatThrownBy(this::open).hasMessageContaining("Update the code");
        assertThat(file).hasBinaryContent(content);

        execute(file, "PRAGMA user_version = 2");
        assertThatThrownBy(this::open).hasMessageContaining("./mtg db sync");
    }

    @Test
    void downloadsOnlyWhatChangedAndReportsTheDifferences() throws Exception {
        sync(Duration.ZERO, false);
        scryfall.requests.clear();
        scryfall.publishCards(
                "20260608", card(BEAR, "Bear", "en", "1ed", "Flying") + "\n" + card(CLAW, "Claw", "en", "2ed", ""));

        assertThat(sync(Duration.ofDays(7), false))
                .isEqualTo(new SyncResult.Updated(
                        true,
                        List.of("Claw"),
                        List.of(),
                        List.of(new SyncResult.Change("Bear", List.of("oracle text: \"Trample\" -> \"Flying\"")))));
        assertThat(scryfall.requests).hasSize(2).noneMatch(request -> request.contains("rulings"));
        try (var files = Files.list(directory.resolve("downloads"))) {
            assertThat(files.map(file -> String.valueOf(file.getFileName())))
                    .containsExactlyInAnyOrder(
                            "default-cards-20260608.jsonl.gz", "rulings-20260601.jsonl.gz", "scryfall.json");
        }
    }

    @Test
    void keepsTheCardsThatScryfallNoLongerHas() throws Exception {
        sync(Duration.ZERO, false);
        scryfall.publish("20260608", card(CLAW, "Claw", "en", "2ed", ""), ruling(CLAW));
        assertThat(sync(Duration.ofDays(7), false))
                .isEqualTo(new SyncResult.Updated(true, List.of("Claw"), List.of("Bear"), List.of()));

        scryfall.publish("20260615", card(CLAW, "Claw", "en", "2ed", "Haste"), ruling(CLAW));
        assertThat(sync(Duration.ofDays(14), false))
                .isInstanceOfSatisfying(
                        SyncResult.Updated.class,
                        updated -> assertThat(updated.removed()).isEmpty());
        try (var database = open()) {
            var bear = database.byName("Bear").orElseThrow();
            assertThat(database.legalities(bear)).containsEntry("modern", Legality.LEGAL);
            assertThat(database.rulings(bear)).hasSize(1);
            assertThat(database.names()).containsExactly("Claw");
            assertThat(database.inFormat("modern")).extracting(CardData::name).containsExactly("Claw");
            assertThat(database.sets()).extracting(CardSet::cards).containsExactly(0, 1);
        }

        scryfall.publish("20260622", card(BEAR, "Bear", "en", "1ed", "Trample"), ruling(BEAR));
        assertThat(sync(Duration.ofDays(21), false))
                .isEqualTo(new SyncResult.Updated(true, List.of("Bear"), List.of("Claw"), List.of()));
    }

    @Test
    void reportsCardsThatAreBannedOrUnbanned() throws Exception {
        sync(Duration.ZERO, false);
        var banned =
                card(BEAR, "Bear", "en", "1ed", "Trample").replace("\"modern\":\"legal\"", "\"modern\":\"banned\"");
        scryfall.publishCards("20260608", banned);
        assertThat(changes(sync(Duration.ofDays(7), false)))
                .containsExactly(new SyncResult.Change("Bear", List.of("legality in Modern: legal -> banned")));

        scryfall.publishCards("20260615", card(BEAR, "Bear", "en", "1ed", "Trample"));
        assertThat(changes(sync(Duration.ofDays(14), false)))
                .containsExactly(new SyncResult.Change("Bear", List.of("legality in Modern: banned -> legal")));
    }

    private static List<SyncResult.Change> changes(SyncResult result) {
        return result instanceof SyncResult.Updated updated ? updated.changed() : List.of();
    }

    @Test
    void aFailedSyncKeepsTheDataAndIsNotRepeatedImmediately() throws Exception {
        sync(Duration.ZERO, false);
        scryfall.publishCards("20260608", "{\"object\":\"card\"}");
        assertThatThrownBy(() -> sync(Duration.ofDays(7), false)).isNotNull();

        try (var database = open()) {
            assertThat(database.byName("Bear")).map(CardData::name).contains("Bear");
        }

        scryfall.broken = true;
        assertThatThrownBy(() -> sync(Duration.ofDays(15), false)).hasMessageContaining("broken");
        scryfall.requests.clear();
        assertThat(sync(Duration.ofDays(15).plusMinutes(5), false)).isInstanceOf(SyncResult.WaitAfterFailure.class);
        assertThat(scryfall.requests).isEmpty();
    }

    /** Serves bulk files that the test publishes. */
    private static final class FakeScryfall implements ScryfallWeb {
        private final List<String> requests = new ArrayList<>();
        private String cardsVersion = "";
        private String cards = "";
        private String rulingsVersion = "";
        private String rulings = "";
        private boolean broken;

        void publish(String version, String newCards, String newRulings) {
            publishCards(version, newCards);
            rulingsVersion = version;
            rulings = newRulings;
        }

        void publishCards(String version, String newCards) {
            cardsVersion = version;
            cards = newCards;
        }

        @Override
        public byte[] get(URI address) throws IOException {
            requests.add(address.toString());
            if (broken) {
                throw new IOException("broken");
            }
            return "{\"object\":\"list\",\"data\":[%s,%s]}"
                    .formatted(file("default_cards", cardsVersion), file("rulings", rulingsVersion))
                    .getBytes(StandardCharsets.UTF_8);
        }

        private static String file(String type, String version) {
            return """
                    {"type":"%s","updated_at":"%s-%s-%sT00:00:00.000+00:00",\
                    "jsonl_download_uri":"https://data.example/%s-%s.jsonl.gz"}""".formatted(
                            type,
                            version.substring(0, 4),
                            version.substring(4, 6),
                            version.substring(6),
                            type.replace('_', '-'),
                            version);
        }

        @Override
        public void download(URI address, Path file) throws IOException {
            requests.add(address.toString());
            var content = address.toString().contains("rulings") ? rulings : cards;
            try (var out = new GZIPOutputStream(Files.newOutputStream(file))) {
                out.write(content.getBytes(StandardCharsets.UTF_8));
            }
        }
    }
}
