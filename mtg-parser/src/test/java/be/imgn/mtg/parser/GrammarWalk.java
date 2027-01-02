package be.imgn.mtg.parser;

import com.google.common.labs.parse.Parser;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.InaccessibleObjectException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Finds every choice of the grammar, and the literal texts that each of its alternatives can begin with.
 *
 * <p>dot-parse does not publish the structure of a parser, so this reads it by reflection: the alternatives of a choice
 * are the field {@code parsers} of {@code OrParser}, and the texts that a parser can begin with are the result of
 * {@code Parser.getPrefixes()}, which dot-parse computes to skip the alternatives that cannot match. A parser that is
 * made from another one and begins like it, as a sequence, a {@code map} or a {@code followedBy} does, is an inner
 * class of {@code Parser.SamePrefix}, whose enclosing instance is the parser that it begins with. All of these are
 * internal to dot-parse 11.4; with a version that changes them, this class fails instead of finding nothing.
 *
 * <p>A parser that a function creates while the text is read, as for {@code flatMap}, is found only if the function
 * takes it from a constant.
 */
final class GrammarWalk {
    private static final String CHOICE = "com.google.common.labs.parse.OrParser";
    private static final String SAME_PREFIX = "com.google.common.labs.parse.Parser$SamePrefix";
    private static final List<String> WALKED = List.of("com.google.common.labs.parse", "be.imgn.mtg.parser");

    private GrammarWalk() {}

    /**
     * Returns the choices that can be reached from the constants of classes.
     *
     * @param grammar the classes whose static fields hold the grammar
     */
    static List<Choice> choices(List<Class<?>> grammar) throws ReflectiveOperationException {
        var owners = new IdentityHashMap<Object, String>();
        var constants = new IdentityHashMap<Object, String>();
        var pending = new ArrayDeque<Object>();
        for (var type : grammar) {
            for (var field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    var name = type.getSimpleName() + "." + field.getName();
                    value(field, type).ifPresent(constant -> {
                        constants.putIfAbsent(constant, name);
                        add(constant, name, owners, pending);
                    });
                }
            }
        }
        var choices = new ArrayList<Choice>();
        while (!pending.isEmpty()) {
            var object = pending.remove();
            var owner = Objects.requireNonNull(owners.get(object));
            if (object.getClass().getName().equals(CHOICE)) {
                choices.add(new Choice(owner, alternatives(object), sameBeginnings(object, constants)));
            }
            for (var part : parts(object)) {
                add(part, owner, owners, pending);
            }
        }
        if (choices.isEmpty()) {
            throw new IllegalStateException("This version of dot-parse has no " + CHOICE);
        }
        return choices;
    }

    private static List<Set<String>> alternatives(Object choice) throws ReflectiveOperationException {
        var parsers = choice.getClass().getDeclaredField("parsers");
        parsers.setAccessible(true);
        var alternatives = new ArrayList<Set<String>>();
        for (var alternative : (List<?>) Objects.requireNonNull(parsers.get(choice))) {
            alternatives.add(beginnings(alternative));
        }
        return alternatives;
    }

    /**
     * Returns the parsers that two alternatives of a choice both begin with: the same instance, which is then tried
     * once for each of them, whether it begins with a literal text or not. Each is the largest such parser of an
     * alternative, named by its constant, or by its class.
     */
    private static Set<String> sameBeginnings(Object choice, Map<Object, String> constants)
            throws ReflectiveOperationException {
        var parsers = choice.getClass().getDeclaredField("parsers");
        parsers.setAccessible(true);
        var seen = new IdentityHashMap<Object, Boolean>();
        var same = new TreeSet<String>();
        for (var alternative : (List<?>) Objects.requireNonNull(parsers.get(choice))) {
            var found = false;
            for (var first : firstParsers(alternative)) {
                if (seen.put(first, true) != null && !found) {
                    same.add(constants.getOrDefault(first, first.getClass().getName()));
                    found = true;
                }
            }
        }
        return same;
    }

    /** Returns a parser and the parsers that it begins with, down to the one that is not made from another. */
    private static List<Object> firstParsers(Object parser) throws ReflectiveOperationException {
        var first = new ArrayList<Object>();
        var current = Optional.of(parser);
        while (current.isPresent()) {
            first.add(current.get());
            current = enclosing(current.get());
        }
        return first;
    }

    /** Returns the parser that a parser is made from and begins like, if there is one. */
    private static Optional<Object> enclosing(Object parser) throws ReflectiveOperationException {
        for (Class<?> type = parser.getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().equals(SAME_PREFIX)) {
                var outer = type.getDeclaredField("this$0");
                outer.setAccessible(true);
                return Optional.ofNullable(outer.get(parser));
            }
        }
        return Optional.empty();
    }

    /** Returns the literal texts that a parser can begin with, or none if it can also begin otherwise. */
    static Set<String> beginnings(Object parser) throws ReflectiveOperationException {
        Method prefixes = Parser.class.getDeclaredMethod("getPrefixes");
        prefixes.setAccessible(true);
        var texts = new ArrayList<String>();
        for (var text : (Set<?>) Objects.requireNonNull(prefixes.invoke(parser))) {
            texts.add((String) text);
        }
        return texts.contains("") ? Set.of() : Set.copyOf(texts);
    }

    /** Remembers an object to visit. The constants come first, so its owner is the constant that is the closest. */
    private static void add(Object object, String owner, Map<Object, String> owners, ArrayDeque<Object> pending) {
        if (isWalked(object) && owners.putIfAbsent(object, owner) == null) {
            pending.add(object);
        }
    }

    /** Whether an object can hold a part of the grammar: a parser, a function that a parser calls, or a collection. */
    private static boolean isWalked(Object object) {
        var type = object.getClass();
        if (type.isArray()) {
            return !type.getComponentType().isPrimitive();
        }
        if (object instanceof Collection || object instanceof AtomicReference) {
            return true;
        }
        return WALKED.contains(type.getPackageName()) && !type.isEnum() && !type.isRecord();
    }

    private static List<Object> parts(Object object) throws ReflectiveOperationException {
        var parts = new ArrayList<Object>();
        if (object.getClass().isArray()) {
            for (int index = 0; index < Array.getLength(object); index++) {
                Optional.ofNullable(Array.get(object, index)).ifPresent(parts::add);
            }
        } else if (object instanceof Collection<?> collection) {
            collection.stream().filter(Objects::nonNull).forEach(parts::add);
        } else if (object instanceof AtomicReference<?> reference) {
            Optional.ofNullable(reference.get()).ifPresent(parts::add);
        } else {
            for (Class<?> type = object.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
                for (var field : type.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())
                            && !field.getType().isPrimitive()) {
                        value(field, object).ifPresent(parts::add);
                    }
                }
            }
        }
        return parts;
    }

    /** Returns the value of a field, if it has one. For a static field, the owner is not used. */
    private static Optional<Object> value(Field field, Object owner) throws ReflectiveOperationException {
        try {
            field.setAccessible(true);
        } catch (InaccessibleObjectException e) {
            throw new IllegalStateException("The grammar cannot be inspected: " + field, e);
        }
        return Optional.ofNullable(field.get(owner));
    }

    /**
     * One choice.
     *
     * @param owner the constant that is the closest to the choice, as in {@code Statics.COMBAT}
     * @param alternatives for each alternative, in order, the texts that it can begin with; none if it can also begin
     *     otherwise
     * @param sameBeginnings the parsers that two alternatives both begin with
     */
    record Choice(String owner, List<Set<String>> alternatives, Set<String> sameBeginnings) {}
}
