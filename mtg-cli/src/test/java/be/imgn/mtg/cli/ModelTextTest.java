package be.imgn.mtg.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModelTextTest {
    @Test
    void keepsWhatFitsOnOneLine() {
        assertThat(ModelText.indented(List.of(1, 2))).isEqualTo("[1, 2]");
    }

    @Test
    void breaksWhatDoesNotFit() {
        var wide = Collections.nCopies(30, "a");
        assertThat(ModelText.indented("Outer[first=%s, second=Inner[value=b], third=[]]".formatted(wide)))
                .isEqualTo("""
                        Outer[
                          first=%s,
                          second=Inner[value=b],
                          third=[]
                        ]""".formatted(wide));
    }

    @Test
    void onlyAddsSpaceAndLines() {
        var text = "Outer[%s, x=[%s]]".formatted(Collections.nCopies(60, "a"), Collections.nCopies(60, "b"));
        assertThat(ModelText.indented(text).replaceAll("\\s", "")).isEqualTo(text.replaceAll("\\s", ""));
    }
}
