package be.imgn.mtg.db;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;

/** Requests documents from Scryfall, one at a time and never too fast. */
public interface ScryfallWeb {
    /**
     * Reads a document of the API.
     *
     * @param address where it is
     * @return the document
     * @throws IOException if it cannot be read
     */
    byte[] get(URI address) throws IOException;

    /**
     * Downloads a file.
     *
     * @param address where it is
     * @param file where to write it
     * @throws IOException if it cannot be downloaded completely
     */
    void download(URI address, Path file) throws IOException;
}
