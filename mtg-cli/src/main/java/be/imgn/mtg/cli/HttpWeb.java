package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.mtg.rules.Web;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;

/** Downloads documents over HTTP. */
public final class HttpWeb implements Web {
    private static final Duration TIMEOUT = Duration.ofMinutes(2);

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
        var request = HttpRequest.newBuilder(address)
                .timeout(TIMEOUT)
                .header("User-Agent", CliModule.USER_AGENT)
                .header("Accept", "*/*")
                .build();
        try {
            var response = client.send(request, BodyHandlers.ofByteArray());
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
