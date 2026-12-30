package be.imgn.mtg.db.json;

import be.imgn.gaia.core.io.AtomicFiles;
import be.imgn.gaia.core.io.ByteSource;
import be.imgn.json.JsonParser;
import be.imgn.json.JsonWriter;
import be.imgn.json.bind.JsonRecord;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * What is known about the last checks for new card data.
 *
 * @param lastSuccess when the list of bulk files was last read, if ever
 * @param lastFailure when the last check failed, if it did since then
 * @param files the downloaded files
 */
@JsonRecord
public record SyncState(
        @Nullable Instant lastSuccess, @Nullable Instant lastFailure, List<LocalFile> files) {
    public SyncState {
        files = List.copyOf(files);
    }

    /**
     * Reads the state, which is empty when there is no file.
     *
     * @param file the file
     * @return the state
     * @throws IOException if the file cannot be read
     */
    public static SyncState read(Path file) throws IOException {
        return Files.exists(file)
                ? new JsonParser().parseAs(SyncState.class, ByteSource.of(file))
                : new SyncState(null, null, List.of());
    }

    /**
     * Writes the state.
     *
     * @param file the file
     * @throws IOException if the file cannot be written
     */
    public void write(Path file) throws IOException {
        AtomicFiles.write(file, JsonWriter.pretty().toBytesAs(SyncState.class, this));
    }

    /**
     * Returns this state after a failed check.
     *
     * @param time when it failed
     * @return the new state
     */
    public SyncState failedAt(Instant time) {
        return new SyncState(lastSuccess, time, files);
    }

    /**
     * Returns the local copy of a type of bulk file.
     *
     * @param type the type
     * @return the copy, if it was downloaded
     */
    public Optional<LocalFile> file(String type) {
        return files.stream().filter(file -> file.type().equals(type)).findFirst();
    }

    /**
     * A downloaded file.
     *
     * @param type what it contains
     * @param updatedAt when Scryfall last changed it, at the time of the download
     * @param name its name
     */
    public record LocalFile(String type, Instant updatedAt, String name) {}
}
