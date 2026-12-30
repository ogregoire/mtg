package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import com.google.common.labs.parse.Parser;
import java.util.ArrayList;
import java.util.List;

/**
 * Lists as English writes them: "A", "A and B" and "A, B, and C".
 *
 * <p>Every list in the grammar comes from here, because a list is easily made slow. An alternative for each form, such
 * as one for "A", one for "A and B" and one for "A, B, and C", parses the first item again for each of them, and the
 * time multiplies when the items contain lists too. Here, the first item is parsed once, and what follows it fails at
 * its first word when there is no list.
 *
 * <p>A list of three or more items needs the comma before the conjunction, as in oracle text. One of two items may have
 * it.
 */
final class Lists {
    private Lists() {}

    /** Matches a list with "and". */
    static <T> Parser<List<T>> andList(Parser<T> item) {
        return list(item, phrase("and"));
    }

    /**
     * Matches a list with "and", of which some items contain the comma that follows them, as in {@code haste, "A," and
     * "B."}.
     *
     * @param item an item without a comma
     * @param itemWithComma an item together with its comma
     */
    static <T> Parser<List<T>> andList(Parser<T> item, Parser<T> itemWithComma) {
        return list(item, phrase("and"), anyOf(item.followedBy(","), itemWithComma));
    }

    /** Matches the rest of a list with "and" after its first item: "and B", ", and B" or ", B, and C". */
    static <T> Parser<List<T>> andListTail(Parser<T> item) {
        return listTail(item, phrase("and"), item.followedBy(","));
    }

    /** Matches a list with "or". */
    static <T> Parser<List<T>> orList(Parser<T> item) {
        return list(item, phrase("or"));
    }

    /** Matches the rest of a list with "or" after its first item: "or B", ", or B" or ", B, or C". */
    static <T> Parser<List<T>> orListTail(Parser<T> item) {
        return listTail(item, phrase("or"), item.followedBy(","));
    }

    /** Matches a list with "and/or". */
    static <T> Parser<List<T>> andOrList(Parser<T> item) {
        return list(item, phrase("and/or"));
    }

    /** Matches a list with "and" or "and/or". */
    static <T> Parser<List<T>> inclusiveList(Parser<T> item) {
        return list(item, phrase("and", "and/or"));
    }

    /** Matches a list with "or" or "and/or". */
    static <T> Parser<List<T>> disjunctionList(Parser<T> item) {
        return list(item, phrase("or", "and/or"));
    }

    /**
     * Matches a list with "or" or "and/or", of which the items between two commas are different, as in "A, B with C, or
     * D".
     *
     * @param item the first and the last item
     * @param middle the items between them, without their comma
     */
    static <T> Parser<List<T>> disjunctionList(Parser<T> item, Parser<T> middle) {
        return list(item, phrase("or", "and/or"), middle.followedBy(","));
    }

    /**
     * Matches a list with "and", "or" or "and/or", for descriptions where all of these add an alternative, as in
     * "instant and sorcery cards".
     */
    static <T> Parser<List<T>> unionList(Parser<T> item) {
        return list(item, phrase("and", "or", "and/or"));
    }

    /** Matches a list with another conjunction. */
    static <T> Parser<List<T>> joinedList(Parser<T> item, Parser<?> conjunction) {
        return list(item, conjunction);
    }

    private static <T> Parser<List<T>> list(Parser<T> item, Parser<?> conjunction) {
        return list(item, conjunction, item.followedBy(","));
    }

    private static <T> Parser<List<T>> list(Parser<T> item, Parser<?> conjunction, Parser<T> itemWithComma) {
        return item.<List<T>>map(List::of)
                .optionallyFollowedBy(listTail(item, conjunction, itemWithComma), Lists::concat);
    }

    private static <T> Parser<List<T>> listTail(Parser<T> item, Parser<?> conjunction, Parser<T> itemWithComma) {
        Parser<List<T>> last = conjunction.then(item).map(List::of);
        Parser<List<T>> afterComma =
                string(",").then(anyOf(last, sequence(itemWithComma.atLeastOnce(), last, Lists::concat)));
        return anyOf(afterComma, last);
    }

    private static <T> List<T> concat(List<T> first, List<T> others) {
        var all = new ArrayList<T>(first.size() + others.size());
        all.addAll(first);
        all.addAll(others);
        return List.copyOf(all);
    }
}
