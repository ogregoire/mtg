package be.imgn.mtg.engine.state;

import static be.imgn.gaia.core.collect.Sets.setCopy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.mana.ManaCost;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Replaces a word everywhere in an element of the model. A name is text of its own, and mana symbols are not words, so
 * neither changes.
 */
@Rule({"612.1", "612.2"})
record TextChange(Object from, Object to) {
    /** Returns the element with the other word. Replacing a word never changes the type of an element. */
    @SuppressWarnings("unchecked")
    <T> T apply(T element) {
        return (T) replace(element);
    }

    private Object replace(Object element) {
        if (element.equals(from)) {
            return to;
        }
        return switch (element) {
            case ManaCost cost -> cost;
            case List<?> list -> list.stream().map(this::replace).toList();
            case Set<?> set -> {
                var replaced = new LinkedHashSet<>();
                set.forEach(part -> replaced.add(replace(part)));
                yield setCopy(replaced);
            }
            case Record parts -> replaceParts(parts);
            default -> element;
        };
    }

    private Object replaceParts(Record element) {
        try {
            var components = element.getClass().getRecordComponents();
            var parts = new Object[components.length];
            for (var i = 0; i < components.length; i++) {
                parts[i] = replace(components[i].getAccessor().invoke(element));
            }
            var types = Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
            return element.getClass().getDeclaredConstructor(types).newInstance(parts);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the model consists of public records", e);
        }
    }
}
