package be.imgn.mtg.rules;

import java.io.IOException;
import java.net.URI;

/** Downloads documents. */
@FunctionalInterface
public interface Web {
    /**
     * Downloads a document.
     *
     * @param address its address
     * @return its content
     * @throws IOException if it cannot be downloaded
     */
    byte[] get(URI address) throws IOException;
}
