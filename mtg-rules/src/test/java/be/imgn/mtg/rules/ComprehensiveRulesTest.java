package be.imgn.mtg.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ComprehensiveRulesTest {
    private final ComprehensiveRules rules = ComprehensiveRules.parse(SampleRules.TEXT);

    @Test
    void readsTheEffectiveDate() {
        assertThat(rules.effectiveDate()).isEqualTo(LocalDate.of(2026, 11, 6));
    }

    @Test
    void readsRulesWithTheirExamplesAndParagraphs() {
        assertThat(rules.rule("100.1a")).hasValue(new RuleText("100.1a", "A subrule.\nExample: It\u2019s an example."));
        assertThat(rules.rule("101.1")).hasValue(new RuleText("101.1", "The card wins.\nAnother paragraph."));
        assertThat(rules.rule("101.2")).isEmpty();
    }

    @Test
    void findsWhatIsUnderAnEntry() {
        assertThat(rules.withSubrules("100.1")).extracting(RuleText::number).containsExactly("100.1", "100.1a");
        assertThat(rules.withSubrules("100"))
                .extracting(RuleText::number)
                .containsExactly("100", "100.1", "100.1a", "100.10");
        assertThat(rules.withSubrules("1")).hasSize(7);
        assertThat(rules.withSubrules("10")).isEmpty();
    }

    @Test
    void searchesWhateverTheCaseAndTheQuotes() {
        assertThat(rules.searchRules("\"ANY\" game"))
                .extracting(RuleText::number)
                .containsExactly("100.1");
        assertThat(rules.searchRules("it's an")).extracting(RuleText::number).containsExactly("100.1a");
        assertThat(rules.searchGlossary("ability word"))
                .containsExactly(new GlossaryEntry("Ability Word", "No rules meaning."));
    }

    @Test
    void rejectsAnotherDocument() {
        assertThatIllegalArgumentException().isThrownBy(() -> ComprehensiveRules.parse("<html>"));
    }
}
