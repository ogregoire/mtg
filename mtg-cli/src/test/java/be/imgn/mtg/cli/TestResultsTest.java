package be.imgn.mtg.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestResultsTest {
    @TempDir
    private Path root;

    private TestResults results(String... lines) throws IOException {
        var workspace = new Workspace(root, root);
        Files.createDirectories(workspace.results());
        Files.write(workspace.results().resolve("card-tests.tsv"), List.of(lines));
        return new TestResults(workspace);
    }

    @Test
    void readsTheResultsOfEachCard() throws IOException {
        var byCard = results("Shock\tA.one\tpassed\t5", "Shock\tA.two\tfailed\t6", "Opt\tB.one\tpassed\t7")
                .byCard();

        assertThat(byCard).containsOnlyKeys("Shock", "Opt");
        assertThat(byCard.get("Shock"))
                .containsExactly(
                        new TestResults.Result("A.one", true, Instant.ofEpochSecond(5)),
                        new TestResults.Result("A.two", false, Instant.ofEpochSecond(6)));
    }

    @Test
    void hasNoResultsBeforeTheFirstRun() {
        assertThat(new TestResults(new Workspace(root, root)).byCard()).isEmpty();
    }

    @Test
    void rejectsAnythingElse() throws IOException {
        var results = results("Shock\tpassed");
        assertThatThrownBy(results::byCard).hasMessageContaining("Not a result of a card test");
    }

    @Test
    void findsTheLastChangeOfTheCode() throws IOException {
        var source = Files.createDirectories(root.resolve("module")).resolve("A.java");
        Files.createFile(source);
        assertThat(results().lastChange())
                .isEqualTo(Files.getLastModifiedTime(source).toInstant());
    }
}
