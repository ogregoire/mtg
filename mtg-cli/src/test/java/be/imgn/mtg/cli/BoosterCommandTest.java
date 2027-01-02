package be.imgn.mtg.cli;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.inject.Injector;
import be.imgn.mtg.carddata.PrintSource;
import be.imgn.mtg.fixtures.Fixtures;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code ./mtg booster} and {@code ./mtg inventory}, with the prints of the fixtures and a collection of their own. */
class BoosterCommandTest {
    @TempDir
    Path directory;

    private RecordingConsole console = new RecordingConsole();

    private int run(String... arguments) {
        console = new RecordingConsole();
        try (var injector = Injector.builder()
                .bind(Console.class, console.console())
                .bind(Workspace.class, Workspace.of(directory))
                .bind(PrintSource.class, Fixtures.printSource("8ed"))
                .bind(RandomGenerator.class, new Random(8))
                .build()) {
            return injector.getInstance(Commands.class).run(List.of(arguments));
        }
    }

    @Test
    void aBoosterIsAcquiredThenOpenedIntoTheInventory() {
        assertThat(run("booster", "acquire", "8ED")).isEqualTo(Command.SUCCESS);
        assertThat(console.out()).isEqualTo("Acquired booster 1: Eighth Edition booster.%n".formatted());
        assertThat(directory.resolve(".mtg/collection/collection.db")).exists();

        assertThat(run("booster", "list")).isEqualTo(Command.SUCCESS);
        assertThat(console.out()).isEqualTo("1  8ed  box 1, booster 1%n1 unopened boosters.%n".formatted());
        assertThat(run("inventory")).isEqualTo(Command.SUCCESS);
        assertThat(console.out()).endsWith("0 cards, 0 different prints.%n".formatted());

        assertThat(run("booster", "open")).isEqualTo(Command.SUCCESS);
        var opened = console.out().lines().toList();
        assertThat(opened).hasSize(17).startsWith("Opened booster 1: 8ed.", PrintTable.HEADER);
        assertThat(opened.subList(2, 12)).allMatch(line -> line.contains(" common "));
        assertThat(opened.subList(12, 17))
                .anyMatch(line -> line.contains(" rare "))
                .anyMatch(line -> line.matches(".* common .* (Plains|Island|Swamp|Mountain|Forest)"));

        assertThat(run("booster", "list")).isEqualTo(Command.SUCCESS);
        assertThat(console.out()).isEqualTo("0 unopened boosters.%n".formatted());
        assertThat(run("inventory")).isEqualTo(Command.SUCCESS);
        var inventory = console.out().lines().toList();
        assertThat(inventory).hasSize(17).startsWith("Copies  " + PrintTable.HEADER);
        assertThat(inventory.subList(1, 16))
                .allMatch(line -> line.startsWith("     1  8ed  "))
                .containsExactlyInAnyOrderElementsOf(opened.subList(2, 17).stream()
                        .map(line -> "     1  " + line)
                        .toList());
        assertThat(inventory.getLast()).isEqualTo("15 cards, 15 different prints.");
    }

    @Test
    void everyPlayerHasBoostersAndAnInventory() {
        run("booster", "acquire", "8ed", "--player", "Anna");
        run("booster", "acquire", "--player", "Ben", "8ed");

        assertThat(run("booster", "open", "2", "--player", "Anna")).isEqualTo(Command.FAILURE);
        assertThat(console.err()).contains("Anna has no unopened booster with the number 2");
        assertThat(run("booster", "open", "2", "--player", "Ben")).isEqualTo(Command.SUCCESS);

        run("inventory", "--player", "Anna");
        assertThat(console.out()).endsWith("0 cards, 0 different prints.%n".formatted());
        run("inventory", "--player", "Ben");
        assertThat(console.out()).endsWith("15 cards, 15 different prints.%n".formatted());
        run("booster", "list", "--player", "Anna");
        assertThat(console.out()).isEqualTo("1  8ed  box 1, booster 1%n1 unopened boosters.%n".formatted());
    }

    @Test
    void allPlayersTakeTheirBoostersFromOneBox() {
        assertThat(run("booster", "box", "8ED")).isEqualTo(Command.SUCCESS);
        assertThat(console.out())
                .isEqualTo(
                        "No box of Eighth Edition booster is open: the next booster starts a box of 36.%n".formatted());

        run("booster", "acquire", "8ed", "--player", "Anna");
        run("booster", "acquire", "8ed", "--player", "Ben");
        run("booster", "open", "--player", "Ben");

        assertThat(run("booster", "box", "8ed")).isEqualTo(Command.SUCCESS);
        assertThat(console.out()).isEqualTo("Box 1 of Eighth Edition booster: 34 of 36 boosters left.%n".formatted());
        run("booster", "list", "--player", "Anna");
        assertThat(console.out()).startsWith("1  8ed  box 1, booster 1");

        assertThat(run("booster", "box")).isEqualTo(Command.USAGE);
        assertThat(console.err()).contains("Usage: ./mtg booster box <booster>");
        assertThat(run("booster", "box", "8de")).isEqualTo(Command.USAGE);
        assertThat(console.err()).contains("Did you mean \"8ed\"?");
    }

    @Test
    void saysWhatIsWrong() {
        assertThat(run("booster", "open")).isEqualTo(Command.FAILURE);
        assertThat(console.err()).contains("player has no unopened booster", "./mtg booster acquire");

        assertThat(run("booster", "acquire", "8de")).isEqualTo(Command.USAGE);
        assertThat(console.err()).contains("Did you mean \"8ed\"?");

        assertThat(run("booster", "acquire")).isEqualTo(Command.USAGE);
        assertThat(console.err()).contains("Usage: ./mtg booster acquire <booster> [--player <name>]");
        assertThat(run("booster", "open", "first")).isEqualTo(Command.USAGE);
        assertThat(run("inventory", "--player")).isEqualTo(Command.USAGE);
        assertThat(run("inventory", "all")).isEqualTo(Command.USAGE);

        assertThat(run("booster")).isEqualTo(Command.SUCCESS);
        assertThat(console.out()).contains("acquire <booster>", "open [<number>]", "list ", "box <booster>");
    }
}
