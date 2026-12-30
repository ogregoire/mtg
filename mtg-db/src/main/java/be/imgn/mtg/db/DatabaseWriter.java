package be.imgn.mtg.db;

import be.imgn.gaia.core.io.ByteReader;
import be.imgn.json.JsonParser;
import be.imgn.json.JsonWriter;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.db.json.ScryfallCard;
import be.imgn.mtg.db.json.ScryfallRuling;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

/** Fills a new database from bulk files, one card at a time. */
final class DatabaseWriter {
    private static final int BUFFER = 1 << 16;
    private static final List<String> TABLES = List.of(
            "CREATE TABLE card (oracle_id TEXT PRIMARY KEY, name TEXT NOT NULL, data TEXT NOT NULL) WITHOUT ROWID",
            "CREATE TABLE face (name TEXT NOT NULL COLLATE NOCASE, oracle_id TEXT NOT NULL)",
            "CREATE TABLE printing (set_code TEXT, oracle_id TEXT, PRIMARY KEY (set_code, oracle_id)) WITHOUT ROWID",
            "CREATE TABLE format (format TEXT, oracle_id TEXT, PRIMARY KEY (format, oracle_id)) WITHOUT ROWID",
            "CREATE TABLE card_set (code TEXT PRIMARY KEY, name TEXT, type TEXT, released_at TEXT) WITHOUT ROWID",
            "CREATE TABLE ruling (oracle_id TEXT NOT NULL, published_at TEXT NOT NULL, comment TEXT NOT NULL)",
            "CREATE TABLE source (file TEXT PRIMARY KEY) WITHOUT ROWID");
    private static final List<String> INDEXES = List.of(
            "CREATE INDEX card_name ON card (name COLLATE NOCASE)",
            "CREATE INDEX face_name ON face (name)",
            "CREATE INDEX ruling_card ON ruling (oracle_id)");

    private final Path temporary;

    DatabaseWriter(Path temporary) {
        this.temporary = temporary;
    }

    /** Creates a database that contains the cards and rulings of two bulk files. */
    void write(Path database, Path cards, Path rulings) throws IOException, SQLException {
        try (var connection = Sqlite.open(database, temporary, false)) {
            connection.setAutoCommit(false);
            execute(connection, TABLES);
            writeCards(connection, cards);
            writeRulings(connection, rulings);
            try (var source = connection.prepareStatement("INSERT INTO source VALUES (?)")) {
                Rows.update(source, String.valueOf(cards.getFileName()));
                Rows.update(source, String.valueOf(rulings.getFileName()));
            }
            execute(connection, INDEXES);
            connection.commit();
            checkEveryPrintingHasACard(connection);
        }
    }

    private static void execute(Connection connection, List<String> statements) throws SQLException {
        try (var statement = connection.createStatement()) {
            for (var sql : statements) {
                statement.execute(sql);
            }
        }
    }

    private static void writeCards(Connection connection, Path file) throws IOException, SQLException {
        var writer = new JsonWriter();
        try (var card = connection.prepareStatement("INSERT OR IGNORE INTO card VALUES (?, ?, ?)");
                var face = connection.prepareStatement("INSERT INTO face VALUES (?, ?)");
                var printing = connection.prepareStatement("INSERT OR IGNORE INTO printing VALUES (?, ?)");
                var format = connection.prepareStatement("INSERT OR IGNORE INTO format VALUES (?, ?)");
                var set = connection.prepareStatement("INSERT INTO card_set VALUES (?, ?, ?, ?) ON CONFLICT (code)"
                        + " DO UPDATE SET released_at = min(released_at, excluded.released_at)");
                var lines = lines(ScryfallCard.class, file)) {
            for (var each : (Iterable<ScryfallCard>) lines::iterator) {
                if (!each.isImported()) {
                    continue;
                }
                var date = each.releasedAt().toString();
                Rows.update(set, each.set(), each.setName(), each.setType(), date);
                for (var id : each.printedCards()) {
                    Rows.update(printing, each.set(), id.toString());
                }
                if (each.isReversible()) {
                    continue;
                }
                var data = each.toCardData();
                var id = data.oracleId().toString();
                if (Rows.update(card, id, data.name(), writer.formatAs(CardData.class, data)) == 0) {
                    continue;
                }
                for (var name : each.formats()) {
                    Rows.update(format, name, id);
                }
                for (var part : data.faces()) {
                    Rows.update(face, part.name(), id);
                }
            }
        }
    }

    private static void writeRulings(Connection connection, Path file) throws IOException, SQLException {
        try (var ruling = connection.prepareStatement("INSERT INTO ruling VALUES (?, ?, ?)");
                var lines = lines(ScryfallRuling.class, file)) {
            for (var each : (Iterable<ScryfallRuling>) lines::iterator) {
                Rows.update(
                        ruling, each.oracleId().toString(), each.publishedAt().toString(), each.comment());
            }
        }
    }

    private static void checkEveryPrintingHasACard(Connection connection) throws IOException, SQLException {
        try (var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT count(*) FROM card")) {
            if (!rows.next() || rows.getInt(1) == 0) {
                throw new IOException("The bulk file contains no cards");
            }
        }
        try (var statement = connection.createStatement();
                var missing = statement.executeQuery("SELECT set_code, oracle_id FROM printing"
                        + " WHERE oracle_id NOT IN (SELECT oracle_id FROM card)")) {
            if (missing.next()) {
                throw new IOException("The card %s of the set %s has no data"
                        .formatted(missing.getString("oracle_id"), missing.getString("set_code")));
            }
        }
    }

    private static <T> Stream<T> lines(Class<T> type, Path file) throws IOException {
        return new JsonParser().parseLinesAs(type, () -> open(file));
    }

    private static ByteReader open(Path file) throws IOException {
        return ByteReader.of(new GZIPInputStream(Files.newInputStream(file), BUFFER));
    }
}
