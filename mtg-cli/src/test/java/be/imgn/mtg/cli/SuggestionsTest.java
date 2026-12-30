package be.imgn.mtg.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class SuggestionsTest {
    @Test
    void computesTheEditDistanceIgnoringCase() {
        assertThat(Suggestions.distance("kitten", "sitting")).isEqualTo(3);
        assertThat(Suggestions.distance("Rules", "rules")).isZero();
        assertThat(Suggestions.distance("", "abc")).isEqualTo(3);
    }

    @Test
    void findsTheNearestName() {
        assertThat(Suggestions.nearest("snyc", List.of("show", "sync", "search")))
                .isEqualTo("sync");
    }
}
