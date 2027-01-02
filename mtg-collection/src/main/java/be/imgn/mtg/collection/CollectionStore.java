package be.imgn.mtg.collection;

import be.imgn.gaia.core.collect.Multiset;
import be.imgn.gaia.core.collect.TreeMultiset;
import be.imgn.mtg.carddata.PrintId;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import org.sqlite.SQLiteConfig;

/**
 * Stores the collections of the players in one file, which is not the card database: a sync builds that one again.
 * Every call opens the file, does its work in one transaction and closes it, so that the store holds no state and
 * several programs can use the file.
 */
public final class CollectionStore {
    /** The version of the tables, which the file contains. */
    private static final int VERSION = 2;

    /** The version before the boxes: a booster was only a row, and its cards were decided when it was opened. */
    private static final int VERSION_WITHOUT_BOXES = 1;

    private static final int BUSY_TIMEOUT_MILLISECONDS = 10_000;

    /**
     * A display box of a product, which all players take their boosters from: how many packs it held, and how many were
     * taken. The box of a product that was started last is the one in use.
     */
    private static final String BOX = "CREATE TABLE box (id INTEGER PRIMARY KEY AUTOINCREMENT, product TEXT NOT NULL,"
            + " packs INTEGER NOT NULL CHECK (packs > 0), taken INTEGER NOT NULL CHECK (taken BETWEEN 0 AND packs))";

    /**
     * The cards that are sealed in the packs of the boxes, fixed when the box was cut: the place of the pack in its box
     * from 1, the position of the card in the pack from 0, and the text of its PrintId. The cards of a pack are removed
     * when it is opened.
     */
    private static final String PACK_CARD =
            "CREATE TABLE pack_card (box INTEGER NOT NULL REFERENCES box (id), place INTEGER NOT NULL,"
                    + " position INTEGER NOT NULL, print_id TEXT NOT NULL, PRIMARY KEY (box, place, position))"
                    + " WITHOUT ROWID";

    private static final String SET_VERSION = "PRAGMA user_version = " + VERSION;

    private static final List<String> TABLES = List.of(
            BOX,
            PACK_CARD,
            // A booster of a player is a pack of a box. Those from before the boxes have neither box nor place.
            "CREATE TABLE booster (id INTEGER PRIMARY KEY AUTOINCREMENT, player TEXT NOT NULL, product TEXT NOT NULL,"
                    + " box INTEGER REFERENCES box (id), place INTEGER)",
            "CREATE INDEX booster_player ON booster (player)",
            // The inventory is a multiset: how many copies a player has of each print, by the text of its PrintId.
            "CREATE TABLE inventory (player TEXT NOT NULL, print_id TEXT NOT NULL,"
                    + " copies INTEGER NOT NULL CHECK (copies > 0), PRIMARY KEY (player, print_id)) WITHOUT ROWID",
            SET_VERSION);

    /** What turns a file without boxes into a file of this version: its boosters stay, without a box. */
    private static final List<String> ADD_BOXES = List.of(
            BOX,
            PACK_CARD,
            "ALTER TABLE booster ADD COLUMN box INTEGER REFERENCES box (id)",
            "ALTER TABLE booster ADD COLUMN place INTEGER",
            SET_VERSION);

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
     * Gives a player the next pack of the box of a product that all players share. When that box has no pack left, or
     * when there is no box yet, a new box is started. All of it is one transaction that takes the right to write at
     * once, so that nobody else gets the same pack, and that players who take boosters one after the other get the
     * packs of one box.
     *
     * @param player the player
     * @param product the code of the kind of booster
     * @param newBox what fills a new box: the cards of each of its packs, in the order in which the packs are handed
     *     out; only asked when a box must be started
     * @return the booster, with its place in the box
     * @throws CollectionException if it cannot be stored
     * @throws IllegalArgumentException if a new box holds no pack
     */
    public UnopenedBooster take(PlayerId player, String product, Supplier<List<List<PrintId>>> newBox) {
        return write(connection -> {
            var current = currentBox(connection, product).filter(supply -> supply.left() > 0);
            var box = current.isPresent() ? current.orElseThrow() : startBox(connection, product, newBox.get());
            var place = new BoxPlace(box.box(), box.packs() - box.left() + 1);
            try (var update =
                    statement(connection, "UPDATE box SET taken = ? WHERE id = ?", place.pack(), place.box())) {
                update.executeUpdate();
            }
            var booster = insert(
                    connection,
                    "INSERT INTO booster (player, product, box, place) VALUES (?, ?, ?, ?)",
                    player.name(),
                    product,
                    place.box(),
                    place.pack());
            return new UnopenedBooster(booster, product, Optional.of(place));
        });
    }

    /** Prepares a statement with its values. */
    private static PreparedStatement statement(Connection connection, String sql, Object... values)
            throws SQLException {
        var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
        try {
            bind(statement, values);
            return statement;
        } catch (SQLException e) {
            statement.close();
            throw e;
        }
    }

    private static void bind(PreparedStatement statement, Object... values) throws SQLException {
        for (var index = 0; index < values.length; index++) {
            statement.setObject(index + 1, values[index]);
        }
    }

