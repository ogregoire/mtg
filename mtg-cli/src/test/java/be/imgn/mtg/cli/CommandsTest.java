package be.imgn.mtg.cli;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.inject.Injector;
import java.util.List;
import org.junit.jupiter.api.Test;

class CommandsTest {
    private final RecordingConsole console = new RecordingConsole();

    private int run(String... arguments) {
        try (var injector =
                Injector.builder().bind(Console.class, console.console()).build()) {
            return injector.getInstance(Commands.class).run(List.of(arguments));
        }
    }

    @Test
    void printsTheUsageOnStdoutWithoutArguments() {
        assertThat(run()).isEqualTo(Command.SUCCESS);
        assertThat(console.out()).startsWith("Usage: ./mtg <command>").contains("  build ");
        assertThat(console.err()).isEmpty();
    }

    @Test
    void suggestsTheNearestCommandOnStderr() {
        assertThat(run("biuld")).isEqualTo(Command.USAGE);
        assertThat(console.out()).isEmpty();
        assertThat(console.err()).contains("Did you mean \"build\"?");
    }

    @Test
    void theWindowTakesOnlyAPlayer() {
        assertThat(run()).isEqualTo(Command.SUCCESS);
        assertThat(console.out()).contains("  gui ");

        assertThat(run("gui", "now")).isEqualTo(Command.USAGE);
        assertThat(run("gui", "--player")).isEqualTo(Command.USAGE);
        assertThat(console.err()).contains("Usage: ./mtg gui [--player <name>]");
    }
}
