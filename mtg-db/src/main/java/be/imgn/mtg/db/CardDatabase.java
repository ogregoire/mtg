package be.imgn.mtg.db;

import be.imgn.gaia.core.collect.Sets;
import be.imgn.json.JsonParser;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintId;
import be.imgn.mtg.carddata.Rarity;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Reads the card database. Several processes can read it at the same time. It also keeps the cards that Scryfall no
 * longer has, which can be found by their name or identifier, but are in no list.
 */
public final class CardDatabase implements AutoCloseable {
    /** The name of the database file. {@link Schema} knows the version of its tables. */
    static final String FILE = "cards.db";

    private static final String SETS = """
            SELECT code, name, type, released_at,
                   (SELECT count(*) FROM printing JOIN card USING (oracle_id)
                    WHERE set_code = code AND is_current) AS cards
            FROM card_set""";

    private static final String PRINTS = "SELECT scryfall_id, finish, set_code, collector_number, oracle_id, name,"
            + " type_line, rarity, booster, border_color FROM print";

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
     * @throws SQLException if it cannot be read, or if its tables have another version
     */
    public static CardDatabase open(Path directory, Path temporary) throws NoSuchFileException, SQLException {
        var file = directory.resolve(FILE);
        if (!Files.exists(file)) {
            throw new NoSuchFileException(file.toString());
        }
        var connection = Sqlite.open(file, temporary, true);
        try {
            Schema.check(Schema.version(connection));
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
        return new CardDatabase(connection);
    }

    /**
     * Finds a card by its full name, or by the name of one of its faces, whatever the case.
     *
     * @param name the name
     * @return the card, if there is one with this name
     * @throws SQLException if the database cannot be read
     */
    public Optional<CardData> byName(String name) throws SQLException {
        var cards = cards("SELECT data FROM card WHERE name = ? COLLATE NOCASE ORDER BY is_current DESC", name);
        if (cards.isEmpty()) {
            cards = cards(
                    "SELECT data FROM card JOIN face USING (oracle_id) WHERE face.name = ? ORDER BY is_current DESC",
                    name);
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
        return cards("SELECT data FROM card WHERE is_current ORDER BY name, oracle_id");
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
                "SELECT data FROM card JOIN printing USING (oracle_id) WHERE set_code = ?"
                        + " AND is_current ORDER BY name, oracle_id",
                set.code());
    }

    /**
     * Lists the prints of a set: every version of its cards, in every finish. A card that is printed several times in
     * the set, as the basic lands are, is there several times. Nothing is left out for its legality.
     *
     * @param set the code of the set, whatever the case
     * @param onlyBooster whether to leave out the prints that are not found in the boosters of the set
     * @return the prints, in {@link PrintData#ORDER}; none if there is no such set
     * @throws SQLException if the database cannot be read
     */
    public List<PrintData> prints(String set, boolean onlyBooster) throws SQLException {
        var prints = query(
                PRINTS + " WHERE set_code = ? AND is_current AND booster >= ?",
                CardDatabase::print,
                set.toLowerCase(Locale.ROOT),
                onlyBooster ? "1" : "0");
        prints.sort(PrintData.ORDER);
        return prints;
    }

    /**
     * Finds a print by its identifier, even one that Scryfall no longer has.
     *
     * @param id the identifier
     * @return the print, if it exists
     * @throws SQLException if the database cannot be read
     */
    public Optional<PrintData> print(PrintId id) throws SQLException {
        return query(PRINTS + " WHERE id = ?", CardDatabase::print, id.toString()).stream()
                .findFirst();
    }

    private static PrintData print(ResultSet row) throws SQLException {
        return new PrintData(
                UUID.fromString(row.getString("scryfall_id")),
                Finish.of(row.getString("finish")),
                row.getString("set_code"),
                row.getString("collector_number"),
                UUID.fromString(row.getString("oracle_id")),
                row.getString("name"),
                row.getString("type_line"),
                Rarity.of(row.getString("rarity")),
                row.getBoolean("booster"),
                row.getString("border_color"));
    }

    /**
     * Lists the cards of a format, including those that are restricted in it, but not those that are banned.
     *
     * @param format the format, as {@link #formats} names it
     * @return the cards, ordered by name
     * @throws SQLException if the database cannot be read
     */
    public List<CardData> inFormat(String format) throws SQLException {
        return inFormat(format, Set.of(Legality.LEGAL, Legality.RESTRICTED));
    }

    /**
     * Lists the cards that have one of several legalities in a format, such as the banned ones.
     *
     * @param format the format, as {@link #formats} names it
     * @param legalities the legalities
     * @return the cards, ordered by name
     * @throws SQLException if the database cannot be read
     */
    public List<CardData> inFormat(String format, Set<Legality> legalities) throws SQLException {
        var parameters = Stream.concat(Stream.of(format), legalities.stream().map(Legality::code))
                .toArray(String[]::new);
        return cards(
                "SELECT data FROM card JOIN card_legality USING (oracle_id) JOIN format ON format.id = format_id"
                        + " WHERE format.name = ? AND legality IN ("
                        + String.join(", ", Collections.nCopies(legalities.size(), "?"))
                        + ") AND is_current ORDER BY card.name, oracle_id",
                parameters);
    }

    /**
     * Returns the legality of a card in every format.
     *
     * @param card the card
     * @return the legalities, by format
     * @throws SQLException if the database cannot be read
     */
    public Map<String, Legality> legalities(CardData card) throws SQLException {
        return pairs(
                "SELECT format.name, legality FROM card_legality JOIN format ON format.id = format_id"
                        + " WHERE oracle_id = ? ORDER BY format.name",
                card.oracleId().toString());
    }

    /** Returns the legality of every card in a format, by the identifier of the card. */
    Map<String, Legality> legalitiesIn(String format) throws SQLException {
        return pairs(
                "SELECT oracle_id, legality FROM card_legality JOIN format ON format.id = format_id"
                        + " WHERE format.name = ?",
                format);
    }

    private Map<String, Legality> pairs(String sql, String parameter) throws SQLException {
        var pairs = new LinkedHashMap<String, Legality>();
        query(sql, row -> Map.entry(row.getString(1), Legality.of(row.getString(2))), parameter)
                .forEach(pair -> pairs.put(pair.getKey(), pair.getValue()));
        return Collections.unmodifiableMap(pairs);
    }

    /**
     * Lists the names of all cards.
     *
     * @return the names
     * @throws SQLException if the database cannot be read
     */
    public Set<String> names() throws SQLException {
        return strings("SELECT name FROM card WHERE is_current ORDER BY name");
    }

    /**
     * Lists the formats.
     *
     * @return their names, in lower case
     * @throws SQLException if the database cannot be read
     */
    public Set<String> formats() throws SQLException {
        return strings("SELECT name FROM format ORDER BY name");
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
