package be.imgn.mtg.db;

import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintId;
import be.imgn.mtg.carddata.PrintSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * The prints of the card database. It opens the database for each question, so that it holds nothing open and can be
 * shared. It fails with an {@link UncheckedIOException} whose cause is a {@link NoSuchFileException} when there is no
 * database yet.
 */
public final class DatabasePrints implements PrintSource {
    private final Path directory;
    private final Path temporary;

    /**
     * Creates the source.
     *
     * @param directory the directory of the database
     * @param temporary where the driver may put temporary files
     */
    public DatabasePrints(Path directory, Path temporary) {
        this.directory = directory;
        this.temporary = temporary;
    }

    @Override
    public List<PrintData> prints(String set) {
        return read(database -> List.copyOf(database.prints(set, false)));
    }

    @Override
    public Optional<PrintData> print(PrintId id) {
        return read(database -> database.print(id));
    }

    private <T> T read(Query<T> query) {
        try (var database = CardDatabase.open(directory, temporary)) {
            return query.read(database);
        } catch (NoSuchFileException e) {
            throw new UncheckedIOException(e);
        } catch (SQLException e) {
            throw new UncheckedIOException(new IOException(e.getMessage(), e));
        }
    }

    /** Reads something from the database. */
    @FunctionalInterface
    private interface Query<T> {
        T read(CardDatabase database) throws SQLException;
    }
}
