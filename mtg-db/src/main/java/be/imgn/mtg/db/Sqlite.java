package be.imgn.mtg.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import org.sqlite.SQLiteConfig;

/** Opens database files. */
final class Sqlite {
    private Sqlite() {}

    /**
     * Opens a database.
     *
     * @param file the file of the database
     * @param temporary where the driver may put the native library that it extracts
     * @param readOnly whether the database is only read, which several processes can do at the same time
     */
    static Connection open(Path file, Path temporary, boolean readOnly) throws SQLException {
        try {
            Files.createDirectories(temporary);
        } catch (IOException e) {
            throw new SQLException(e);
        }
        System.setProperty("org.sqlite.tmpdir", temporary.toString());
        var config = new SQLiteConfig();
        config.setReadOnly(readOnly);
        if (!readOnly) {
            // A new file only replaces the old one once it is complete, so it needs no protection while it is written.
            config.setJournalMode(SQLiteConfig.JournalMode.OFF);
            config.setSynchronous(SQLiteConfig.SynchronousMode.OFF);
        }
        return config.createConnection("jdbc:sqlite:" + file);
    }
}
