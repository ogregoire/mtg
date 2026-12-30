package be.imgn.mtg.oracle;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.card.Named;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Inspects every type of the model. What is not on the list of allowed types is forbidden. */
class ModelTypesTest {
    private static final Path CLASSES = Path.of("target/classes");
    private static final Set<Class<?>> NUMBERS_AND_BOOLEANS = Set.of(int.class, boolean.class);
    private static final Set<Class<?>> COLLECTIONS = Set.of(List.class, Set.class);

    @Test
    void containsOnlyRecordsEnumsAndSealedInterfaces() throws Exception {
        assertThat(modelTypes())
                .allSatisfy(
                        type -> assertThat(type.isRecord() || type.isEnum() || (type.isInterface() && type.isSealed()))
                                .as("%s is a record, an enum or a sealed interface", type.getName())
                                .isTrue());
    }

    @Test
    void holdsOnlyAllowedTypes() throws Exception {
        var forbidden = new ArrayList<String>();
        for (var type : modelTypes()) {
            for (var component : components(type)) {
                if (!isAllowed(component.getGenericType()) && !isTheName(component)) {
                    forbidden.add(type.getName() + "." + component.getName() + ": " + component.getGenericType());
                }
            }
            for (var field : stateOutsideComponents(type)) {
                forbidden.add(type.getName() + "." + field.getName());
            }
        }

        assertThat(forbidden).isEmpty();
    }

    @Test
    void hasNoNullableComponent() throws Exception {
        for (var type : modelTypes()) {
            for (var component : components(type)) {
                assertThat(component.getAnnotatedType().getAnnotations())
                        .as("%s.%s", type.getName(), component.getName())
                        .isEmpty();
            }
        }
    }

    @Test
    void rejectsNullWhenARecordIsBuilt() throws Exception {
        for (var type : modelTypes()) {
            var components = components(type);
            for (var component : components) {
                if (!component.getType().isPrimitive()) {
                    var constructor = type.getDeclaredConstructor(Arrays.stream(components)
                            .map(RecordComponent::getType)
                            .toArray(Class[]::new));
                    var arguments = new Object[components.length];
                    for (var i = 0; i < components.length; i++) {
                        arguments[i] = sample(components[i].getType());
                    }
                    assertThat(rejects(constructor, arguments))
                            .as("%s rejects null", type.getName())
                            .isTrue();
                }
            }
        }
    }

    private static boolean rejects(Constructor<?> constructor, Object[] arguments) throws ReflectiveOperationException {
        try {
            constructor.newInstance(arguments);
            return false;
        } catch (InvocationTargetException e) {
            return e.getCause() instanceof NullPointerException;
        }
    }

    /** Returns 1 for a number, false for a boolean, and null for everything else. */
    @SuppressWarnings("NullAway")
    private static Object sample(Class<?> type) {
        if (type == int.class) {
            return 1;
        }
        return type == boolean.class ? Boolean.FALSE : null;
    }

    private static boolean isTheName(RecordComponent component) {
        return component.getDeclaringRecord() == Named.class && component.getType() == String.class;
    }

    private static boolean isAllowed(Type type) throws IOException, ClassNotFoundException {
        if (type instanceof ParameterizedType generic) {
            return generic.getRawType() instanceof Class<?> raw
                    && COLLECTIONS.contains(raw)
                    && isAllowed(generic.getActualTypeArguments()[0]);
        }
        return type instanceof Class<?> plain
                && (NUMBERS_AND_BOOLEANS.contains(plain) || modelTypes().contains(plain));
    }

    private static RecordComponent[] components(Class<?> type) {
        return type.isRecord() ? type.getRecordComponents() : new RecordComponent[0];
    }

    /** Returns the fields that hold anything besides the components, the constants and their own values. */
    private static List<Field> stateOutsideComponents(Class<?> type) throws IOException, ClassNotFoundException {
        var fields = new ArrayList<Field>();
        for (var field : type.getDeclaredFields()) {
            var constant =
                    Modifier.isStatic(field.getModifiers()) && modelTypes().contains(field.getType());
            var component = type.isRecord() && !Modifier.isStatic(field.getModifiers());
            // Such as the colors of a mana symbol.
            var valueOfConstant = type.isEnum()
                    && !Modifier.isStatic(field.getModifiers())
                    && Modifier.isFinal(field.getModifiers())
                    && isAllowed(field.getGenericType());
            if (!field.isSynthetic() && !constant && !component && !valueOfConstant) {
                fields.add(field);
            }
        }
        return fields;
    }

    private static List<Class<?>> modelTypes() throws IOException, ClassNotFoundException {
        var types = new ArrayList<Class<?>>();
        try (var files = Files.walk(CLASSES)) {
            for (var file : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                var name = CLASSES.relativize(file)
                        .toString()
                        .replace(file.getFileSystem().getSeparator(), ".")
                        .replaceFirst("\\.class$", "");
                var type = name.endsWith("-info") ? CardDefinition.class : Class.forName(name);
                if (!type.isSynthetic() && !type.isAnonymousClass()) {
                    types.add(type);
                }
            }
        }
        return types.stream().distinct().toList();
    }
}
