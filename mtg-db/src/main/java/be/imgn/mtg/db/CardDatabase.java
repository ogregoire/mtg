package be.imgn.mtg.db;

import be.imgn.gaia.core.collect.Sets;
import be.imgn.json.JsonParser;
import be.imgn.mtg.carddata.CardData;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Reads the card database. Several processes can read it at the same time. */
public final class CardDatabase implements AutoCloseable {
    /** The name of the database file. Its number changes with the content, so that an older database is not used. */
    static final String FILE = "cards-2.db";

    private static final String SETS = """
            SELECT code, name, type, released_at,
                   (SELECT count(*) FROM printing WHERE set_code = code) AS cards
            FROM card_set""";

    private final Connection connection;

    private CardDatabase(Connection connection) {
        this.connection = connection;
    }

    /**
     * Opens the database.
     *
     * @param directory the directory of the database
     * @param temporary where the driver may put temporary files
     * @return the database
     * @throws NoSuchFileException if there is no database yet
     * @throws SQLException if it cannot be read
     */
    public static CardDatabase open(Path directory, Path temporary) throws NoSuchFileException, SQLException {
        var file = directory.resolve(FILE);
        if (!Files.exists(file)) {
            throw new NoSuchFileException(file.toString());
        }
        return new CardDatabase(Sqlite.open(file, temporary, true));
    }

    /**
     * Finds a card by its full name, or by the name of one of its faces, whatever the case.
     *
     * @param name the name
     * @return the card, if there is one with this name
     * @throws SQLException if the database cannot be read
     */
    public Optional<CardData> byName(String name) throws SQLException {
        var cards = cards("SELECT data FROM card WHERE name = ? COLLATE NOCASE", name);
        if (cards.isEmpty()) {
            cards = cards("SELECT data FROM card JOIN face USING (oracle_id) WHERE face.name = ?", name);
        }
        return cards.stream().findFirst();
    }

    /**
     * Finds a card by its identifier.
     *
     * @param oracleId the identifier
     * @return the card, if it exists
     * @throws SQLException if the database cannot be read
     */
    public Optional<CardData> byId(UUID oracleId) throws SQLException {
        return cards("SELECT data FROM card WHERE oracle_id = ?", oracleId.toString()).stream()
                .findFirst();
    }

    /**
     * Lists all cards.
     *
     * @return the cards, ordered by name
     * @throws SQLException if the database cannot be read
     */
    public List<CardData> all() throws SQLException {
        return cards("SELECT data FROM card ORDER BY name, oracle_id");
    }

    /** Returns how many cards there are. */
    int size() throws SQLException {
        try (var statement = connection.createStatement();
                var result = statement.executeQuery("SELECT count(*) FROM card")) {
            result.next();
            return result.getInt(1);
        }
    }

    /**
     * Lists the cards of a set.
     *
     * @param set the set
     * @return the cards, ordered by name, each of them once
     * @throws SQLException if the database cannot be read
     */
    public List<CardData> inSet(CardSet set) throws SQLException {
        return cards(
                "SELECT data FROM card JOIN printing USING (oracle_id) WHERE set_code = ? ORDER BY name, oracle_id",
                set.code());
    }

    /**
     * Lists the cards of a format, including those that are restricted in it, but not those that are banned.
     *
     * @param format the format, as {@link #formats} names it
     * @return the cards, ordered by name
     * @throws SQLException if the database cannot be read
     */
    public List<CardData> inFormat(String format) throws SQLException {
        return cards(
                "SELECT data FROM card JOIN format USING (oracle_id) WHERE format = ? ORDER BY name, oracle_id",
                format);
    }

    /**
     * Lists the names of all cards.
     *
     * @return the names
     * @throws SQLException if the database cannot be read
     */
    public Set<String> names() throws SQLException {
        return strings("SELECT name FROM card ORDER BY name");
    }

    /**
     * Lists the formats.
     *
     * @return their names, in lower case
     * @throws SQLException if the database cannot be read
     */
    public Set<String> formats() throws SQLException {
        return strings("SELECT DISTINCT format FROM format ORDER BY format");
    }

    /**
     * Lists the sets.
     *
     * @return the sets, in the order of their release
     * @throws SQLException if the database cannot be read
     */
    public List<CardSet> sets() throws SQLException {
        var sets = new ArrayList<CardSet>();
        try (var statement = connection.createStatement();
                var rows = statement.executeQuery(SETS + " ORDER BY released_at, code")) {
            while (rows.next()) {
                sets.add(new CardSet(
                        rows.getString("code"),
                        rows.getString("name"),
                        rows.getString("type"),
                        LocalDate.parse(rows.getString("released_at")),
                        rows.getInt("cards")));
            }
        }
        return sets;
    }

    /**
     * Lists the rulings of a card.
     *
     * @param card the card
     * @return the rulings, from the oldest to the newest
     * @throws SQLException if the database cannot be read
     */
    public List<Ruling> rulings(CardData card) throws SQLException {
        return query(
                "SELECT published_at, comment FROM ruling WHERE oracle_id = ? ORDER BY published_at",
                row -> new Ruling(LocalDate.parse(row.getString("published_at")), row.getString("comment")),
                card.oracleId().toString());
    }

    /** Returns the names of the bulk files that this database was made from. */
    Set<String> sources() throws SQLException {
        return strings("SELECT file FROM source ORDER BY file");
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }

    private Set<String> strings(String sql) throws SQLException {
        return Sets.setCopy(query(sql, row -> row.getString(1)));
    }

    private List<CardData> cards(String sql, String... parameters) throws SQLException {
        var parser = new JsonParser();
        return query(sql, row -> parser.parseAs(CardData.class, row.getString("data")), parameters);
    }

    private <T> List<T> query(String sql, RowReader<T> reader, String... parameters) throws SQLException {
        var results = new ArrayList<T>();
        try (var statement = connection.prepareStatement(sql)) {
            Rows.bind(statement, parameters);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    results.add(reader.read(rows));
                }
            }
        }
        return results;
    }

    /** Reads a row of a result. */
    @FunctionalInterface
    private interface RowReader<T> {
        T read(ResultSet row) throws SQLException;
    }
}
