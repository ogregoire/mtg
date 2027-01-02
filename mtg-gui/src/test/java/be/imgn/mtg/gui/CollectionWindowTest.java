package be.imgn.mtg.gui;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintId;
import be.imgn.mtg.carddata.PrintSource;
import be.imgn.mtg.collection.CollectionStore;
import be.imgn.mtg.collection.PlayerCollections;
import be.imgn.mtg.collection.PlayerId;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.products.BoosterCatalog;
import be.imgn.mtg.products.BoosterOpener;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The window itself, with real controls of JavaFX and no screen: JavaFX draws in memory, so that the test runs
 * everywhere. It leaves a picture of the window after a booster was opened in {@code target/gui}. With the environment
 * variable {@code MTG_GUI_DISPLAY=true}, it uses the screen of the computer instead.
 */
class CollectionWindowTest {
    private static final PlayerId ANNA = new PlayerId("Anna");
    private static final long TIMEOUT_SECONDS = 30;
    private static final int MOST_BOOSTERS = 100;

    private static final PrintSource PRINTS = Fixtures.printSource("8ed");

    private Path directory = Path.of("");

    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        if (!"true".equals(System.getenv("MTG_GUI_DISPLAY"))) {
            System.setProperty("glass.platform", "Headless");
            System.setProperty("prism.order", "sw");
        }
        var started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        Platform.setImplicitExit(false);
        assertThat(started.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
    }

    @BeforeEach
    void setUp(@TempDir Path temporary) {
        directory = temporary;
    }

    private CollectionScreen screen(PrintSource prints) {
        var catalog = new BoosterCatalog(prints);
        var store = new CollectionStore(directory.resolve("collection.db"), directory.resolve("tmp"));
        return new CollectionScreen(
                new PlayerCollections(store, catalog, new BoosterOpener(), new Random(8)), catalog, prints, ANNA);
    }

    /** Shows a window whose actions run at once, and returns its content when it has read the collection. */
    private static Parent show(CollectionScreen screen) {
        return onJavaFx(() -> {
            var window = new CollectionWindow(screen, Runnable::run);
            var stage = new Stage();
            stage.setScene(new Scene(window.root(), 1040, 820));
            stage.show();
            window.start();
            return window.root();
        });
    }

    /** Does something on the thread of JavaFX, after everything that was waiting there. */
    private static <T> T onJavaFx(Supplier<T> work) {
        var result = CompletableFuture.supplyAsync(work, Platform::runLater);
        try {
            return result.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Clicks a button, and waits until the window shows the result. */
    private static void click(Button button) {
        onJavaFx(() -> {
            button.fire();
            return button;
        });
        // The result is shown by a later task of the same thread: this one comes after it.
        onJavaFx(() -> button);
    }

    private static <T> T find(Parent root, String id, Class<T> type) {
        return onJavaFx(() -> type.cast(root.lookup("#" + id)));
    }

    /** Finds a table, whose lines are of the type that the test expects. */
    @SuppressWarnings("unchecked")
    private static <T> TableView<T> table(Parent root, String id) {
        return (TableView<T>) find(root, id, TableView.class);
    }

    private static List<Button> openButtons(Parent root) {
        return onJavaFx(() ->
                root.lookupAll(".open-booster").stream().map(Button.class::cast).toList());
    }

    private static List<String> labels(Parent part) {
        return onJavaFx(() -> part.lookupAll(".label").stream()
                .map(label -> ((Label) label).getText())
                .toList());
    }

    @Test
    void aBoosterIsAcquiredWithTheButtonThenOpenedIntoTheInventory() throws IOException {
        var root = show(screen(PRINTS));
        var acquire = find(root, "acquire", Button.class);
        var boosters = find(root, "boosters", VBox.class);
        TableView<PrintData> pack = table(root, "pack");
        TableView<InventoryLine> inventory = table(root, "inventory");
        var total = find(root, "total", Label.class);

        assertThat(acquire.getText()).isEqualTo("Get a booster");
        assertThat(acquire.isDisabled()).isFalse();
        assertThat(find(root, "products", Parent.class).isVisible()).isFalse();
        assertThat(find(root, "problem", Label.class).isVisible()).isFalse();
        assertThat(labels(boosters)).containsExactly("No booster to open.");
        assertThat(pack.getItems()).isEmpty();
        assertThat(total.getText()).isEqualTo("0 cards, 0 different prints");

        click(acquire);
        click(acquire);

        assertThat(openButtons(root))
                .hasSize(2)
                .allMatch(button -> button.getText().equals("Open"));
        assertThat(labels(boosters)).contains("1  Eighth Edition booster", "2  Eighth Edition booster");
        assertThat(inventory.getItems()).isEmpty();

        click(openButtons(root).getFirst());

        assertThat(openButtons(root)).hasSize(1);
        assertThat(labels(boosters)).contains("2  Eighth Edition booster").doesNotContain("1  Eighth Edition booster");
        assertThat(pack.getItems()).hasSize(15);
        assertThat(inventory.getItems()).hasSize(15);
        assertThat(total.getText()).isEqualTo("15 cards, 15 different prints");

        // Three packs of fourteen hold a foil: more boosters are opened until one does.
        var opened = 1;
        while (pack.getItems().stream().noneMatch(print -> print.finish() == Finish.FOIL)) {
            assertThat(opened).isLessThan(MOST_BOOSTERS);
            click(acquire);
            click(openButtons(root).getFirst());
            opened++;
        }
        assertThat(pack.getItems()).hasSize(15);
        assertThat(total.getText()).startsWith(15 * opened + " cards, ");
        var foils = pack.getItems().stream()
                .filter(print -> print.finish() == Finish.FOIL)
                .toList();
        assertThat(foils).hasSize(1);
        // The line of the foil has a style of its own and a mark.
        var foilLines = onJavaFx(() -> {
            root.applyCss();
            root.layout();
            return pack.lookupAll(".table-row-cell.foil").stream()
                    .map(row -> ((TableRow<?>) row).getIndex())
                    .toList();
        });
        assertThat(foilLines).containsExactly(pack.getItems().indexOf(foils.getFirst()));
        assertThat(onJavaFx(() -> pack.lookupAll(".table-cell").stream()
                        .map(cell -> ((TableCell<?, ?>) cell).getText())
                        .toList()))
                .contains(
                        "\u2605 foil", foils.getFirst().name(), foils.getFirst().collectorNumber(), "common");

        var picture = Path.of("target", "gui", "after-open.png");
        Png.write(onJavaFx(() -> root.getScene().snapshot(null)), picture);
        assertThat(picture).isNotEmptyFile();
    }

    @Test
    void withoutACardDatabaseTheWindowSaysWhatToDoAndOffersNoBooster() {
        var root = show(screen(new PrintSource() {
            @Override
            public List<PrintData> prints(String set) {
                throw new UncheckedIOException(new NoSuchFileException("cards.db"));
            }

            @Override
            public Optional<PrintData> print(PrintId id) {
                throw new UncheckedIOException(new NoSuchFileException("cards.db"));
            }
        }));
        var problem = find(root, "problem", Label.class);

        assertThat(problem.isVisible()).isTrue();
        assertThat(problem.getText()).contains("There is no card database yet. Run ./mtg db sync first");
        assertThat(find(root, "acquire", Button.class).isDisabled()).isTrue();
    }
}
