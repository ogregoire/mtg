package be.imgn.mtg.fixtures;

import be.imgn.gaia.core.io.AtomicFiles;
import be.imgn.json.JsonWriter;
import be.imgn.mtg.carddata.CardData;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes the fixtures into the sources of this module. */
public final class FixtureWriter {
    private final Path directory;

    /**
     * Creates a writer.
     *
     * @param module the directory of this module
     */
    public FixtureWriter(Path module) {
        this.directory = module.resolve("src/main/resources/be/imgn/mtg/fixtures");
    }

    /**
     * Writes the fixture of a card, unless it is already up to date.
     *
     * @param card the data of the card
     * @return whether the fixture was new or changed
     * @throws IOException if it cannot be written
     */
    public boolean write(CardData card) throws IOException {
        Files.createDirectories(directory);
        var file = directory.resolve(Fixtures.fileName(card.name()));
        var content = JsonWriter.pretty().formatAs(CardData.class, card) + "\n";
        if (Files.exists(file) && Files.readString(file, StandardCharsets.UTF_8).equals(content)) {
            return false;
        }
        AtomicFiles.writeString(file, content);
        return true;
    }
}
