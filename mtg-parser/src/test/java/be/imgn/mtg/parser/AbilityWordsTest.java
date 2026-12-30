package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.rules.RulesLibrary;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Compares the ability words with those of the latest rules. */
@Tag("repo")
class AbilityWordsTest {
    @Test
    @Rule("207.2c")
    void areThoseOfTheRules() {
        var introduction = "The ability words are ";
        var rule = new RulesLibrary(Path.of("..", "docs", "rules").toAbsolutePath())
                .latest()
                .rule("207.2c")
                .orElseThrow()
                .text();
        var list = rule.substring(rule.indexOf(introduction) + introduction.length())
                .replace('’', '\'')
                .replaceAll("\\..*", "")
                .replace(", and ", ", ");
        assertThat(AbilityWords.ALL).containsExactlyInAnyOrderElementsOf(Arrays.asList(list.split(", ")));
    }
}