    /** Inserts a row, and returns the number that the table gave it. */
    private static long insert(Connection connection, String sql, Object... values) throws SQLException {
        try (var insert = statement(connection, sql, values)) {
            insert.executeUpdate();
            try (var keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    /**
     * Returns the box that the boosters of a product are taken from.
     *
     * @param product the code of the kind of booster
     * @return the box that was started last, which may have no pack left; none if no box was ever started
     * @throws CollectionException if it cannot be read
     */
    public Optional<BoxSupply> supply(String product) {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        return write(connection -> currentBox(connection, product));
    }

    private static Optional<BoxSupply> currentBox(Connection connection, String product) throws SQLException {
        try (var select = connection.prepareStatement(
                "SELECT id, packs, taken FROM box WHERE product = ? ORDER BY id DESC LIMIT 1")) {
            select.setString(1, product);
            try (var rows = select.executeQuery()) {
                return rows.next()
                        ? Optional.of(new BoxSupply(
                                product,
                                rows.getLong("id"),
                                rows.getInt("packs"),
                                rows.getInt("packs") - rows.getInt("taken")))
                        : Optional.empty();
            }
        }
    }

    /** Stores a new box with the cards of its packs. */
    private static BoxSupply startBox(Connection connection, String product, List<List<PrintId>> packs)
            throws SQLException {
        if (packs.isEmpty()) {
            throw new IllegalArgumentException("A box of %s holds no pack".formatted(product));
        }
        var box = insert(connection, "INSERT INTO box (product, packs, taken) VALUES (?, ?, 0)", product, packs.size());
        try (var insert = connection.prepareStatement("INSERT INTO pack_card VALUES (?, ?, ?, ?)")) {
            for (var place = 1; place <= packs.size(); place++) {
                var cards = packs.get(place - 1);
                for (var position = 0; position < cards.size(); position++) {
                    bind(insert, box, place, position, cards.get(position).toString());
                    insert.addBatch();
                }
            }
            insert.executeBatch();
        }
        return new BoxSupply(product, box, packs.size(), packs.size());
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
        try (var select = connection.prepareStatement(
                "SELECT id, product, box, place FROM booster WHERE player = ? ORDER BY id")) {
            select.setString(1, player.name());
            try (var rows = select.executeQuery()) {
                while (rows.next()) {
                    var box = rows.getLong("box");
                    var place = rows.wasNull()
                            ? Optional.<BoxPlace>empty()
                            : Optional.of(new BoxPlace(box, rows.getInt("place")));
                    boosters.add(new UnopenedBooster(rows.getLong("id"), rows.getString("product"), place));
                }
            }
        }
        return List.copyOf(boosters);
    }

    /**
     * Opens a booster: removes it, and adds its cards to the inventory of the player, or does nothing at all. The
     * booster is removed while its cards are read, so that a booster is never opened twice.
     *
     * @param player the player
     * @param booster the number of the booster
     * @param cards what gives the cards to put in the inventory, from the booster and the cards that were sealed in it
     *     when its box was cut, in the order of the pack; a booster from before the boxes has no place in a box and no
     *     sealed cards, and its cards are decided here. If it fails, the booster stays unopened
     * @return the booster that was removed
     * @throws CollectionException if the player has no such booster, or if the collection cannot be written
     */
    public UnopenedBooster open(
            PlayerId player, long booster, BiFunction<UnopenedBooster, List<PrintId>, List<PrintId>> cards) {
        return write(connection -> {
            var found = unopened(connection, player).stream()
                    .filter(each -> each.id() == booster)
                    .findFirst()
                    .orElseThrow(() -> new CollectionException(
                            "%s has no unopened booster with the number %d".formatted(player.name(), booster)));
            var inside =
                    found.place().isPresent() ? unseal(connection, found.place().orElseThrow()) : List.<PrintId>of();
            try (var delete = connection.prepareStatement("DELETE FROM booster WHERE id = ?")) {
                delete.setLong(1, booster);
                delete.executeUpdate();
            }
            try (var add = connection.prepareStatement("INSERT INTO inventory VALUES (?, ?, 1)"
                    + " ON CONFLICT (player, print_id) DO UPDATE SET copies = copies + 1")) {
                for (var print : cards.apply(found, inside)) {
                    add.setString(1, player.name());
                    add.setString(2, print.toString());
                    add.executeUpdate();
                }
            }
            return found;
        });
    }

    /** Takes the cards of a pack out of its box. */
    private static List<PrintId> unseal(Connection connection, BoxPlace place) throws SQLException {
        var cards = new ArrayList<PrintId>();
        try (var select = connection.prepareStatement(
                "SELECT print_id FROM pack_card WHERE box = ? AND place = ? ORDER BY position")) {
            select.setLong(1, place.box());
            select.setInt(2, place.pack());
            try (var rows = select.executeQuery()) {
                while (rows.next()) {
                    cards.add(PrintId.parse(rows.getString("print_id")));
                }
            }
        }
        try (var delete = connection.prepareStatement("DELETE FROM pack_card WHERE box = ? AND place = ?")) {
            delete.setLong(1, place.box());
            delete.setInt(2, place.pack());
            delete.executeUpdate();
        }
        return List.copyOf(cards);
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

    /** Creates the tables of a new file, adds the boxes to a file from before them, and refuses any other version. */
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
            } else if (version == VERSION_WITHOUT_BOXES) {
                for (var sql : ADD_BOXES) {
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
