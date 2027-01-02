package be.imgn.mtg.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** The version of the tables, which the database file contains, and how to bring an older database to it. */
final class Schema {
    /** The version that this code reads and writes. When the tables change, it goes up, with an upgrade to it. */
    static final int VERSION = 4;

    static final String FORMAT = "CREATE TABLE format (id INTEGER PRIMARY KEY, name TEXT NOT NULL UNIQUE)";

    static final String CARD_LEGALITY =
            "CREATE TABLE card_legality (oracle_id TEXT REFERENCES card, format_id INTEGER REFERENCES format,"
                    + " legality TEXT NOT NULL, PRIMARY KEY (oracle_id, format_id)) WITHOUT ROWID";

    static final String LEGALITY_INDEX = "CREATE INDEX legality_card ON card_legality (format_id, legality, oracle_id)";

    /**
     * One row for each print: a card of Scryfall in one finish. {@code id} is the text of a {@code PrintId}, made of
     * the identifier of Scryfall and the finish, so that it is the same in every database. A print that Scryfall no
     * longer has stays, with {@code is_current = 0}.
     */
    static final String PRINT = "CREATE TABLE print (id TEXT PRIMARY KEY, scryfall_id TEXT NOT NULL,"
            + " finish TEXT NOT NULL, set_code TEXT NOT NULL, collector_number TEXT NOT NULL, oracle_id TEXT NOT NULL,"
            + " name TEXT NOT NULL, type_line TEXT NOT NULL, rarity TEXT NOT NULL, booster INTEGER NOT NULL,"
            + " border_color TEXT NOT NULL, is_current INTEGER NOT NULL) WITHOUT ROWID";

    static final String PRINT_INDEX = "CREATE INDEX print_set ON print (set_code)";

    /**
     * What to do to reach each version from the one before it. An upgrade never removes a card. One that needs data
     * from the bulk files empties {@code source}, so that the sync reads them again.
     */
    private static final Map<Integer, List<String>> UPGRADES = Map.of(
            3,
            // Version 2 did not tell legal from restricted, nor banned from not legal, so its legalities are unknown.
            List.of(
                    "ALTER TABLE card ADD COLUMN is_current INTEGER NOT NULL DEFAULT 1",
                    "DROP TABLE format",
                    FORMAT,
                    CARD_LEGALITY,
                    LEGALITY_INDEX,
                    "DELETE FROM source"),
            4,
            // Version 3 only knew that a card is in a set. The prints come from the bulk file.
            List.of(PRINT, PRINT_INDEX, "DELETE FROM source"));

    /** The versions that were a part of the name of the file, from the newest to the oldest. */
    private static final List<Integer> NUMBERED = List.of(3, 2);

    private Schema() {}

    static int version(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
                var result = statement.executeQuery("PRAGMA user_version")) {
            result.next();
            return result.getInt(1);
        }
    }

    private static int version(Path file, Path temporary) throws SQLException {
        try (var connection = Sqlite.open(file, temporary, true)) {
            return version(connection);
        }
    }

    static void writeVersion(Connection connection) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.execute("PRAGMA user_version = " + VERSION);
        }
    }

    /** Fails if this code cannot read the database. */
    static void check(int version) throws SQLException {
        if (version > VERSION) {
            throw new SQLException(
                    "The card database has version %d, but this code only knows version %d. Update the code."
                            .formatted(version, VERSION));
        }
        if (version < VERSION) {
            throw new SQLException("The card database has version %d instead of %d. Run ./mtg db sync to upgrade it."
                    .formatted(version, VERSION));
        }
    }

    /**
     * Brings the database to the current version, with all its cards. It is unchanged if this fails.
     *
     * @return whether there was something to upgrade
     */
    static boolean upgrade(Path directory, Path temporary) throws IOException, SQLException {
        var target = directory.resolve(CardDatabase.FILE);
        var upgraded = false;
        if (Files.exists(target) && Files.size(target) > 0) {
            var version = version(target, temporary);
            if (version > VERSION) {
                check(version);
            }
            if (version < VERSION) {
                replace(target, version, target, temporary);
                upgraded = true;
            }
        } else {
            for (var version : NUMBERED) {
                var old = numbered(directory, version);
                if (Files.exists(old)) {
                    replace(old, version, target, temporary);
                    upgraded = true;
                    break;
                }
            }
        }
        for (var version : NUMBERED) {
            deleteIfCopied(numbered(directory, version), target, temporary);
        }
        return upgraded;
    }

    private static Path numbered(Path directory, int version) {
        return directory.resolve("cards-%d.db".formatted(version));
    }

    /** Upgrades a copy of a database, and puts it in the place of the target. */
    private static void replace(Path old, int version, Path target, Path temporary) throws IOException, SQLException {
        var copy = target.resolveSibling(target.getFileName() + ".upgrade");
        try {
            Files.copy(old, copy, StandardCopyOption.REPLACE_EXISTING);
            runUpgrades(copy, version, temporary);
            Files.move(copy, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(copy);
        }
    }

    private static void runUpgrades(Path database, int version, Path temporary) throws SQLException {
        try (var connection = Sqlite.open(database, temporary, false);
                var statement = connection.createStatement()) {
            for (var next = version + 1; next <= VERSION; next++) {
                var steps = UPGRADES.get(next);
                if (steps == null) {
                    throw new SQLException("The card database has the unknown version " + version);
                }
                for (var step : steps) {
                    statement.execute(step);
                }
            }
            writeVersion(connection);
        }
    }

    /** Deletes an old file, unless it contains a card that the database does not have. */
    private static void deleteIfCopied(Path old, Path target, Path temporary) throws IOException, SQLException {
        if (!Files.exists(old) || !Files.exists(target)) {
            return;
        }
        boolean isCopied;
        try (var connection = Sqlite.open(target, temporary, true);
                var attach = connection.prepareStatement("ATTACH DATABASE ? AS old")) {
            Rows.update(attach, old.toString());
            try (var statement = connection.createStatement();
                    var missing = statement.executeQuery("SELECT 1 FROM old.card"
                            + " WHERE oracle_id NOT IN (SELECT oracle_id FROM main.card) LIMIT 1")) {
                isCopied = !missing.next();
            }
        }
        if (isCopied) {
            Files.delete(old);
        }
    }
}
