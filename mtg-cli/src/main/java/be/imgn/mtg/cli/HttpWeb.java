package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import be.imgn.mtg.db.ScryfallWeb;
import be.imgn.mtg.rules.Web;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandler;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/** Downloads documents over HTTP, one at a time. */
@Singleton
public final class HttpWeb implements Web, ScryfallWeb {
    private static final Duration TIMEOUT = Duration.ofMinutes(10);
    private static final int TOO_MANY_REQUESTS = 429;

    /** The pause before each request, which is the shortest that Scryfall allows between two of them. */
    private static final long PAUSE_MILLIS = 100;

    private final HttpClient client;

    /**
     * Creates a downloader.
     *
     * @param client the client to use
     */
    @Inject
    public HttpWeb(HttpClient client) {
        this.client = client;
    }

    @Override
    public byte[] get(URI address) throws IOException {
        return send(address, "application/json, */*;q=0.9", BodyHandlers.ofByteArray());
    }

    @Override
    public void download(URI address, Path file) throws IOException {
        send(address, "*/*", BodyHandlers.ofFile(file));
    }

    private synchronized <T> T send(URI address, String accept, BodyHandler<T> handler) throws IOException {
        var request = HttpRequest.newBuilder(address)
                .timeout(TIMEOUT)
                .header("User-Agent", CliModule.USER_AGENT)
                .header("Accept", accept)
                .build();
        try {
            TimeUnit.MILLISECONDS.sleep(PAUSE_MILLIS);
            HttpResponse<T> response = client.send(request, handler);
            if (response.statusCode() == TOO_MANY_REQUESTS) {
                throw new IOException(address + " answered 429: there were too many requests. Do not try again now.");
            }
            if (response.statusCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException(address + " answered " + response.statusCode());
            }
            return response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while downloading " + address, e);
        }
    }
}
