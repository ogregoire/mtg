package be.imgn.mtg.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CitationsTest {
    @TempDir
    Path root;

    private void write(String file, String text) throws IOException {
        var path = root.resolve(file);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text);
    }

    @Test
    void findsAnnotationsAndProse() throws IOException {
        write("a/A.java", "@Rule({\"100.1\", \"100.1a\"})\n// See rule 101.1. Not 1.100.1, 1100.1 or 100.1abc.");
        write("docs/notes.md", "| 704.5aa |");
        write("docs/rules/2026-11-06/README.md", "100.2");
        write("docs/requirements.md", "100.2");
        write("a/target/B.java", "100.2");

        assertThat(Citations.in(root))
                .containsExactly(
                        new Citation("100.1", Path.of("a/A.java"), 1),
                        new Citation("100.1a", Path.of("a/A.java"), 1),
                        new Citation("101.1", Path.of("a/A.java"), 2),
                        new Citation("704.5aa", Path.of("docs/notes.md"), 1));
    }

    @Test
    void reportsRulesThatChangedOrDisappeared() {
        var checked = ComprehensiveRules.parse(SampleRules.TEXT);
        var latest = ComprehensiveRules.parse(SampleRules.TEXT
                .replace("A subrule.", "Another subrule.")
                .replace("101.1. The card", "101.2. The card"));
        var citations = List.of(
                new Citation("100.1", Path.of("A.java"), 1),
                new Citation("100.1a", Path.of("A.java"), 2),
                new Citation("101.1", Path.of("A.java"), 3));

        assertThat(CitationCheck.check(citations, checked, latest))
                .satisfiesExactly(
                        changed -> assertThat(changed)
                                .isInstanceOf(CitationCheck.Problem.Changed.class)
                                .asString()
                                .contains("100.1a changed", "Another subrule.", "A.java:2"),
                        missing -> assertThat(missing)
                                .isInstanceOf(CitationCheck.Problem.Missing.class)
                                .asString()
                                .contains("101.1 does not exist", "A.java:3"));
    }
}
