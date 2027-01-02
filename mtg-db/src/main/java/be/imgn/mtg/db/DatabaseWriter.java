package be.imgn.mtg.db;

import be.imgn.gaia.core.io.ByteReader;
import be.imgn.json.JsonParser;
import be.imgn.json.JsonWriter;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.db.json.ScryfallCard;
import be.imgn.mtg.db.json.ScryfallRuling;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

/** Fills a new database from bulk files, one card at a time. */
final class DatabaseWriter {
    private static final int BUFFER = 1 << 16;
    private static final String IS_KEPT = "oracle_id IN (SELECT oracle_id FROM main.card WHERE NOT is_current)";
    private static final List<String> TABLES = List.of(
            "CREATE TABLE card (oracle_id TEXT PRIMARY KEY, name TEXT NOT NULL, data TEXT NOT NULL,"
                    + " is_current INTEGER NOT NULL) WITHOUT ROWID",
            "CREATE TABLE face (name TEXT NOT NULL COLLATE NOCASE, oracle_id TEXT NOT NULL)",
            "CREATE TABLE printing (set_code TEXT, oracle_id TEXT, PRIMARY KEY (set_code, oracle_id)) WITHOUT ROWID",
            Schema.PRINT,
            Schema.FORMAT,
            Schema.CARD_LEGALITY,
            "CREATE TABLE card_set (code TEXT PRIMARY KEY, name TEXT, type TEXT, released_at TEXT) WITHOUT ROWID",
            "CREATE TABLE ruling (oracle_id TEXT NOT NULL, published_at TEXT NOT NULL, comment TEXT NOT NULL)",
            "CREATE TABLE source (file TEXT PRIMARY KEY) WITHOUT ROWID");
    private static final List<String> INDEXES = List.of(
            "CREATE INDEX card_name ON card (name COLLATE NOCASE)",
            Schema.LEGALITY_INDEX,
            Schema.PRINT_INDEX,
            "CREATE INDEX face_name ON face (name)",
            "CREATE INDEX ruling_card ON ruling (oracle_id)");

    /**
     * Copies the cards that Scryfall no longer has, with everything about them. No card is ever removed. {@code old} is
     * the database that the new one replaces.
     */
    private static final List<String> KEEP = List.of(
            "INSERT INTO card SELECT oracle_id, name, data, 0 FROM old.card"
                    + " WHERE oracle_id NOT IN (SELECT oracle_id FROM main.card)",
            "INSERT INTO face SELECT name, oracle_id FROM old.face WHERE " + IS_KEPT,
            "INSERT OR IGNORE INTO printing SELECT set_code, oracle_id FROM old.printing WHERE " + IS_KEPT,
            // A print that Scryfall no longer has is kept too, whether its card is still there or not.
            "INSERT INTO print SELECT id, scryfall_id, finish, set_code, collector_number, oracle_id, name, type_line,"
                    + " rarity, booster, border_color, 0 FROM old.print WHERE id NOT IN (SELECT id FROM main.print)",
            "INSERT OR IGNORE INTO card_set SELECT * FROM old.card_set"
                    + " WHERE code IN (SELECT set_code FROM main.printing)",
            "INSERT OR IGNORE INTO format (name) SELECT name FROM old.format",
            "INSERT INTO card_legality SELECT oracle_id, main.format.id, legality FROM old.card_legality"
                    + " JOIN old.format ON old.format.id = format_id"
                    + " JOIN main.format ON main.format.name = old.format.name WHERE " + IS_KEPT,
            "INSERT INTO ruling SELECT * FROM old.ruling WHERE " + IS_KEPT
                    + " AND oracle_id NOT IN (SELECT oracle_id FROM main.ruling)");

    private final Path temporary;

    DatabaseWriter(Path temporary) {
        this.temporary = temporary;
    }

    /** Creates a database with the cards and rulings of two bulk files, and the older cards of another database. */
    void write(Path database, Path cards, Path rulings, Optional<Path> previous) throws IOException, SQLException {
        try (var connection = Sqlite.open(database, temporary, false)) {
            if (previous.isPresent()) {
                try (var attach = connection.prepareStatement("ATTACH DATABASE ? AS old")) {
                    Rows.update(attach, previous.get().toString());
                }
            }
            connection.setAutoCommit(false);
            execute(connection, TABLES);
            writeCards(connection, cards);
            writeRulings(connection, rulings);
            checkThereAreCards(connection);
            if (previous.isPresent()) {
                execute(connection, KEEP);
            }
            try (var source = connection.prepareStatement("INSERT INTO source VALUES (?)")) {
                Rows.update(source, String.valueOf(cards.getFileName()));
                Rows.update(source, String.valueOf(rulings.getFileName()));
            }
            execute(connection, INDEXES);
            Schema.writeVersion(connection);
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
        try (var card = connection.prepareStatement("INSERT OR IGNORE INTO card VALUES (?, ?, ?, 1)");
                var face = connection.prepareStatement("INSERT INTO face VALUES (?, ?)");
                var printing = connection.prepareStatement("INSERT OR IGNORE INTO printing VALUES (?, ?)");
                var print =
                        connection.prepareStatement("INSERT INTO print VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)");
                var format = connection.prepareStatement("INSERT OR IGNORE INTO format (name) VALUES (?)");
                var legality = connection.prepareStatement(
                        "INSERT INTO card_legality SELECT ?, id, ? FROM format WHERE name = ?");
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
                for (var one : each.toPrints()) {
                    writePrint(print, one);
                }
                if (each.isReversible()) {
                    continue;
                }
                var data = each.toCardData();
                var id = data.oracleId().toString();
                if (Rows.update(card, id, data.name(), writer.formatAs(CardData.class, data)) == 0) {
                    continue;
                }
                for (var entry : each.legalities().entrySet()) {
                    Rows.update(format, entry.getKey());
                    Rows.update(legality, id, Legality.of(entry.getValue()).code(), entry.getKey());
                }
                for (var part : data.faces()) {
                    Rows.update(face, part.name(), id);
                }
            }
        }
    }

    private static void writePrint(PreparedStatement statement, PrintData print) throws SQLException {
        Rows.update(
                statement,
                print.id().toString(),
                print.scryfallId().toString(),
                print.finish().code(),
                print.set(),
                print.collectorNumber(),
                print.oracleId().toString(),
                print.name(),
                print.typeLine(),
                print.rarity().code(),
                print.booster() ? "1" : "0",
                print.borderColor());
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

    private static void checkThereAreCards(Connection connection) throws IOException, SQLException {
        try (var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT count(*) FROM card")) {
            if (!rows.next() || rows.getInt(1) == 0) {
                throw new IOException("The bulk file contains no cards");
            }
        }
    }

    private static void checkEveryPrintingHasACard(Connection connection) throws IOException, SQLException {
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
