package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.db.CardDatabase;
import be.imgn.mtg.db.CardSet;
import java.nio.file.NoSuchFileException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Finds the cards that the arguments of a command name. */
public final class Cards {
    private final Workspace workspace;

    /**
     * Creates the finder.
     *
     * @param workspace where the database is
     */
    @Inject
    public Cards(Workspace workspace) {
        this.workspace = workspace;
    }

    /**
     * Reads something from the database.
     *
     * @param query what to read
     * @param <T> the type of the result
     * @return the result
     * @throws CommandException if there is no database, or it cannot be read
     */
    <T> T query(Query<T> query) {
        try (var database = CardDatabase.open(workspace.database(), workspace.temporary())) {
            return query.read(database);
        } catch (NoSuchFileException e) {
            throw CommandException.failure("There is no card database yet. Run ./mtg db sync first.");
        } catch (SQLException e) {
            throw CommandException.failure(e);
        }
    }

    /**
     * Finds a card.
     *
     * @param database the database
     * @param name its full name, or the name of one of its faces
     * @return the card
     * @throws SQLException if the database cannot be read
     * @throws CommandException if there is no such card
     */
    static CardData card(CardDatabase database, String name) throws SQLException {
        var card = database.byName(name);
        if (card.isEmpty()) {
            throw Suggestions.unknown("card", name, database.names());
        }
        return card.orElseThrow();
    }

    /**
     * Finds a set.
     *
     * @param database the database
     * @param nameOrCode its name or its code, whatever the case
     * @return the set
     * @throws SQLException if the database cannot be read
     * @throws CommandException if there is no such set
     */
    static CardSet set(CardDatabase database, String nameOrCode) throws SQLException {
        return set(database.sets(), nameOrCode);
    }

    /**
     * Finds a set.
     *
     * @param sets the sets to search
     * @param nameOrCode its name or its code, whatever the case
     * @return the set
     * @throws CommandException if there is no such set
     */
    static CardSet set(List<CardSet> sets, String nameOrCode) {
        var known = new ArrayList<String>();
        for (var set : sets) {
            if (set.code().equalsIgnoreCase(nameOrCode) || set.name().equalsIgnoreCase(nameOrCode)) {
                return set;
            }
            known.add(set.code());
            known.add(set.name());
        }
        throw Suggestions.unknown("set", nameOrCode, known);
    }

    /**
     * Reads something from the database.
     *
     * @param <T> the type of the result
     */
    @FunctionalInterface
    interface Query<T> {
        T read(CardDatabase database) throws SQLException;
    }
}
