package be.imgn.mtg.cli;

import be.imgn.toml.Toml;
import be.imgn.toml.TomlConfig;
import be.imgn.toml.TomlMappingException;
import be.imgn.toml.TomlParseException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.jspecify.annotations.Nullable;

/**
 * The runtime configuration, in {@code mtg.toml}. Everything is optional: an absent table or key has its default.
 *
 * @param db the settings of the card database, if any
 */
@TomlConfig
record Configuration(@Nullable Db db) {
    /** The minimum that Scryfall asks for, which is not configurable. */
    private static final Duration SHORTEST_REFRESH = Duration.ofHours(24);

    private static final Duration DEFAULT_REFRESH = Duration.ofDays(7);

    /** Reads and validates the configuration file, or returns the defaults when there is none. */
    static Configuration read(Path file) {
        if (!Files.exists(file)) {
            return new Configuration(null);
        }
        try {
            return Toml.parse(file, Configuration.class);
        } catch (TomlParseException | TomlMappingException | IllegalArgumentException e) {
            throw CommandException.failure(file + ": " + e.getMessage());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Returns how long the downloaded card data is reused. */
    Duration refreshAfter() {
        return db == null || db.refreshAfter() == null ? DEFAULT_REFRESH : db.refreshAfter();
    }

    /**
     * The settings of the card database.
     *
     * @param refreshAfter how long the downloaded card data is reused, if it is not the default
     */
    record Db(@Nullable Duration refreshAfter) {
        Db {
            if (refreshAfter != null && refreshAfter.compareTo(SHORTEST_REFRESH) < 0) {
                throw new IllegalArgumentException(
                        "db.refresh-after is shorter than 24 hours, the minimum that Scryfall asks for: "
                                + refreshAfter);
            }
        }
    }
}
