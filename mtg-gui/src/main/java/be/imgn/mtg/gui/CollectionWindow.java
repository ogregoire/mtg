package be.imgn.mtg.gui;

import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.collection.OpenedBooster;
import be.imgn.mtg.collection.UnopenedBooster;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Shows a {@link CollectionScreen} with JavaFX, and decides nothing: a button calls an action of the screen in the
 * background, and the state that the action returns is shown as it is.
 *
 * <p>The parts that a test or a tool looks for have an identifier: {@code acquire}, {@code products}, {@code boosters},
 * {@code pack}, {@code inventory}, {@code total} and {@code problem}; the button that opens a booster has the style
 * class {@code open-booster}.
 */
final class CollectionWindow {
    private static final double SPACING = 8;
    private static final double BOOSTERS_WIDTH = 280;
    private static final double NARROW = 70;
    private static final double MEDIUM = 100;
    private static final double WIDE = 300;
    private static final double ROW_HEIGHT = 24;
    private static final double HEADER_HEIGHT = 12;
    private static final int PACK_ROWS = 15;
    private static final String TITLE = "title";

    private final CollectionScreen screen;
    private final Executor background;
    private final BorderPane root = new BorderPane();
    private final ChoiceBox<Product> products = new ChoiceBox<>();
    private final Button acquire = new Button("Get a booster");
    private final Label problem = new Label();
    private final Label boostersTitle = new Label();
    private final VBox boosters = new VBox(SPACING / 2);
    private final Label packTitle = new Label();
    private final TableView<PrintData> pack = new TableView<>();
    private final TableView<InventoryLine> inventory = new TableView<>();
    private final Label total = new Label();

    /**
     * Creates the content of the window. It must be called on the thread of JavaFX.
     *
     * @param screen what the window shows and does
     * @param background where the actions of the screen run, one at a time, so that the window never waits for the
     *     storage
     */
    CollectionWindow(CollectionScreen screen, Executor background) {
        this.screen = screen;
        this.background = background;
        root.getStylesheets()
                .add(CollectionWindow.class.getResource("collection.css").toExternalForm());
        root.setPadding(new Insets(SPACING * 2));
        root.setTop(top());
        root.setLeft(left());
        root.setCenter(center());
        show(screen.state());
    }

    /** Returns the content, for a scene. */
    Parent root() {
        return root;
    }

    /** Reads the collection of the player for the first time. */
    void start() {
        run(screen::refresh);
    }

    private Node top() {
        products.setId("products");
        products.setConverter(new StringConverter<>() {
            @Override
            public String toString(Product product) {
                return product == null ? "" : product.name();
            }

            @Override
            public Product fromString(String name) {
                throw new UnsupportedOperationException("A booster is chosen, not typed");
            }
        });
        acquire.setId("acquire");
        acquire.setDefaultButton(true);
        acquire.setOnAction(_ -> {
            var product = products.getValue();
            if (product != null) {
                run(() -> screen.acquire(product.code()));
            }
        });
        var player = new Label("Player: " + screen.player().name());
        var space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        var actions = new HBox(SPACING, acquire, products, space, player);
        actions.setAlignment(Pos.CENTER_LEFT);
        problem.setId("problem");
        problem.setWrapText(true);
        problem.setMaxWidth(Double.MAX_VALUE);
        var top = new VBox(SPACING, actions, problem);
        top.setPadding(new Insets(0, 0, SPACING, 0));
        return top;
    }

    private Node left() {
        boostersTitle.getStyleClass().add(TITLE);
        boosters.setId("boosters");
        boosters.setPadding(new Insets(SPACING / 2));
        var scroll = new ScrollPane(boosters);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        var left = new VBox(SPACING, boostersTitle, scroll);
        left.setPrefWidth(BOOSTERS_WIDTH);
        left.setMinWidth(BOOSTERS_WIDTH);
        left.setPadding(new Insets(0, SPACING * 2, 0, 0));
        return left;
    }

