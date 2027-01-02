package be.imgn.mtg.collection;

import be.imgn.gaia.core.collect.Multiset;
import be.imgn.gaia.core.collect.TreeMultiset;
import be.imgn.mtg.carddata.PrintId;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.sqlite.SQLiteConfig;

/**
 * Stores the collections of the players in one file, which is not the card database: a sync builds that one again.
 * Every call opens the file, does its work in one transaction and closes it, so that the store holds no state and
 * several programs can use the file.
 */
public final class CollectionStore {
    /** The version of the tables, which the file contains. */
    private static final int VERSION = 1;

    private static final int BUSY_TIMEOUT_MILLISECONDS = 10_000;

    private static final List<String> TABLES = List.of(
            "CREATE TABLE booster (id INTEGER PRIMARY KEY AUTOINCREMENT, player TEXT NOT NULL, product TEXT NOT NULL)",
            "CREATE INDEX booster_player ON booster (player)",
            // The inventory is a multiset: how many copies a player has of each print, by the text of its PrintId.
            "CREATE TABLE inventory (player TEXT NOT NULL, print_id TEXT NOT NULL,"
                    + " copies INTEGER NOT NULL CHECK (copies > 0), PRIMARY KEY (player, print_id)) WITHOUT ROWID",
            "PRAGMA user_version = " + VERSION);

    private final Path file;
    private final Path temporary;

    /**
     * Creates the store. The file is created when something is first written.
     *
     * @param file the file of the collections
     * @param temporary where the driver may put temporary files
     */
    public CollectionStore(Path file, Path temporary) {
        this.file = file;
        this.temporary = temporary;
    }

    /**
     * Gives a new booster to a player.
     *
     * @param player the player
     * @param product the code of the kind of booster
     * @return the booster
     * @throws CollectionException if it cannot be stored
     */
    public UnopenedBooster add(PlayerId player, String product) {
        return write(connection -> {
            try (var insert = connection.prepareStatement(
                    "INSERT INTO booster (player, product) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                insert.setString(1, player.name());
                insert.setString(2, product);
                insert.executeUpdate();
                try (var keys = insert.getGeneratedKeys()) {
                    keys.next();
                    return new UnopenedBooster(keys.getLong(1), product);
                }
            }
        });
    }

    /**
     * Lists the boosters that a player has not opened.
     *
     * @param player the player
     * @return the boosters, the oldest first
     * @throws CollectionException if they cannot be read
     */
    public List<UnopenedBooster> unopened(PlayerId player) {
        if (!Files.exists(file)) {
            return List.of();
        }
        return write(connection -> unopened(connection, player));
    }

    private static List<UnopenedBooster> unopened(Connection connection, PlayerId player) throws SQLException {
        var boosters = new ArrayList<UnopenedBooster>();
        try (var select = connection.prepareStatement("SELECT id, product FROM booster WHERE player = ? ORDER BY id")) {
            select.setString(1, player.name());
            try (var rows = select.executeQuery()) {
                while (rows.next()) {
                    boosters.add(new UnopenedBooster(rows.getLong("id"), rows.getString("product")));
                }
            }
        }
        return List.copyOf(boosters);
    }

    /**
     * Opens a booster: removes it, and adds its cards to the inventory of the player, or does nothing at all. The cards
     * are decided while the booster is being removed, so that a booster is never opened twice.
     *
     * @param player the player
     * @param booster the number of the booster
     * @param cards what decides the cards of the booster; if it fails, the booster stays unopened
     * @return the booster that was removed
     * @throws CollectionException if the player has no such booster, or if the collection cannot be written
     */
    public UnopenedBooster open(PlayerId player, long booster, Function<UnopenedBooster, List<PrintId>> cards) {
        return write(connection -> {
            var found = unopened(connection, player).stream()
                    .filter(each -> each.id() == booster)
                    .findFirst()
                    .orElseThrow(() -> new CollectionException(
                            "%s has no unopened booster with the number %d".formatted(player.name(), booster)));
            try (var delete = connection.prepareStatement("DELETE FROM booster WHERE id = ?")) {
                delete.setLong(1, booster);
                delete.executeUpdate();
            }
            try (var add = connection.prepareStatement("INSERT INTO inventory VALUES (?, ?, 1)"
                    + " ON CONFLICT (player, print_id) DO UPDATE SET copies = copies + 1")) {
                for (var print : cards.apply(found)) {
                    add.setString(1, player.name());
                    add.setString(2, print.toString());
                    add.executeUpdate();
                }
            }
            return found;
        });
    }

    /**
     * Returns the inventory of a player.
     *
     * @param player the player
     * @return a new multiset of the prints that the player has, in the order of their identifiers
     * @throws CollectionException if it cannot be read
     */
    public Multiset<PrintId> inventory(PlayerId player) {
        Multiset<PrintId> inventory = TreeMultiset.create();
        if (!Files.exists(file)) {
            return inventory;
        }
        return write(connection -> {
            try (var select = connection.prepareStatement("SELECT print_id, copies FROM inventory WHERE player = ?")) {
                select.setString(1, player.name());
                try (var rows = select.executeQuery()) {
                    while (rows.next()) {
                        inventory.add(PrintId.parse(rows.getString("print_id")), rows.getInt("copies"));
                    }
                }
            }
            return inventory;
        });
    }

    /** Does something in one transaction, which is undone if it fails. */
    private <T> T write(Work<T> work) {
        try (var connection = connect()) {
            var isDone = false;
            try {
                var result = work.apply(connection);
                connection.commit();
                isDone = true;
                return result;
            } finally {
                if (!isDone) {
                    connection.rollback();
                }
            }
        } catch (SQLException e) {
            throw new CollectionException("The collection in %s cannot be used: %s".formatted(file, e.getMessage()), e);
        }
    }

    private Connection connect() throws SQLException {
        try {
            Files.createDirectories(temporary);
            var directory = file.toAbsolutePath().getParent();
            if (directory != null) {
                Files.createDirectories(directory);
            }
        } catch (IOException e) {
            throw new SQLException(e);
        }
        System.setProperty("org.sqlite.tmpdir", temporary.toString());
        var config = new SQLiteConfig();
        config.setBusyTimeout(BUSY_TIMEOUT_MILLISECONDS);
        // The transaction takes the right to write at once, so that two programs never open the same booster.
        config.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE);
        var connection = config.createConnection("jdbc:sqlite:" + file);
        try {
            connection.setAutoCommit(false);
            prepare(connection);
            return connection;
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
    }

    /** Creates the tables of a new file, and refuses a file of another version. */
    private static void prepare(Connection connection) throws SQLException {
        try (var statement = connection.createStatement()) {
            int version;
            try (var result = statement.executeQuery("PRAGMA user_version")) {
                result.next();
                version = result.getInt(1);
            }
            if (version == 0) {
                for (var sql : TABLES) {
                    statement.execute(sql);
                }
            } else if (version != VERSION) {
                throw new SQLException("it has version %d, but this code only knows version %d. Update the code."
                        .formatted(version, VERSION));
            }
        }
    }

    /** Something to do with the collections. */
    @FunctionalInterface
    private interface Work<T> {
        T apply(Connection connection) throws SQLException;
    }
}
