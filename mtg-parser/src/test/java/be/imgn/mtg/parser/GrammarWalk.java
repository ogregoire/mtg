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
    private static final String SEQUENCE = "com.google.common.labs.parse.Parser$13";
    private static final String REPETITION = "com.google.common.labs.parse.Parser$15";
    private static final String OPTIONAL = "com.google.common.labs.parse.Parser$OrEmpty$1";
    private static final String CREATED_LATER = "com.google.common.labs.parse.Parser$19";
    private static final String IN_ORDER = "com.google.common.labs.parse.Parser$21";
    private static final String AFTER_DELIMITER = "com.google.common.labs.parse.Parser$16";
    private static final String RECURSIVE = "com.google.common.labs.parse.Parser$Rule";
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

    /**
     * Returns the places where something optional is followed by something that begins with the same word: "a sentence,
     * then optionally 'If …', then an instruction", where an instruction can begin with "If". When the optional part
     * fails after that word, the word is read again by what follows.
     *
     * <p>A sequence is {@code Parser$13}, with {@code val$left} and {@code val$right}; something optional is
     * {@code Parser$OrEmpty$1}, the zero-width form of an {@code OrEmpty}, whose {@code this$0} is what may be absent;
     * a repetition is {@code Parser$15}, whose {@code val$extra} is what is repeated after its first element.
     *
     * @param grammar the classes whose static fields hold the grammar
     */
    static List<Following> followings(List<Class<?>> grammar) throws ReflectiveOperationException {
        var owners = new IdentityHashMap<Object, String>();
        var pending = new ArrayDeque<Object>();
        for (var type : grammar) {
            for (var field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    var name = type.getSimpleName() + "." + field.getName();
                    value(field, type).ifPresent(constant -> add(constant, name, owners, pending));
                }
            }
        }
        var tails = new Tails();
        var followings = new ArrayList<Following>();
        while (!pending.isEmpty()) {
            var object = pending.remove();
            var owner = Objects.requireNonNull(owners.get(object));
            var type = object.getClass().getName();
            if (type.equals(SEQUENCE)) {
                var next = field(object, "val$right").orElseThrow();
                for (var optional : tails.of(field(object, "val$left").orElseThrow())) {
                    shared(optional, next).ifPresent(words -> followings.add(new Following(owner, words)));
                }
            } else if (type.equals(REPETITION)) {
                var repeated = field(object, "val$extra").orElseThrow();
                var before = new ArrayList<>(tails.of(enclosing(object).orElseThrow()));
                before.addAll(tails.of(repeated));
                for (var optional : before) {
                    shared(optional, repeated).ifPresent(words -> followings.add(new Following(owner, words)));
                }
            }
            for (var part : parts(object)) {
                add(part, owner, owners, pending);
            }
        }
        return followings;
    }

    /** Returns the first words that something optional and what follows it both begin with, if there are any. */
    private static Optional<Set<String>> shared(Object optional, Object next) throws ReflectiveOperationException {
        var words = firstWords(beginnings(optional));
        words.retainAll(firstWords(beginnings(present(next))));
        return words.isEmpty() ? Optional.empty() : Optional.of(words);
    }

    /** Returns what is read when something optional is there, or the parser itself if it is not optional. */
    private static Object present(Object parser) throws ReflectiveOperationException {
        if (!parser.getClass().getName().equals(OPTIONAL)) {
            return parser;
        }
        return field(field(parser, "this$1").orElseThrow(), "this$0").orElseThrow();
    }

    private static Set<String> firstWords(Set<String> texts) {
        var words = new TreeSet<String>();
        for (var text : texts) {
            int space = text.indexOf(' ');
            words.add(space < 0 ? text : text.substring(0, space));
        }
        return words;
    }

    private static Optional<Object> field(Object owner, String name) throws ReflectiveOperationException {
        for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
            for (var field : type.getDeclaredFields()) {
                if (field.getName().equals(name)) {
                    return value(field, owner);
                }
            }
        }
        throw new IllegalStateException("This version of dot-parse has no " + name + " in " + owner.getClass());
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
     * Finds what a parser can end with or without: the optional parts at its end, and what a repetition repeats. A
     * parser that a function creates while the text is read has an end that cannot be seen.
     */
    private static final class Tails {
        /** What is known so far of each parser: it only grows, until a whole visit adds nothing. */
        private final IdentityHashMap<Object, IdentityHashMap<Object, Boolean>> known = new IdentityHashMap<>();

        /** The parsers whose tails are complete. */
        private final IdentityHashMap<Object, Boolean> complete = new IdentityHashMap<>();

        private boolean grew;

        /**
         * Returns the tails of a parser. A recursive rule meets itself, and what it ends with is then not known yet:
         * the grammar under the parser is visited again until a visit finds nothing new.
         */
        Collection<Object> of(Object parser) throws ReflectiveOperationException {
            if (!complete.containsKey(parser)) {
                IdentityHashMap<Object, Boolean> visited;
                do {
                    grew = false;
                    visited = new IdentityHashMap<>();
                    visit(parser, visited);
                } while (grew);
                complete.putAll(visited);
            }
            return Objects.requireNonNull(known.get(parser)).keySet();
        }

        private Collection<Object> visit(Object parser, IdentityHashMap<Object, Boolean> visited)
                throws ReflectiveOperationException {
            var tails = known.computeIfAbsent(parser, _ -> new IdentityHashMap<>());
            if (complete.containsKey(parser) || visited.put(parser, true) != null) {
                return tails.keySet();
            }
            var found = new ArrayList<>(repeatedOrOptional(parser));
            for (var end : endings(parser)) {
                found.addAll(visit(end, visited));
            }
            for (var tail : found) {
                grew |= tails.put(tail, true) == null;
            }
            return tails.keySet();
        }

        /** Returns what a parser can read or not at its end: what is optional, or what a repetition repeats. */
        private static List<Object> repeatedOrOptional(Object parser) throws ReflectiveOperationException {
            var type = parser.getClass().getName();
            if (type.equals(OPTIONAL)) {
                return List.of(present(parser));
            }
            if (type.equals(REPETITION)) {
                return List.of(field(parser, "val$extra").orElseThrow());
            }
            return List.of();
        }

        /** Returns the parsers that a parser can end with: their tails are its tails. */
        private static List<Object> endings(Object parser) throws ReflectiveOperationException {
            var type = parser.getClass().getName();
            var endings = new ArrayList<Object>();
            if (type.equals(SEQUENCE)) {
                var right = field(parser, "val$right").orElseThrow();
                endings.add(right);
                if (right.getClass().getName().equals(OPTIONAL)) {
                    endings.add(field(parser, "val$left").orElseThrow());
                }
            } else if (type.equals(REPETITION)) {
                endings.add(field(parser, "val$extra").orElseThrow());
                endings.add(enclosing(parser).orElseThrow());
            } else if (type.equals(CHOICE)) {
                endings.addAll((List<?>) field(parser, "parsers").orElseThrow());
            } else if (type.equals(IN_ORDER)) {
                var followers = (Object[]) field(parser, "val$followers").orElseThrow();
                endings.add(followers[followers.length - 1]);
            } else {
                endings.addAll(wrapped(parser, type));
            }
            return endings;
        }

        /** Returns the parser that a parser of another kind reads last, if it can be seen. */
        private static List<Object> wrapped(Object parser, String type) throws ReflectiveOperationException {
            if (type.equals(OPTIONAL)) {
                return List.of(present(parser));
            }
            if (type.equals(AFTER_DELIMITER)) {
                return List.of(field(parser, "this$0").orElseThrow());
            }
            if (type.equals(RECURSIVE)) {
                var rule = (AtomicReference<?>) field(parser, "ref").orElseThrow();
                return Optional.<Object>ofNullable(rule.get()).stream().toList();
            }
            return type.equals(CREATED_LATER)
                    ? List.of()
                    : enclosing(parser).stream().toList();
        }
    }

    /**
     * Something optional, and what follows it, that begin with the same words.
     *
     * @param owner the constant that is the closest to the sequence
     * @param words the first words that both can begin with
     */
    record Following(String owner, Set<String> words) {}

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
