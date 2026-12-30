package be.imgn.mtg.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Checks the project itself against the latest rules in {@code docs/rules}. */
class ProjectCitationsTest {
    private static final Path ROOT = Path.of("..").toAbsolutePath().normalize();

    @Test
    void everyCitedRuleExistsInTheLatestVersion() {
        var rules = new RulesLibrary(ROOT.resolve("docs/rules")).latest();

        assertThat(Citations.in(ROOT))
                .isNotEmpty()
                .allSatisfy(citation -> assertThat(rules.rule(citation.number()))
                        .as("rule %s, cited in %s", citation.number(), citation)
                        .isPresent());
    }

    @Test
    void readsEveryRuleOfTheLatestVersion() {
        var rules = new RulesLibrary(ROOT.resolve("docs/rules")).latest();

        assertThat(rules.withSubrules("704.5")).hasSizeGreaterThan(20);
        assertThat(rules.searchGlossary("ability word")).isNotEmpty();
        for (var section = 1; section <= 9; section++) {
            assertThat(rules.rule(Integer.toString(section))).isPresent();
        }
    }
}
