package be.imgn.mtg.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationTest {
    @TempDir
    Path directory;

    private Configuration read(String text) throws IOException {
        return Configuration.read(Files.writeString(directory.resolve("mtg.toml"), text));
    }

    @Test
    void theFileAndEverySettingAreOptional() throws IOException {
        assertThat(Configuration.read(directory.resolve("missing.toml")).refreshAfter())
                .isEqualTo(Duration.ofDays(7));
        assertThat(read("").refreshAfter()).isEqualTo(Duration.ofDays(7));
        assertThat(read("[db]").refreshAfter()).isEqualTo(Duration.ofDays(7));
    }

    @Test
    void readsTheSettings() throws IOException {
        assertThat(read("[db]\nrefresh-after = \"3d\"").refreshAfter()).isEqualTo(Duration.ofDays(3));
    }

    @Test
    void theCommittedFileShowsTheDefaults() {
        assertThat(Configuration.read(Path.of("../mtg.toml")).refreshAfter())
                .isEqualTo(new Configuration(null).refreshAfter());
    }

    @Test
    void namesAnUnknownKeyAndAnInvalidValue() {
        assertThatExceptionOfType(CommandException.class)
                .isThrownBy(() -> read("[db]\nrefresh = \"3d\""))
                .withMessageContaining("refresh");
        assertThatExceptionOfType(CommandException.class)
                .isThrownBy(() -> read("[db]\nrefresh-after = \"3h\""))
                .withMessageContaining("db.refresh-after");
    }
}
