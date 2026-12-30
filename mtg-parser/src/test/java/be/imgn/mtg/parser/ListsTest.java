package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ListsTest {
    private static final Parser<String> ITEM = Words.phrase("A", "B", "C", "D");

    private static List<String> parse(Parser<List<String>> parser, String text) {
        return parser.parseSkipping(character -> character == ' ', text);
    }

    @Test
    void aListHasOneOrMoreItems() {
        assertThat(parse(Lists.andList(ITEM), "A")).containsExactly("A");
        assertThat(parse(Lists.andList(ITEM), "A and B")).containsExactly("A", "B");
        assertThat(parse(Lists.andList(ITEM), "A, and B")).containsExactly("A", "B");
        assertThat(parse(Lists.andList(ITEM), "A, B, and C")).containsExactly("A", "B", "C");
        assertThat(parse(Lists.andList(ITEM), "A, B, C, and D")).containsExactly("A", "B", "C", "D");
    }

    @ParameterizedTest
    @ValueSource(strings = {"A, B", "A, B and C", "A B", "A and B and C", "A or B", "A and/or B", "A,", "A and"})
    void whatIsNotAListFails(String text) {
        assertThatThrownBy(() -> parse(Lists.andList(ITEM), text)).isInstanceOf(Parser.ParseException.class);
    }

    @Test
    void eachListHasItsConjunctions() {
        assertThat(List.of("and", "or", "and/or")).allSatisfy(word -> {
            var text = "A, B, %s C".formatted(word);
            assertThat(matches(Lists.andList(ITEM), text)).isEqualTo(word.equals("and"));
            assertThat(matches(Lists.orList(ITEM), text)).isEqualTo(word.equals("or"));
            assertThat(matches(Lists.andOrList(ITEM), text)).isEqualTo(word.equals("and/or"));
            assertThat(matches(Lists.inclusiveList(ITEM), text)).isEqualTo(!word.equals("or"));
            assertThat(matches(Lists.disjunctionList(ITEM), text)).isEqualTo(!word.equals("and"));
            assertThat(matches(Lists.unionList(ITEM), text)).isTrue();
            assertThat(matches(Lists.joinedList(ITEM, Words.phrase(word)), text))
                    .isTrue();
        });
    }

    private static boolean matches(Parser<List<String>> parser, String text) {
        try {
            return parse(parser, text).equals(List.of("A", "B", "C"));
        } catch (Parser.ParseException _) {
            return false;
        }
    }

    @Test
    void someItemsAreDifferent() {
        var quoted = Words.phrase("\"A").followedBy(",\"");
        assertThat(parse(Lists.andList(ITEM, quoted), "B, \"A,\" and C")).containsExactly("B", "\"A", "C");
        assertThat(parse(Lists.disjunctionList(ITEM, ITEM.followedBy(Words.phrase("with D"))), "A, B with D, or C"))
                .containsExactly("A", "B", "C");
    }

    @Test
    void theRestOfAListNeedsAnotherItem() {
        assertThat(parse(Lists.andListTail(ITEM), "and B")).containsExactly("B");
        assertThat(parse(Lists.orListTail(ITEM), ", B, or C")).containsExactly("B", "C");
        assertThatThrownBy(() -> parse(Lists.orListTail(ITEM), "B")).isInstanceOf(Parser.ParseException.class);
    }

    /** Lists in lists must not multiply the number of times that the same text is parsed. */
    @Test
    void anItemIsParsedOnceInNestedLists() {
        var parsed = new AtomicInteger();
        Parser<List<String>> nested = ITEM.map(item -> {
            parsed.incrementAndGet();
            return List.of(item);
        });
        for (var depth = 0; depth < 10; depth++) {
            nested = Lists.andList(nested)
                    .map(lists -> lists.stream().flatMap(List::stream).toList());
        }
        assertThat(parse(nested, "A")).containsExactly("A");
        assertThat(parsed).hasValue(1);
    }
}
