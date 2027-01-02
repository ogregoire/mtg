package be.imgn.mtg.engine.testing;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.Extension;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.api.extension.TestExecutionExceptionHandler;
import org.junit.jupiter.api.extension.TestTemplateInvocationContext;
import org.junit.jupiter.api.extension.TestTemplateInvocationContextProvider;

/** Runs {@link CardTest}, and shows the game when it fails. */
public final class CardTestExtension implements TestTemplateInvocationContextProvider {
    /** Creates the extension. */
    public CardTestExtension() {}

    @Override
    public boolean supportsTestTemplate(ExtensionContext context) {
        return true;
    }

    @Override
    public Stream<TestTemplateInvocationContext> provideTestTemplateInvocationContexts(ExtensionContext context) {
        var test = context.getRequiredTestMethod().getAnnotation(CardTest.class);
        var rows = Stream.concat(
                        Arrays.stream(test.value()).map(List::of),
                        test.table()
                                .lines()
                                .filter(line -> !line.isBlank())
                                .map(line -> Arrays.stream(line.split("\\|"))
                                        .map(String::strip)
                                        .toList()))
                .toList();
        if (rows.isEmpty()) {
            throw new AssertionError("@CardTest names no card");
        }
        return rows.stream().filter(row -> TestRun.includes(row.getFirst())).map(Invocation::new);
    }

    /** Returns true, because a run can leave out all cards of a test. */
    @Override
    public boolean mayReturnZeroTestTemplateInvocationContexts(ExtensionContext context) {
        return true;
    }

    /** One card, with its values. */
    private record Invocation(List<String> row) implements TestTemplateInvocationContext {
        @Override
        public String getDisplayName(int index) {
            return row.getFirst();
        }

        @Override
        public List<Extension> getAdditionalExtensions() {
            return List.of(new Run(row, new Scenario()));
        }
    }

    /** One run of a test. */
    private record Run(List<String> row, Scenario scenario)
            implements ParameterResolver, TestExecutionExceptionHandler, AfterTestExecutionCallback, AfterEachCallback {
        @Override
        public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
            return parameter.getIndex() == 0 || parameter.getIndex() <= row.size();
        }

        @Override
        public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
            if (parameter.getIndex() == 0) {
                return scenario;
            }
            var text = row.get(parameter.getIndex() - 1);
            var type = parameter.getParameter().getType();
            return type == int.class ? (Object) Integer.parseInt(text) : text;
        }

        /** A test that passed must have flipped every coin for which it said how it lands. */
        @Override
        public void afterTestExecution(ExtensionContext context) {
            if (context.getExecutionException().isEmpty()) {
                scenario.checkCoins();
            }
        }

        @Override
        public void afterEach(ExtensionContext context) {
            TestRun.record(row.getFirst(), context);
        }

        @Override
        public void handleTestExecutionException(ExtensionContext context, Throwable failure) {
            throw new AssertionError("%s%n%n%s".formatted(failure.getMessage(), scenario.describe()), failure);
        }
    }
}
