package be.imgn.mtg.db;

import java.sql.PreparedStatement;
import java.sql.SQLException;

/** Fills in the parameters of statements. */
final class Rows {
    private Rows() {}

    static void bind(PreparedStatement statement, String... values) throws SQLException {
        for (var i = 0; i < values.length; i++) {
            statement.setString(i + 1, values[i]);
        }
    }

    /** Runs an update, and returns the number of changed rows. */
    static int update(PreparedStatement statement, String... values) throws SQLException {
        bind(statement, values);
        return statement.executeUpdate();
    }
}
