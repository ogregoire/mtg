package be.imgn.mtg.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIOException;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RulesDownloaderTest {
    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");
    private static final LocalDate VERSION = LocalDate.of(2026, 11, 6);

    @TempDir
    Path directory;

    private final List<URI> requests = new ArrayList<>();
    private RulesLibrary library;
    private String page = "<a href=\"https://media.wizards.com/2026/downloads/MagicCompRules 20261106.txt\">TXT</a>";

    @BeforeEach
    void createLibrary() {
        library = new RulesLibrary(directory.resolve("rules"));
    }

    private RulesDownloader.Outcome sync(Instant now) throws IOException {
        Web web = address -> {
            requests.add(address);
            return (address.getPath().endsWith(".txt") ? SampleRules.TEXT : page).getBytes(StandardCharsets.UTF_8);
        };
        return new RulesDownloader(library, web, Clock.fixed(now, ZoneOffset.UTC), directory.resolve("state/check"))
                .sync();
    }

    @Test
    void downloadsTheDocumentUnchangedUnderItsEffectiveDate() throws IOException {
        assertThat(sync(NOW)).isEqualTo(new RulesDownloader.Outcome.Downloaded(VERSION));

        assertThat(directory.resolve("rules/2026-11-06/rules.txt")).hasContent(SampleRules.TEXT);
        assertThat(library.latest().effectiveDate()).isEqualTo(VERSION);
        assertThat(requests)
                .last()
                .isEqualTo(URI.create("https://media.wizards.com/2026/downloads/MagicCompRules%2020261106.txt"));
    }

    @Test
    void checksThePageAtMostOnceADay() throws IOException {
        sync(NOW);
        requests.clear();

        assertThat(sync(NOW.plusSeconds(86_399)))
                .isEqualTo(new RulesDownloader.Outcome.CheckedRecently(NOW.plusSeconds(86_400)));
        assertThat(requests).isEmpty();
    }

    @Test
    void neverDownloadsAVersionTwice() throws IOException {
        sync(NOW);
        requests.clear();
        Files.delete(directory.resolve("state/check"));

        assertThat(sync(NOW)).isEqualTo(new RulesDownloader.Outcome.UpToDate(VERSION));
        assertThat(requests).hasSize(1);
    }

    @Test
    void failsWithoutRememberingTheCheckWhenThePageHasNoLink() throws IOException {
        page = "<html></html>";

        assertThatIOException().isThrownBy(() -> sync(NOW)).withMessageContaining("no link");
        assertThat(directory.resolve("state/check")).doesNotExist();
    }
}
