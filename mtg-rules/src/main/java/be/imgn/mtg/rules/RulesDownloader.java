package be.imgn.mtg.rules;

import be.imgn.gaia.core.io.AtomicFiles;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.regex.Pattern;

/** Downloads the latest version of the Comprehensive Rules. */
public final class RulesDownloader {
    private static final URI PAGE = URI.create("https://magic.wizards.com/en/rules");
    private static final Pattern LINK =
            Pattern.compile("https://media\\.wizards\\.com/[^\"<>]*MagicCompRules[^\"<>]*\\.txt");

    /** The page is checked at most once a day. */
    private static final Duration CHECK_INTERVAL = Duration.ofDays(1);

    private final RulesLibrary library;
    private final Web web;
    private final Clock clock;
    private final Path lastCheck;

    /**
     * Creates a downloader.
     *
     * @param library where to keep the versions
     * @param web how to download them
     * @param clock what time it is
     * @param lastCheck the file that remembers when the page was last checked
     */
    public RulesDownloader(RulesLibrary library, Web web, Clock clock, Path lastCheck) {
        this.library = library;
        this.web = web;
        this.clock = clock;
        this.lastCheck = lastCheck;
    }

    /**
     * Downloads the latest version, unless it is already there or the page was checked less than a day ago.
     *
     * @return what happened
     * @throws IOException if the page or the rules cannot be downloaded or are not as expected
     */
    public Outcome sync() throws IOException {
        var now = clock.instant();
        if (Files.exists(lastCheck)) {
            var next = Instant.parse(Files.readString(lastCheck).strip()).plus(CHECK_INTERVAL);
            if (now.isBefore(next)) {
                return new Outcome.CheckedRecently(next);
            }
        }
        var page = new String(web.get(PAGE), StandardCharsets.UTF_8);
        var link = LINK.matcher(page);
        if (!link.find()) {
            throw new IOException("There is no link to the TXT version of the rules on " + PAGE);
        }
        // The links of the page contain unescaped spaces.
        var address = link.group().replace(" ", "%20");
        var outcome = download(address);
        Files.createDirectories(lastCheck.toAbsolutePath().getParent());
        AtomicFiles.writeString(lastCheck, now + "\n");
        return outcome;
    }

    private Outcome download(String address) throws IOException {
        var known = library.downloadedFrom(address);
        if (known.isPresent()) {
            return new Outcome.UpToDate(known.orElseThrow());
        }
        var document = web.get(URI.create(address));
        LocalDate version;
        try {
            version = ComprehensiveRules.parse(new String(document, StandardCharsets.UTF_8))
                    .effectiveDate();
        } catch (IllegalArgumentException e) {
            throw new IOException(address + ": " + e.getMessage(), e);
        }
        if (library.versions().stream().anyMatch(existing -> !existing.isBefore(version))) {
            return new Outcome.UpToDate(library.versions().getLast());
        }
        library.add(version, document, address);
        return new Outcome.Downloaded(version);
    }

    /** What a sync did. */
    public sealed interface Outcome {
        /**
         * Nothing was requested, because the page was checked less than a day ago.
         *
         * @param next when the page can be checked again
         */
        record CheckedRecently(Instant next) implements Outcome {}

        /**
         * The latest version was already there.
         *
         * @param version its effective date
         */
        record UpToDate(LocalDate version) implements Outcome {}

        /**
         * A new version was downloaded.
         *
         * @param version its effective date
         */
        record Downloaded(LocalDate version) implements Outcome {}
    }
}