    private Node center() {
        packTitle.getStyleClass().add(TITLE);
        pack.setId("pack");
        pack.setPlaceholder(new Label("Open a booster to see its cards."));
        pack.getColumns().add(column("Number", NARROW, PrintData::collectorNumber));
        pack.getColumns().add(column("Name", WIDE, PrintData::name));
        pack.getColumns().add(column("Rarity", MEDIUM, print -> print.rarity().code()));
        pack.getColumns().add(column("Finish", MEDIUM, CollectionWindow::finish));
        pack.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        pack.setRowFactory(_ -> new FoilRow<>(print -> print));
        // The fifteen cards of a pack are seen without scrolling: the inventory takes the rest of the height.
        pack.setFixedCellSize(ROW_HEIGHT);
        pack.setPrefHeight(ROW_HEIGHT * (PACK_ROWS + 1) + HEADER_HEIGHT);
        pack.setMinHeight(Region.USE_PREF_SIZE);

        var inventoryTitle = new Label("Inventory");
        inventoryTitle.getStyleClass().add(TITLE);
        total.setId("total");
        var space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        var inventoryHeader = new HBox(SPACING, inventoryTitle, space, total);
        inventoryHeader.setAlignment(Pos.BASELINE_LEFT);
        inventoryHeader.setPadding(new Insets(SPACING, 0, 0, 0));
        inventory.setId("inventory");
        inventory.setPlaceholder(new Label("The inventory is empty."));
        inventory.getColumns().add(column("Count", NARROW, InventoryLine::copies));
        inventory
                .getColumns()
                .add(column("Set", NARROW, line -> line.print().set().toUpperCase(Locale.ROOT)));
        inventory.getColumns().add(column("Number", NARROW, line -> line.print().collectorNumber()));
        inventory.getColumns().add(column("Name", WIDE, line -> line.print().name()));
        inventory
                .getColumns()
                .add(column("Rarity", MEDIUM, line -> line.print().rarity().code()));
        inventory.getColumns().add(column("Finish", MEDIUM, line -> finish(line.print())));
        inventory.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        inventory.setRowFactory(_ -> new FoilRow<>(InventoryLine::print));
        inventory.setMinHeight(0);
        VBox.setVgrow(inventory, Priority.ALWAYS);
        return new VBox(SPACING, packTitle, pack, inventoryHeader, inventory);
    }

    /** Returns a column that keeps the order of the lines, which the screen decides. */
    private static <R, V> TableColumn<R, V> column(String title, double width, Function<R, V> value) {
        var column = new TableColumn<R, V>(title);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        column.setSortable(false);
        column.setReorderable(false);
        return column;
    }

    /** Returns the finish of a print, with a mark that is seen at once for a foil. */
    private static String finish(PrintData print) {
        return print.finish() == Finish.NONFOIL
                ? ""
                : "\u2605 " + print.finish().code();
    }

    /** Runs an action of the screen in the background, then shows its result. */
    private void run(Supplier<ScreenState> action) {
        acquire.setDisable(true);
        boosters.setDisable(true);
        background.execute(() -> {
            var state = action.get();
            Platform.runLater(() -> show(state));
        });
    }

    private void show(ScreenState state) {
        var chosen = Optional.ofNullable(products.getValue())
                .filter(state.products()::contains)
                .or(() -> state.products().stream().findFirst());
        products.setItems(FXCollections.observableArrayList(state.products()));
        chosen.ifPresent(products::setValue);
        // With one kind of booster, there is nothing to choose.
        products.setVisible(state.products().size() > 1);
        products.setManaged(state.products().size() > 1);
        acquire.setDisable(state.products().isEmpty());
        boosters.setDisable(false);

        problem.setText(state.problem().orElse(""));
        problem.setVisible(state.problem().isPresent());
        problem.setManaged(state.problem().isPresent());

        boostersTitle.setText(
                "Unopened boosters (%d)".formatted(state.unopened().size()));
        boosters.getChildren()
                .setAll(state.unopened().stream()
                        .map(booster -> line(state, booster))
                        .toList());
        if (state.unopened().isEmpty()) {
            boosters.getChildren().add(new Label("No booster to open."));
        }

        packTitle.setText(state.opened()
                .map(opened -> "Booster %d: %s, %d cards"
                        .formatted(
                                opened.booster().id(),
                                name(state, opened.booster()),
                                opened.cards().size()))
                .orElse("Last opened booster"));
        pack.setItems(FXCollections.observableArrayList(
                state.opened().map(OpenedBooster::cards).orElseGet(List::of)));
        inventory.setItems(FXCollections.observableArrayList(state.inventory()));
        total.setText(state.total());
    }

    private Node line(ScreenState state, UnopenedBooster booster) {
        var name = new Label("%d  %s".formatted(booster.id(), name(state, booster)));
        var space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        var open = new Button("Open");
        open.getStyleClass().add("open-booster");
        open.setOnAction(_ -> run(() -> screen.open(booster.id())));
        var line = new HBox(SPACING, name, space, open);
        line.setAlignment(Pos.CENTER_LEFT);
        return line;
    }

    /** Returns the name of the kind of a booster, or its code when the card database cannot say. */
    private static String name(ScreenState state, UnopenedBooster booster) {
        return state.products().stream()
                .filter(product -> product.code().equals(booster.product()))
                .map(Product::name)
                .findFirst()
                .orElse(booster.product().toUpperCase(Locale.ROOT));
    }

    /** A line of a table that stands out when its print is a foil. */
    private static final class FoilRow<R> extends TableRow<R> {
        private final Function<R, PrintData> print;

        private FoilRow(Function<R, PrintData> print) {
            this.print = print;
        }

        @Override
        protected void updateItem(R item, boolean empty) {
            super.updateItem(item, empty);
            getStyleClass().remove("foil");
            if (!empty && item != null && print.apply(item).finish() != Finish.NONFOIL) {
                getStyleClass().add("foil");
            }
        }
    }
}
