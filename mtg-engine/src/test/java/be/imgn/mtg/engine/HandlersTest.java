package be.imgn.mtg.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.inject.Injector;
import be.imgn.inject.IntoMap;
import be.imgn.inject.TypeLiteral;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.layer.ModificationHandler;
import be.imgn.mtg.engine.play.CostHandler;
import be.imgn.mtg.engine.play.EffectHandler;
import be.imgn.mtg.engine.play.ReplacementHandler;
import be.imgn.mtg.engine.query.AmountHandler;
import be.imgn.mtg.engine.query.ConditionHandler;
import be.imgn.mtg.engine.query.FilterHandler;
import be.imgn.mtg.engine.query.PatternHandler;
import be.imgn.mtg.engine.query.SelectionHandler;
import be.imgn.mtg.engine.support.Handlers;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class HandlersTest {
    private static final Path CLASSES = Path.of("target/classes");

    static Stream<Arguments> families() {
        var injector = Injector.create();
        return Stream.of(
                Arguments.of(
                        ObjectFilter.class, injector.getInstance(new TypeLiteral<Map<String, FilterHandler>>() {})),
                Arguments.of(
                        Selection.class, injector.getInstance(new TypeLiteral<Map<String, SelectionHandler>>() {})),
                Arguments.of(Amount.class, injector.getInstance(new TypeLiteral<Map<String, AmountHandler>>() {})),
                Arguments.of(
                        Condition.class, injector.getInstance(new TypeLiteral<Map<String, ConditionHandler>>() {})),
                Arguments.of(
                        EventPattern.class, injector.getInstance(new TypeLiteral<Map<String, PatternHandler>>() {})),
                Arguments.of(Effect.class, injector.getInstance(new TypeLiteral<Map<String, EffectHandler>>() {})),
                Arguments.of(
                        Replacement.class, injector.getInstance(new TypeLiteral<Map<String, ReplacementHandler>>() {})),
                Arguments.of(CostComponent.class, injector.getInstance(new TypeLiteral<Map<String, CostHandler>>() {})),
                Arguments.of(
                        Modification.class,
                        injector.getInstance(new TypeLiteral<Map<String, ModificationHandler>>() {})));
    }

    @ParameterizedTest
    @MethodSource("families")
    void everyElementHasAHandler(Class<?> family, Map<String, ?> handlers) {
        assertThat(handlers.keySet()).isEqualTo(leaves(family).collect(Collectors.toSet()));
    }

    @Test
    void everyHandlerCitesARule() throws Exception {
        var withoutRule = new ArrayList<String>();
        for (var method : methods()) {
            if (method.isAnnotationPresent(IntoMap.class) && !method.isAnnotationPresent(Rule.class)) {
                withoutRule.add(method.toString());
            }
        }

        assertThat(withoutRule).isEmpty();
        assertThat(methods()).anyMatch(method -> method.isAnnotationPresent(IntoMap.class));
    }

    @Test
    void aMissingHandlerNamesTheElement() {
        var handlers = new Handlers<>(Map.<String, String>of());

        assertThatThrownBy(() -> handlers.of(new Amount.X()))
                .isInstanceOf(UnsupportedElementException.class)
                .hasMessageContaining(Amount.X.class.getName());
    }

    private static Stream<String> leaves(Class<?> type) {
        return type.isSealed()
                ? Stream.of(type.getPermittedSubclasses())
                        .flatMap(HandlersTest::leaves)
                        .distinct()
                : Stream.of(type.getSimpleName());
    }

    private static List<Method> methods() throws Exception {
        var methods = new ArrayList<Method>();
        try (var files = Files.walk(CLASSES)) {
            for (var file : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                var name = CLASSES.relativize(file)
                        .toString()
                        .replace(file.getFileSystem().getSeparator(), ".")
                        .replaceFirst("\\.class$", "");
                if (!Set.of("module-info").contains(name)) {
                    methods.addAll(List.of(Class.forName(name).getDeclaredMethods()));
                }
            }
        }
        return methods;
    }
}
