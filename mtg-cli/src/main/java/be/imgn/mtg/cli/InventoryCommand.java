package be.imgn.mtg.cli;

import be.imgn.inject.Inject;
import be.imgn.inject.IntoMap;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.collection.PlayerCollections;
import java.util.List;
import java.util.Map;

/** {@code ./mtg inventory}. */
@IntoMap(value = Command.class, key = "inventory")
public final class InventoryCommand implements Command {
    private static final String USAGE = "Usage: ./mtg inventory " + Players.OPTION;

    private final Console console;
    private final PlayerCollections collections;
    private final Players players;

    /**
     * Creates the command.
     *
     * @param console where to print
     * @param collections what the players own
     * @param players what the commands about collections share
     */
    @Inject
    public InventoryCommand(Console console, PlayerCollections collections, Players players) {
        this.console = console;
        this.collections = collections;
        this.players = players;
    }

    @Override
    public String summary() {
        return "Lists the cards that a player owns, with the number of copies of each print";
    }

    @Override
    public int run(List<String> arguments) {
        var selection = Players.select(arguments, USAGE);
        if (!selection.arguments().isEmpty()) {
            throw CommandException.usage(USAGE);
        }
        var inventory = players.run(() -> collections.inventory(selection.player()));
        var lines = inventory.entrySet().stream()
                .map(entry -> Map.entry(players.print(entry.element()), entry.count()))
                .sorted(Map.Entry.comparingByKey(PrintData.ORDER))
                .toList();
        console.out().println("Copies  " + PrintTable.HEADER);
        lines.forEach(line -> console.out().printf("%6d  %s%n", line.getValue(), PrintTable.line(line.getKey())));
        console.out().printf("%d cards, %d different prints.%n", inventory.size(), lines.size());
        return SUCCESS;
    }
}
