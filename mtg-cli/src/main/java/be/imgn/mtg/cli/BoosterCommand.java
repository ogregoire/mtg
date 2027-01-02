package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import be.imgn.mtg.collection.PlayerCollections;
import be.imgn.mtg.collection.UnopenedBooster;
import be.imgn.mtg.products.BoosterCatalog;
import java.util.List;

/** {@code ./mtg booster}. */
@IntoMap(value = Command.class, key = "booster")
public final class BoosterCommand implements Command {
    private static final String ACQUIRE = "acquire <booster> " + Players.OPTION;
    private static final String OPEN = "open [<number>] " + Players.OPTION;
    private static final String LIST = "list " + Players.OPTION;
    private static final String BOX = "box <booster>";

    private final Console console;
    private final PlayerCollections collections;
    private final BoosterCatalog catalog;
    private final Players players;

    /**
     * Creates the command.
     *
     * @param console where to print
     * @param collections what the players own
     * @param catalog the boosters that exist
     * @param players what the commands about collections share
     */
    @Inject
    public BoosterCommand(Console console, PlayerCollections collections, BoosterCatalog catalog, Players players) {
        this.console = console;
        this.collections = collections;
        this.catalog = catalog;
        this.players = players;
    }

    @Override
    public String summary() {
        return "Gives boosters to a player, and opens them into the inventory";
    }

    @Override
    public int run(List<String> arguments) {
        return new Subcommands(
                        "booster",
                        new Subcommands.Subcommand(
                                ACQUIRE,
                                "Gives the player the next booster of the shared box of 8ED, which stays unopened",
                                this::acquire),
                        new Subcommands.Subcommand(
                                OPEN,
                                "Opens a booster of the player, the oldest by default, and stores its cards",
                                this::open),
                        new Subcommands.Subcommand(LIST, "Lists the unopened boosters of the player", this::list),
                        new Subcommands.Subcommand(
                                BOX,
                                "Shows the box that all players take the boosters from, and how many are left",
                                this::box))
                .run(console, arguments);
    }

    private int acquire(List<String> arguments) {
        var selection = Players.select(arguments, "Usage: ./mtg booster " + ACQUIRE);
        if (selection.arguments().size() != 1) {
            throw CommandException.usage("Usage: ./mtg booster " + ACQUIRE);
        }
        var code = selection.arguments().getFirst();
        var product = players.run(() -> catalog.find(code))
                .orElseThrow(() -> Suggestions.unknown("booster", code, catalog.codes()));
        var booster = players.run(() -> collections.acquire(selection.player(), product.code()));
        console.out().printf("Acquired booster %d: %s.%n", booster.id(), product.name());
        return SUCCESS;
    }

    private int open(List<String> arguments) {
        var usage = "Usage: ./mtg booster " + OPEN;
        var selection = Players.select(arguments, usage);
        if (selection.arguments().size() > 1) {
            throw CommandException.usage(usage);
        }
        var player = selection.player();
        var number = selection.arguments().isEmpty()
                ? players.run(() -> collections.unopened(player)).stream()
                        .findFirst()
                        .map(UnopenedBooster::id)
                        .orElseThrow(() -> CommandException.failure(
                                "%s has no unopened booster. Acquire one with".formatted(player.name())
                                        + " ./mtg booster acquire <booster>."))
                : number(selection.arguments().getFirst(), usage);
        var opened = players.run(() -> collections.open(player, number));
        console.out()
                .printf("Opened booster %d: %s.%n", number, opened.booster().product());
        console.out().println(PrintTable.HEADER);
        opened.cards().forEach(card -> console.out().println(PrintTable.line(card)));
        return SUCCESS;
    }

    private static long number(String text, String usage) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw CommandException.usage(usage);
        }
    }

    private int list(List<String> arguments) {
        var selection = Players.select(arguments, "Usage: ./mtg booster " + LIST);
        if (!selection.arguments().isEmpty()) {
            throw CommandException.usage("Usage: ./mtg booster " + LIST);
        }
        var boosters = players.run(() -> collections.unopened(selection.player()));
        boosters.forEach(booster -> console.out()
                .printf(
                        "%d  %s%s%n",
                        booster.id(),
                        booster.product(),
                        booster.place()
                                .map(place -> "  box %d, booster %d".formatted(place.box(), place.pack()))
                                .orElse("")));
        console.out().printf("%d unopened boosters.%n", boosters.size());
        return SUCCESS;
    }

    private int box(List<String> arguments) {
        if (arguments.size() != 1) {
            throw CommandException.usage("Usage: ./mtg booster " + BOX);
        }
        var code = arguments.getFirst();
        var product = players.run(() -> catalog.find(code))
                .orElseThrow(() -> Suggestions.unknown("booster", code, catalog.codes()));
        var supply = players.run(() -> collections.supply(product.code())).filter(box -> box.left() > 0);
        if (supply.isPresent()) {
            var box = supply.orElseThrow();
            console.out()
                    .printf(
                            "Box %d of %s: %d of %d boosters left.%n",
                            box.box(), product.name(), box.left(), box.packs());
        } else {
            console.out()
                    .printf(
                            "No box of %s is open: the next booster starts a box of %d.%n",
                            product.name(), product.boxSize());
        }
        return SUCCESS;
    }
}
