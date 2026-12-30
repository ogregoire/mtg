package be.imgn.mtg.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Words that were parsed, but whose meaning depends on the words before them.
 *
 * @param <T> the part of the model that they stand for
 */
@FunctionalInterface
interface Phrase<T> {
    /** Returns the meaning. Phrases must be asked for it in the order of the text. */
    T in(Scope scope);

    static <T> Phrase<T> of(T meaning) {
        return _ -> meaning;
    }

    default <R> Phrase<R> map(Function<? super T, ? extends R> mapper) {
        return scope -> mapper.apply(in(scope));
    }

    static <T> Phrase<List<T>> all(List<? extends Phrase<? extends T>> phrases) {
        return scope -> {
            var meanings = new ArrayList<T>();
            for (var phrase : phrases) {
                meanings.add(phrase.in(scope));
            }
            return List.copyOf(meanings);
        };
    }
}
