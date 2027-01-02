package be.imgn.mtg.gui;

import be.imgn.mtg.carddata.PrintSource;
import be.imgn.mtg.collection.PlayerCollections;
import be.imgn.mtg.collection.PlayerId;
import be.imgn.mtg.products.BoosterCatalog;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Shows the window of a player. It keeps nothing about a player: each window has a screen of its own. */
public final class Gui {
    private static final double WIDTH = 1040;
    private static final double HEIGHT = 820;
    private static final double MIN_WIDTH = 720;
    private static final double MIN_HEIGHT = 480;

    private final PlayerCollections collections;
    private final BoosterCatalog catalog;
    private final PrintSource prints;

    /**
     * Creates the entry point of the windows.
     *
     * @param collections what the players own
     * @param catalog the boosters that exist
     * @param prints where the prints come from
     */
    public Gui(PlayerCollections collections, BoosterCatalog catalog, PrintSource prints) {
        this.collections = collections;
        this.catalog = catalog;
        this.prints = prints;
    }

    /**
     * Shows the window of a player, and waits until it is closed. It can be called once in a program, as JavaFX starts
     * once.
     *
     * @param player the player
     * @throws IllegalStateException if no window can be shown, as on a computer without a screen
     * @throws InterruptedException if the thread is interrupted while the window is open
     */
    public void show(PlayerId player) throws InterruptedException {
        var screen = new CollectionScreen(collections, catalog, prints, player);
        var closed = new CountDownLatch(1);
        var shown = new AtomicBoolean();
        try {
            Platform.startup(() -> {
                try {
                    open(screen, closed::countDown);
                    shown.set(true);
                } finally {
                    if (!shown.get()) {
                        // JavaFX reports why on the standard error; nothing is left to wait for.
                        closed.countDown();
                        Platform.exit();
                    }
                }
            });
        } catch (UnsupportedOperationException e) {
            throw new IllegalStateException("No window can be shown here: " + e.getMessage(), e);
        }
        closed.await();
        if (!shown.get()) {
            throw new IllegalStateException("The window could not be shown.");
        }
    }

    /** Shows the window. It must be called on the thread of JavaFX. */
    private static void open(CollectionScreen screen, Runnable whenClosed) {
        var background = background();
        var window = new CollectionWindow(screen, background);
        var stage = new Stage();
        stage.setTitle("mtg: the collection of " + screen.player().name());
        stage.setScene(new Scene(window.root(), WIDTH, HEIGHT));
        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
        stage.setOnHidden(_ -> {
            background.shutdown();
            whenClosed.run();
        });
        stage.show();
        window.start();
    }

    /** Returns one thread for the actions of a window, which does not keep the program alive. */
    private static ExecutorService background() {
        return Executors.newSingleThreadExecutor(work -> {
            var thread = new Thread(work, "mtg-gui-collection");
            thread.setDaemon(true);
            return thread;
        });
    }
}
